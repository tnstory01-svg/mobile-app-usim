package com.tnstory.mobileappusim.feature.importgift

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.platform.ActivationTransport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ImportInputMode {
    QR_IMAGE,
    MANUAL_BODY,
    HTTPS_LINK,
}

enum class ImportErrorBanner {
    NONE,
    PARSER_LOCAL_FORMAT,
    PARSER_UNSUPPORTED_VERSION,
    PARSER_UNSUPPORTED_EXTENSION,
    PARSER_PAYLOAD_TOO_LARGE,
    PARSER_ENVELOPE_NOT_ALLOWED,
    PARSER_INVALID_HTTPS_LINK,
    DECODE_NO_QR,
    DECODE_IMAGE_TOO_LARGE,
    DECODE_INVALID_IMAGE,
    DECODE_TIMED_OUT,
    DECODE_BUSY,
    DECODE_ERROR,
    SCANNER_CANCELED,
    SCANNER_UNAVAILABLE,
    SUBMISSION_BUSY,
}

/** Strictly non-secret UI state; never retains raw activation code, URI, or hash. */
data class GiftImportUiState(
    val selectedMode: ImportInputMode = ImportInputMode.QR_IMAGE,
    val isDecoding: Boolean = false,
    val errorBanner: ImportErrorBanner = ImportErrorBanner.NONE,
    val confirmationFlagNotice: Boolean = false,
    val navigateToActivation: Boolean = false,
    val shouldClearManualInputToken: Int = 0,
)

