package com.tnstory.mobileappusim.feature.importgift

import android.content.ContentResolver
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
import kotlinx.coroutines.withContext

/**
 * Offline bundled ML Kit QR-only decoder.
 *
 * Reserves the single-flight slot and 5-second logical timeout before loading image bytes on IO,
 * passes EXIF rotation directly to [InputImage.fromBitmap], and recycles the backing bitmap
 * strictly inside ML Kit's completion listener (never on logical timeout).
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
        return coordinator.startAsyncLoadAndDecode(
            loadInput = {
                val loaded = withContext(Dispatchers.IO) {
                    imageLoader.load(uri)
                }
                when (loaded) {
                    is LoadedImageResult.Success -> QrDecodeCoordinator.AsyncLoadOutcome.Loaded(loaded)
                    LoadedImageResult.TooLarge -> QrDecodeCoordinator.AsyncLoadOutcome.TooLarge
                    LoadedImageResult.Invalid -> QrDecodeCoordinator.AsyncLoadOutcome.Invalid
                }
            },
            releaseInput = { owned ->
                if (!owned.bitmap.isRecycled) {
                    owned.bitmap.recycle()
                }
            },
            launchDetector = { owned, onComplete ->
                val inputImage = InputImage.fromBitmap(owned.bitmap, owned.rotationDegrees)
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
