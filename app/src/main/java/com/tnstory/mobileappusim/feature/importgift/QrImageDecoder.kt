package com.tnstory.mobileappusim.feature.importgift

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.tnstory.mobileappusim.core.security.SensitiveIngressPolicy
import com.tnstory.mobileappusim.core.security.SensitiveResourceScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

sealed interface QrDecodeResult {
    data class DecodedRaw(val rawValue: String) : QrDecodeResult
    data object NoQrFound : QrDecodeResult
    data object ImageTooLarge : QrDecodeResult
    data object InvalidImage : QrDecodeResult
    data object TimedOut : QrDecodeResult
    data object Busy : QrDecodeResult
    data object DecoderError : QrDecodeResult
}

/** Port for bounded offline QR image decoding. */
interface QrImageDecoder {
    fun decodeFromUri(uri: Uri, onResult: (QrDecodeResult) -> Unit): Boolean
    fun cancelActiveGeneration()
    fun close()
}

/**
 * Pure, testable coordinator enforcing:
 * - single in-flight task across BOTH async image loading and ML Kit decoding
 * - 5-second logical UI timeout (never claiming hard cancellation of ML Kit)
 * - generation invalidation suppressing late results
 * - completion-listener ownership of backing input release
 */
class QrDecodeCoordinator(
    private val resourceScope: SensitiveResourceScope,
    private val coroutineScope: CoroutineScope,
    private val timeoutMillis: Long = SensitiveResourceScope.LOGICAL_TIMEOUT_MILLIS,
) {
    private var timeoutJob: Job? = null

    sealed interface AsyncLoadOutcome<out Input> {
        data class Loaded<Input>(val input: Input) : AsyncLoadOutcome<Input>
        data object TooLarge : AsyncLoadOutcome<Nothing>
        data object Invalid : AsyncLoadOutcome<Nothing>
    }

    fun <Input> startDecode(
        input: Input,
        releaseInput: (Input) -> Unit,
        launchDetector: (input: Input, onComplete: (QrDecodeResult) -> Unit) -> Unit,
        onResult: (QrDecodeResult) -> Unit,
    ): Boolean {
        val token = resourceScope.tryBeginTask()
        if (token == null) {
            releaseInput(input)
            onResult(QrDecodeResult.Busy)
            return false
        }

        startTimeout(token, onResult)

        val completed = AtomicBoolean(false)
        val completionCallback: (QrDecodeResult) -> Unit = { result ->
            if (completed.compareAndSet(false, true)) {
                cancelTimeout()
                resourceScope.completeTask(
                    token = token,
                    releaseInput = { releaseInput(input) },
                    onActiveResult = { onResult(result) },
                )
            }
        }

        return try {
            launchDetector(input, completionCallback)
            true
        } catch (_: RuntimeException) {
            completionCallback(QrDecodeResult.DecoderError)
            false
        }
    }

    /**
     * Reserves the single in-flight slot and starts the 5-second logical timeout BEFORE
     * beginning async image loading, eliminating concurrent IO/bitmap OOM races.
     */
    fun <Input> startAsyncLoadAndDecode(
        loadInput: suspend () -> AsyncLoadOutcome<Input>,
        releaseInput: (Input) -> Unit,
        launchDetector: (input: Input, onComplete: (QrDecodeResult) -> Unit) -> Unit,
        onResult: (QrDecodeResult) -> Unit,
    ): Boolean {
        val token = resourceScope.tryBeginTask()
        if (token == null) {
            onResult(QrDecodeResult.Busy)
            return false
        }

        startTimeout(token, onResult)

        coroutineScope.launch {
            val loaded = try {
                loadInput()
            } catch (e: CancellationException) {
                cancelTimeout()
                resourceScope.completeTask(token = token, releaseInput = {}, onActiveResult = {})
                throw e
            } catch (_: RuntimeException) {
                cancelTimeout()
                resourceScope.completeTask(
                    token = token,
                    releaseInput = {},
                    onActiveResult = { onResult(QrDecodeResult.InvalidImage) },
                )
                return@launch
            }

            when (loaded) {
                AsyncLoadOutcome.TooLarge -> {
                    cancelTimeout()
                    resourceScope.completeTask(
                        token = token,
                        releaseInput = {},
                        onActiveResult = { onResult(QrDecodeResult.ImageTooLarge) },
                    )
                }
                AsyncLoadOutcome.Invalid -> {
                    cancelTimeout()
                    resourceScope.completeTask(
                        token = token,
                        releaseInput = {},
                        onActiveResult = { onResult(QrDecodeResult.InvalidImage) },
                    )
                }
                is AsyncLoadOutcome.Loaded -> {
                    val input = loaded.input
                    if (!resourceScope.isGenerationActive(token)) {
                        cancelTimeout()
                        resourceScope.completeTask(
                            token = token,
                            releaseInput = { releaseInput(input) },
                            onActiveResult = {},
                        )
                        return@launch
                    }

                    val completed = AtomicBoolean(false)
                    val completionCallback: (QrDecodeResult) -> Unit = { result ->
                        if (completed.compareAndSet(false, true)) {
                            cancelTimeout()
                            resourceScope.completeTask(
                                token = token,
                                releaseInput = { releaseInput(input) },
                                onActiveResult = { onResult(result) },
                            )
                        }
                    }

                    try {
                        launchDetector(input, completionCallback)
                    } catch (_: RuntimeException) {
                        completionCallback(QrDecodeResult.DecoderError)
                    }
                }
            }
        }
        return true
    }

    fun cancelActiveGeneration() {
        cancelTimeout()
        resourceScope.invalidateCurrentGeneration()
    }

    fun requestClose(closeDetector: () -> Unit) {
        cancelTimeout()
        resourceScope.requestClose(closeDetector)
    }

    private fun startTimeout(token: Long, onResult: (QrDecodeResult) -> Unit) {
        timeoutJob?.cancel()
        timeoutJob = coroutineScope.launch {
            delay(timeoutMillis)
            if (resourceScope.isGenerationActive(token)) {
                resourceScope.invalidateCurrentGeneration()
                onResult(QrDecodeResult.TimedOut)
            }
        }
    }

    private fun cancelTimeout() {
        timeoutJob?.cancel()
        timeoutJob = null
    }
}

