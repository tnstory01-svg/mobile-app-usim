package com.tnstory.mobileappusim.core.model

enum class ConfirmationStatus {
    UNANSWERED,
    CONFIRMED,
    ISSUE_REPORTED,
}

enum class ConfirmationCheckItem {
    INSTALLED,
    LINE_ACTIVE,
    DATA_WORKING,
    PHYSICAL_USIM_CONTINUOUS,
}

/** Independent user-reported checks; never conflated with platform callbacks. */
data class UserConfirmation(
    val installed: ConfirmationStatus = ConfirmationStatus.UNANSWERED,
    val lineActive: ConfirmationStatus = ConfirmationStatus.UNANSWERED,
    val dataWorking: ConfirmationStatus = ConfirmationStatus.UNANSWERED,
    val physicalUsimContinuous: ConfirmationStatus = ConfirmationStatus.UNANSWERED,
) {
    val allConfirmed: Boolean
        get() = installed == ConfirmationStatus.CONFIRMED &&
            lineActive == ConfirmationStatus.CONFIRMED &&
            dataWorking == ConfirmationStatus.CONFIRMED &&
            physicalUsimContinuous == ConfirmationStatus.CONFIRMED

    val hasAnyIssue: Boolean
        get() = firstReportedIssue() != null

    fun firstReportedIssue(): ConfirmationCheckItem? = when {
        physicalUsimContinuous == ConfirmationStatus.ISSUE_REPORTED -> ConfirmationCheckItem.PHYSICAL_USIM_CONTINUOUS
        installed == ConfirmationStatus.ISSUE_REPORTED -> ConfirmationCheckItem.INSTALLED
        lineActive == ConfirmationStatus.ISSUE_REPORTED -> ConfirmationCheckItem.LINE_ACTIVE
        dataWorking == ConfirmationStatus.ISSUE_REPORTED -> ConfirmationCheckItem.DATA_WORKING
        else -> null
    }
}
