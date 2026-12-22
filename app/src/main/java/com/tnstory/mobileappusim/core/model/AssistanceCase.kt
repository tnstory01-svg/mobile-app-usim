package com.tnstory.mobileappusim.core.model

/** Non-secret aggregate of the current eSIM setup journey. */
data class AssistanceCase(
    val stage: JourneyStage = JourneyStage.HOME,
    val hasEsimHardwareFeature: Boolean? = null,
    val isEuiccEnabled: Boolean? = null,
    val activationOutcome: PlatformActivationOutcome = PlatformActivationOutcome.Idle,
    val userConfirmation: UserConfirmation = UserConfirmation(),
    val physicalUsimContext: PhysicalUsimContext = PhysicalUsimContext(),
    val activeRecoveryTriggerKey: String? = null,
)
