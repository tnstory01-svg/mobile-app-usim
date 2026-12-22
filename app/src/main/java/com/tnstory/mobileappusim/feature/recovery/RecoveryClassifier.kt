package com.tnstory.mobileappusim.feature.recovery

import com.tnstory.mobileappusim.core.model.ConfirmationCheckItem
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.model.UserConfirmation
import com.tnstory.mobileappusim.core.platform.EsimCapabilitySnapshot
import com.tnstory.mobileappusim.feature.importgift.ImportRejectionReason
import com.tnstory.mobileappusim.feature.importgift.QrDecodeResult

/** Pure classifier mapping observed facts into [RecoveryTrigger] entries. */
object RecoveryClassifier {
    fun fromImportRejection(reason: ImportRejectionReason): RecoveryTrigger = when (reason) {
        ImportRejectionReason.LOCAL_FORMAT,
        ImportRejectionReason.UNSUPPORTED_VERSION,
        ImportRejectionReason.UNSUPPORTED_FORWARD_EXTENSION,
        ImportRejectionReason.PAYLOAD_TOO_LARGE,
        ImportRejectionReason.ENVELOPE_NOT_ALLOWED,
        ImportRejectionReason.INVALID_HTTPS_LINK,
        -> RecoveryTrigger.PARSER_OR_RESOURCE_REJECTED
    }

    fun fromDecodeResult(result: QrDecodeResult): RecoveryTrigger = when (result) {
        QrDecodeResult.ImageTooLarge,
        QrDecodeResult.InvalidImage,
        -> RecoveryTrigger.PARSER_OR_RESOURCE_REJECTED
        QrDecodeResult.NoQrFound,
        QrDecodeResult.TimedOut,
        QrDecodeResult.Busy,
        QrDecodeResult.DecoderError,
        -> RecoveryTrigger.PICKER_OR_SCANNER_UNAVAILABLE_OR_TIMEOUT
        is QrDecodeResult.DecodedRaw -> RecoveryTrigger.UNKNOWN
    }

    fun fromCapability(snapshot: EsimCapabilitySnapshot): RecoveryTrigger? = when {
        !snapshot.hasEsimHardwareFeature -> RecoveryTrigger.ESIM_HARDWARE_ABSENT
        !snapshot.isEuiccEnabled -> RecoveryTrigger.EUICC_UNAVAILABLE
        else -> null
    }

    fun fromActivationOutcome(outcome: PlatformActivationOutcome): RecoveryTrigger = when (outcome) {
        is PlatformActivationOutcome.AppSubmissionFailedLocally -> when (outcome.reason) {
            PlatformActivationOutcome.LocalSubmissionFailureReason.ESIM_UNSUPPORTED ->
                RecoveryTrigger.ESIM_HARDWARE_ABSENT
            PlatformActivationOutcome.LocalSubmissionFailureReason.ESIM_DISABLED ->
                RecoveryTrigger.EUICC_UNAVAILABLE
            PlatformActivationOutcome.LocalSubmissionFailureReason.REQUEST_REJECTED,
            PlatformActivationOutcome.LocalSubmissionFailureReason.SUBMISSION_CONSUMED,
            -> RecoveryTrigger.CALLBACK_ERROR
            PlatformActivationOutcome.LocalSubmissionFailureReason.ALREADY_IN_PROGRESS ->
                RecoveryTrigger.RESOLUTION_RETURN_OR_NO_CALLBACK
        }
        PlatformActivationOutcome.InitialCallbackOk,
        PlatformActivationOutcome.ResolutionCallbackOk,
        -> RecoveryTrigger.CALLBACK_OK_NEEDS_USER_REPORT
        is PlatformActivationOutcome.InitialCallbackResolvableError ->
            RecoveryTrigger.RESOLVABLE_CALLBACK
        PlatformActivationOutcome.InitialCallbackError,
        PlatformActivationOutcome.ResolutionCallbackError,
        PlatformActivationOutcome.ResolutionCallbackResolvableError,
        PlatformActivationOutcome.ResolutionLaunchFailedLocally,
        -> RecoveryTrigger.CALLBACK_ERROR
        is PlatformActivationOutcome.ResolutionUiReturned,
        PlatformActivationOutcome.PlatformOutcomeUnknown,
        is PlatformActivationOutcome.ResolutionUiLaunched,
        is PlatformActivationOutcome.AppSubmissionDispatched,
        PlatformActivationOutcome.AppSubmissionStarted,
        -> RecoveryTrigger.RESOLUTION_RETURN_OR_NO_CALLBACK
        PlatformActivationOutcome.ManagementUiReturned -> RecoveryTrigger.MANAGEMENT_RETURN
        PlatformActivationOutcome.Idle -> RecoveryTrigger.UNKNOWN
    }

    fun fromUserConfirmation(confirmation: UserConfirmation): RecoveryTrigger? =
        when (confirmation.firstReportedIssue()) {
            ConfirmationCheckItem.PHYSICAL_USIM_CONTINUOUS ->
                RecoveryTrigger.USER_REPORT_PHYSICAL_USIM_ISSUE
            ConfirmationCheckItem.INSTALLED -> RecoveryTrigger.USER_REPORT_PROFILE_ISSUE
            ConfirmationCheckItem.LINE_ACTIVE -> RecoveryTrigger.USER_REPORT_LINE_ISSUE
            ConfirmationCheckItem.DATA_WORKING -> RecoveryTrigger.USER_REPORT_DATA_ISSUE
            null -> null
        }

    fun parseTriggerKey(key: String?): RecoveryTrigger =
        key?.let { name -> runCatching { RecoveryTrigger.valueOf(name) }.getOrNull() }
            ?: RecoveryTrigger.UNKNOWN
}
