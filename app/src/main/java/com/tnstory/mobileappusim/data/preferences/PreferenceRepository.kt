package com.tnstory.mobileappusim.data.preferences

import com.tnstory.mobileappusim.core.model.JourneyStage
import com.tnstory.mobileappusim.core.model.UserConfirmation
import kotlinx.coroutines.flow.Flow

interface PreferenceRepository {
    val progress: Flow<NonSensitiveProgress>
    suspend fun saveStage(stage: JourneyStage)
    suspend fun savePhysicalUsimBeforeChecked(checked: Boolean)
    suspend fun saveUserConfirmation(confirmation: UserConfirmation)
    suspend fun resetProgress()
}