/** Result of reading and bounds-checking a gallery image before bitmap allocation. */
sealed interface LoadedImageResult {
    data class Success(val bitmap: Bitmap, val rotationDegrees: Int) : LoadedImageResult
    data object TooLarge : LoadedImageResult
    data object Invalid : LoadedImageResult
}

/** Reads a content:// image URI with strict 10 MiB byte limit and 4096px / 16.7M pixel bounds. */
class BoundedImageLoader(
    private val contentResolver: ContentResolver,
) {
    fun load(uri: Uri): LoadedImageResult {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            return LoadedImageResult.Invalid
        }

        val declaredSize = queryDeclaredSize(uri)
        if (declaredSize != null && declaredSize > SensitiveIngressPolicy.MAX_SOURCE_BYTES) {
            return LoadedImageResult.TooLarge
        }

        val bytes = try {
            val stream = contentResolver.openInputStream(uri) ?: return LoadedImageResult.Invalid
            stream.use { input ->
                when (val read = SensitiveIngressPolicy.readBoundedBytes(input)) {
                    is SensitiveIngressPolicy.BoundedReadResult.Success -> read.bytes
                    SensitiveIngressPolicy.BoundedReadResult.TooLarge -> return LoadedImageResult.TooLarge
                }
            }
        } catch (_: Exception) {
            return LoadedImageResult.Invalid
        }

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)
        when (SensitiveIngressPolicy.validateImageDimensions(boundsOptions.outWidth, boundsOptions.outHeight)) {
            SensitiveIngressPolicy.ImageDimensionCheck.TooLarge -> return LoadedImageResult.TooLarge
            SensitiveIngressPolicy.ImageDimensionCheck.InvalidDimensions -> return LoadedImageResult.Invalid
            SensitiveIngressPolicy.ImageDimensionCheck.Valid -> Unit
        }

        val rotationDegrees = readExifRotation(bytes)
        val bitmap = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: OutOfMemoryError) {
            return LoadedImageResult.TooLarge
        } ?: return LoadedImageResult.Invalid

        return LoadedImageResult.Success(bitmap = bitmap, rotationDegrees = rotationDegrees)
    }

    private fun queryDeclaredSize(uri: Uri): Long? = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun readExifRotation(bytes: ByteArray): Int = try {
        val orientation = ByteArrayInputStream(bytes).use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } catch (_: Exception) {
        0
    }
}
