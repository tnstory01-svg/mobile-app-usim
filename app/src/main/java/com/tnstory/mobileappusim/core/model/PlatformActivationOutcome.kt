package com.tnstory.mobileappusim.core.model

/**
 * Exact non-secret activation outcome algebra.
 * App dispatch, Android callback, resolution UI return, and management UI return are distinct facts.
 */
sealed interface PlatformActivationOutcome {
    val evidenceLevel: EvidenceLevel
    val evidenceSource: EvidenceSource

    data object Idle : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.UNVERIFIED
        override val evidenceSource = EvidenceSource.NONE
    }

    data object AppSubmissionStarted : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.UNVERIFIED
        override val evidenceSource = EvidenceSource.LOCAL_COMPONENT
    }

    data class AppSubmissionFailedLocally(
        val reason: LocalSubmissionFailureReason,
    ) : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_LOCAL
        override val evidenceSource = EvidenceSource.LOCAL_COMPONENT
    }

    data class AppSubmissionDispatched(
        val operationId: String,
        val startedAtMillis: Long,
        val deadlineAtMillis: Long,
    ) : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.UNVERIFIED
        override val evidenceSource = EvidenceSource.LOCAL_COMPONENT
    }

    data object InitialCallbackOk : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM
        override val evidenceSource = EvidenceSource.ANDROID_CALLBACK
    }

    data class InitialCallbackResolvableError(
        val operationId: String,
        val canLaunchResolution: Boolean,
    ) : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM
        override val evidenceSource = EvidenceSource.ANDROID_CALLBACK
    }

    data object InitialCallbackError : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM
        override val evidenceSource = EvidenceSource.ANDROID_CALLBACK
    }

    data object ResolutionLaunchFailedLocally : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_LOCAL
        override val evidenceSource = EvidenceSource.LOCAL_COMPONENT
    }

    data class ResolutionUiLaunched(
        val operationId: String,
    ) : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.UNVERIFIED
        override val evidenceSource = EvidenceSource.LOCAL_COMPONENT
    }

    data class ResolutionUiReturned(
        val resultCode: Int,
    ) : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.UNVERIFIED
        override val evidenceSource = EvidenceSource.FRAMEWORK_ACTIVITY_RETURN
    }

    data object ResolutionCallbackOk : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM
        override val evidenceSource = EvidenceSource.ANDROID_CALLBACK
    }

    data object ResolutionCallbackResolvableError : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM
        override val evidenceSource = EvidenceSource.ANDROID_CALLBACK
    }

    data object ResolutionCallbackError : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM
        override val evidenceSource = EvidenceSource.ANDROID_CALLBACK
    }

    data object PlatformOutcomeUnknown : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.UNVERIFIED
        override val evidenceSource = EvidenceSource.NONE
    }

    data object ManagementUiReturned : PlatformActivationOutcome {
        override val evidenceLevel = EvidenceLevel.UNVERIFIED
        override val evidenceSource = EvidenceSource.FRAMEWORK_ACTIVITY_RETURN
    }

    enum class LocalSubmissionFailureReason {
        ALREADY_IN_PROGRESS,
        ESIM_UNSUPPORTED,
        ESIM_DISABLED,
        REQUEST_REJECTED,
        SUBMISSION_CONSUMED,
    }
}
