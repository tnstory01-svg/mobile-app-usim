package com.tnstory.mobileappusim.feature.importgift

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.tnstory.mobileappusim.core.security.SensitiveResourceScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Offline bundled ML Kit QR-only decoder.
 *
 * Passes EXIF rotation directly to [InputImage.fromBitmap] to avoid allocating duplicate
 * rotated bitmaps on memory-constrained phones, and recycles the backing bitmap strictly
 * inside ML Kit's completion listener (never on logical timeout).
 */
class BundledMlKitQrDecoder(
    contentResolver: ContentResolver,
    private val resourceScope: SensitiveResourceScope = SensitiveResourceScope(),
    private val decoderScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : QrImageDecoder {
    private val imageLoader = BoundedImageLoader(contentResolver)
    private val coordinator = QrDecodeCoordinator(
        resourceScope = resourceScope,
        coroutineScope = decoderScope,
    )
    private var scanner: BarcodeScanner? = null

    private fun getOrCreateScanner(): BarcodeScanner {
        return scanner ?: BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build(),
        ).also { scanner = it }
    }

    override fun decodeFromUri(uri: Uri, onResult: (QrDecodeResult) -> Unit): Boolean {
        if (resourceScope.hasInFlightTask) {
            resourceScope.invalidateCurrentGeneration()
            onResult(QrDecodeResult.Busy)
            return false
        }

        val generationAtStart = resourceScope.generation
        decoderScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                imageLoader.load(uri)
            }
            if (resourceScope.generation != generationAtStart) {
                if (loaded is LoadedImageResult.Success && !loaded.bitmap.isRecycled) {
                    loaded.bitmap.recycle()
                }
                return@launch
            }

            when (loaded) {
                LoadedImageResult.TooLarge -> onResult(QrDecodeResult.ImageTooLarge)
                LoadedImageResult.Invalid -> onResult(QrDecodeResult.InvalidImage)
                is LoadedImageResult.Success -> runMlKitTask(loaded.bitmap, loaded.rotationDegrees, onResult)
            }
        }
        return true
    }

    private fun runMlKitTask(
        bitmap: Bitmap,
        rotationDegrees: Int,
        onResult: (QrDecodeResult) -> Unit,
    ) {
        coordinator.startDecode(
            input = bitmap,
            releaseInput = { ownedBitmap ->
                if (!ownedBitmap.isRecycled) {
                    ownedBitmap.recycle()
                }
            },
            launchDetector = { ownedBitmap, onComplete ->
                val inputImage = InputImage.fromBitmap(ownedBitmap, rotationDegrees)
                val task = getOrCreateScanner().process(inputImage)
                var latestResult: QrDecodeResult = QrDecodeResult.NoQrFound
                task.addOnSuccessListener { barcodes ->
                    val raw = barcodes.firstNotNullOfOrNull { it.rawValue }
                    latestResult = if (raw != null) {
                        QrDecodeResult.DecodedRaw(raw)
                    } else {
                        QrDecodeResult.NoQrFound
                    }
                }.addOnFailureListener {
                    latestResult = QrDecodeResult.DecoderError
                }.addOnCompleteListener {
                    onComplete(latestResult)
                }
            },
            onResult = onResult,
        )
    }

    override fun cancelActiveGeneration() {
        coordinator.cancelActiveGeneration()
    }

    override fun close() {
        coordinator.requestClose {
            scanner?.close()
            scanner = null
            decoderScope.cancel()
        }
    }
}
