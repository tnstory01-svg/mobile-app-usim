package com.tnstory.mobileappusim.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.tnstory.mobileappusim.core.model.ConfirmationStatus
import com.tnstory.mobileappusim.core.model.JourneyStage
import com.tnstory.mobileappusim.core.model.UserConfirmation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Preferences DataStore repository restricted to allowlisted non-sensitive keys.
 */
class DataStorePreferenceRepository(
    private val dataStore: DataStore<Preferences>,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : PreferenceRepository {

    override val progress: Flow<NonSensitiveProgress> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            NonSensitiveProgress(
                lastStage = prefs[KEY_LAST_STAGE].toJourneyStage(),
                hasCompletedIntro = prefs[KEY_HAS_COMPLETED_INTRO] ?: false,
                physicalUsimBeforeChecked = prefs[KEY_USIM_BEFORE_CHECKED] ?: false,
                userConfirmation = UserConfirmation(
                    installed = prefs[KEY_CONFIRM_INSTALLED].toConfirmationStatus(),
                    lineActive = prefs[KEY_CONFIRM_LINE_ACTIVE].toConfirmationStatus(),
                    dataWorking = prefs[KEY_CONFIRM_DATA_WORKING].toConfirmationStatus(),
                    physicalUsimContinuous = prefs[KEY_CONFIRM_USIM_CONTINUOUS].toConfirmationStatus(),
                ),
                updatedAtMillis = prefs[KEY_UPDATED_AT_MS] ?: 0L,
            )
        }

    override suspend fun saveStage(stage: JourneyStage) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_STAGE] = stage.name
            prefs[KEY_HAS_COMPLETED_INTRO] = true
            prefs[KEY_UPDATED_AT_MS] = clockMillis()
        }
    }

    override suspend fun savePhysicalUsimBeforeChecked(checked: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_USIM_BEFORE_CHECKED] = checked
            prefs[KEY_UPDATED_AT_MS] = clockMillis()
        }
    }

    override suspend fun saveUserConfirmation(confirmation: UserConfirmation) {
        dataStore.edit { prefs ->
            prefs[KEY_CONFIRM_INSTALLED] = confirmation.installed.name
            prefs[KEY_CONFIRM_LINE_ACTIVE] = confirmation.lineActive.name
            prefs[KEY_CONFIRM_DATA_WORKING] = confirmation.dataWorking.name
            prefs[KEY_CONFIRM_USIM_CONTINUOUS] = confirmation.physicalUsimContinuous.name
            prefs[KEY_UPDATED_AT_MS] = clockMillis()
        }
    }

    override suspend fun resetProgress() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun String?.toJourneyStage(): JourneyStage =
        this?.let { name -> runCatching { JourneyStage.valueOf(name) }.getOrNull() }
            ?: JourneyStage.HOME

    private fun String?.toConfirmationStatus(): ConfirmationStatus =
        this?.let { name -> runCatching { ConfirmationStatus.valueOf(name) }.getOrNull() }
            ?: ConfirmationStatus.UNANSWERED

    companion object {
        val KEY_LAST_STAGE = stringPreferencesKey("last_stage")
        val KEY_HAS_COMPLETED_INTRO = booleanPreferencesKey("has_completed_intro")
        val KEY_USIM_BEFORE_CHECKED = booleanPreferencesKey("usim_before_checked")
        val KEY_CONFIRM_INSTALLED = stringPreferencesKey("confirm_installed")
        val KEY_CONFIRM_LINE_ACTIVE = stringPreferencesKey("confirm_line_active")
        val KEY_CONFIRM_DATA_WORKING = stringPreferencesKey("confirm_data_working")
        val KEY_CONFIRM_USIM_CONTINUOUS = stringPreferencesKey("confirm_usim_continuous")
        val KEY_UPDATED_AT_MS = longPreferencesKey("updated_at_ms")

        val ALLOWED_KEYS: Set<String> = setOf(
            KEY_LAST_STAGE.name,
            KEY_HAS_COMPLETED_INTRO.name,
            KEY_USIM_BEFORE_CHECKED.name,
            KEY_CONFIRM_INSTALLED.name,
            KEY_CONFIRM_LINE_ACTIVE.name,
            KEY_CONFIRM_DATA_WORKING.name,
            KEY_CONFIRM_USIM_CONTINUOUS.name,
            KEY_UPDATED_AT_MS.name,
        )
    }
}
