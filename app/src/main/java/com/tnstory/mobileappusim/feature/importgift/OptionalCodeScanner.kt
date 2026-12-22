package com.tnstory.mobileappusim.feature.importgift

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

sealed interface ScannerOutcome {
    data class Scanned(val rawValue: String) : ScannerOutcome
    data object Canceled : ScannerOutcome
    data object Unavailable : ScannerOutcome
}

/** Optional Google Play services Code Scanner (requires no CAMERA runtime permission). */
interface CodeScannerClient {
    fun scan(onOutcome: (ScannerOutcome) -> Unit)
}

class GmsOptionalCodeScanner(
    private val context: Context,
) : CodeScannerClient {
    override fun scan(onOutcome: (ScannerOutcome) -> Unit) {
        try {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val scanner = GmsBarcodeScanning.getClient(context, options)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val raw = barcode.rawValue
                    if (raw != null) {
                        onOutcome(ScannerOutcome.Scanned(raw))
                    } else {
                        onOutcome(ScannerOutcome.Canceled)
                    }
                }
                .addOnCanceledListener {
                    onOutcome(ScannerOutcome.Canceled)
                }
                .addOnFailureListener {
                    onOutcome(ScannerOutcome.Unavailable)
                }
        } catch (_: Exception) {
            onOutcome(ScannerOutcome.Unavailable)
        }
    }
}
