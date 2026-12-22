package com.tnstory.mobileappusim.data.preferences

import com.tnstory.mobileappusim.core.model.JourneyStage
import com.tnstory.mobileappusim.core.model.UserConfirmation

/** Strictly non-sensitive persisted progress. Never contains codes, URIs, hashes, or intents. */
data class NonSensitiveProgress(
    val lastStage: JourneyStage = JourneyStage.HOME,
    val hasCompletedIntro: Boolean = false,
    val physicalUsimBeforeChecked: Boolean = false,
    val userConfirmation: UserConfirmation = UserConfirmation(),
    val updatedAtMillis: Long = 0L,
)