class GiftImportViewModel(
    private val parser: ActivationCodeParser,
    private val qrDecoder: QrImageDecoder,
    private val activationTransport: ActivationTransport,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GiftImportUiState())
    val uiState: StateFlow<GiftImportUiState> = _uiState.asStateFlow()
    private var scannerGeneration: Long = 0L
    private var activeScannerToken: Long? = null

    fun selectMode(mode: ImportInputMode) {
        activeScannerToken = null
        _uiState.update {
            it.copy(
                selectedMode = mode,
                errorBanner = ImportErrorBanner.NONE,
            )
        }
    }

    fun onQrImageSelected(uri: Uri) {
        activeScannerToken = null
        _uiState.update {
            it.copy(
                selectedMode = ImportInputMode.QR_IMAGE,
                isDecoding = true,
                errorBanner = ImportErrorBanner.NONE,
                confirmationFlagNotice = false,
            )
        }
        val started = qrDecoder.decodeFromUri(uri) { result ->
            when (result) {
                is QrDecodeResult.DecodedRaw -> handleParsedResult(
                    parser.parse(result.rawValue, ImportSource.QR_ENVELOPE),
                )
                QrDecodeResult.NoQrFound -> finishDecodeWithError(ImportErrorBanner.DECODE_NO_QR)
                QrDecodeResult.ImageTooLarge -> finishDecodeWithError(ImportErrorBanner.DECODE_IMAGE_TOO_LARGE)
                QrDecodeResult.InvalidImage -> finishDecodeWithError(ImportErrorBanner.DECODE_INVALID_IMAGE)
                QrDecodeResult.TimedOut -> finishDecodeWithError(ImportErrorBanner.DECODE_TIMED_OUT)
                QrDecodeResult.Busy -> finishDecodeWithError(ImportErrorBanner.DECODE_BUSY)
                QrDecodeResult.DecoderError -> finishDecodeWithError(ImportErrorBanner.DECODE_ERROR)
            }
        }
        if (!started) {
            finishDecodeWithError(ImportErrorBanner.DECODE_BUSY)
        }
    }

    fun onPickerCancelled() {
        _uiState.update { it.copy(isDecoding = false) }
    }

    fun onManualBodySubmit(rawBody: String) {
        activeScannerToken = null
        clearManualFieldSignal()
        handleParsedResult(parser.parse(rawBody, ImportSource.MANUAL_BODY))
    }

    fun onHttpsLinkSubmit(rawLink: String) {
        activeScannerToken = null
        clearManualFieldSignal()
        handleParsedResult(parser.parse(rawLink, ImportSource.HTTPS_LINK))
    }

    /** Reserves a generation token for the optional external scanner Activity. */
    fun beginScannerSession(): Long? {
        if (_uiState.value.isDecoding || activeScannerToken != null) {
            return null
        }
        qrDecoder.cancelActiveGeneration()
        scannerGeneration += 1L
        val token = scannerGeneration
        activeScannerToken = token
        return token
    }

    fun onScannerOutcome(token: Long, outcome: ScannerOutcome) {
        if (activeScannerToken != token) {
            return
        }
        activeScannerToken = null
        when (outcome) {
            is ScannerOutcome.Scanned -> handleParsedResult(
                parser.parse(outcome.rawValue, ImportSource.SCANNER),
            )
            ScannerOutcome.Canceled -> _uiState.update {
                it.copy(isDecoding = false, errorBanner = ImportErrorBanner.SCANNER_CANCELED)
            }
            ScannerOutcome.Unavailable -> _uiState.update {
                it.copy(isDecoding = false, errorBanner = ImportErrorBanner.SCANNER_UNAVAILABLE)
            }
        }
    }

    fun onCancelDecode() {
        activeScannerToken = null
        qrDecoder.cancelActiveGeneration()
        _uiState.update {
            it.copy(
                isDecoding = false,
                errorBanner = ImportErrorBanner.NONE,
            )
        }
    }

    /**
     * Invalidates active decode generation and clears transient sensitive inputs on backgrounding.
     * Leaves [activeScannerToken] intact so an external GMS scanner Activity returning to this
     * screen can deliver its result.
     */
    fun onBackgrounded() {
        qrDecoder.cancelActiveGeneration()
        _uiState.update {
            it.copy(
                isDecoding = false,
                shouldClearManualInputToken = it.shouldClearManualInputToken + 1,
            )
        }
    }

    /** Invalidates scanner and decode generations when leaving the screen permanently. */
    fun onScreenExited() {
        activeScannerToken = null
        qrDecoder.cancelActiveGeneration()
        _uiState.update {
            it.copy(
                isDecoding = false,
                shouldClearManualInputToken = it.shouldClearManualInputToken + 1,
            )
        }
    }

    fun consumeNavigationEvent() {
        _uiState.update { it.copy(navigateToActivation = false) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorBanner = ImportErrorBanner.NONE) }
    }

    private fun handleParsedResult(parsed: ActivationParseResult) {
        when (parsed) {
            is ActivationParseResult.Rejected -> {
                finishDecodeWithError(parsed.reason.toBanner())
            }
            is ActivationParseResult.Accepted -> {
                val dispatched = activationTransport.submit(parsed.submission)
                val outcome = activationTransport.outcome.value
                val activeAlready = !dispatched && (
                    outcome is PlatformActivationOutcome.AppSubmissionDispatched ||
                        outcome is PlatformActivationOutcome.InitialCallbackResolvableError ||
                        outcome is PlatformActivationOutcome.ResolutionUiLaunched ||
                        outcome is PlatformActivationOutcome.ResolutionUiReturned
                    )
                if (activeAlready) {
                    _uiState.update {
                        it.copy(
                            isDecoding = false,
                            errorBanner = ImportErrorBanner.SUBMISSION_BUSY,
                            confirmationFlagNotice = parsed.confirmationRequiredFlag,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isDecoding = false,
                            errorBanner = ImportErrorBanner.NONE,
                            confirmationFlagNotice = parsed.confirmationRequiredFlag,
                            navigateToActivation = true,
                        )
                    }
                }
            }
        }
    }

    private fun finishDecodeWithError(banner: ImportErrorBanner) {
        _uiState.update {
            it.copy(
                isDecoding = false,
                errorBanner = banner,
                confirmationFlagNotice = false,
            )
        }
    }

    private fun clearManualFieldSignal() {
        _uiState.update {
            it.copy(shouldClearManualInputToken = it.shouldClearManualInputToken + 1)
        }
    }

    private fun ImportRejectionReason.toBanner(): ImportErrorBanner = when (this) {
        ImportRejectionReason.LOCAL_FORMAT -> ImportErrorBanner.PARSER_LOCAL_FORMAT
        ImportRejectionReason.UNSUPPORTED_VERSION -> ImportErrorBanner.PARSER_UNSUPPORTED_VERSION
        ImportRejectionReason.UNSUPPORTED_FORWARD_EXTENSION -> ImportErrorBanner.PARSER_UNSUPPORTED_EXTENSION
        ImportRejectionReason.PAYLOAD_TOO_LARGE -> ImportErrorBanner.PARSER_PAYLOAD_TOO_LARGE
        ImportRejectionReason.ENVELOPE_NOT_ALLOWED -> ImportErrorBanner.PARSER_ENVELOPE_NOT_ALLOWED
        ImportRejectionReason.INVALID_HTTPS_LINK -> ImportErrorBanner.PARSER_INVALID_HTTPS_LINK
    }

    override fun onCleared() {
        qrDecoder.close()
        super.onCleared()
    }
}
