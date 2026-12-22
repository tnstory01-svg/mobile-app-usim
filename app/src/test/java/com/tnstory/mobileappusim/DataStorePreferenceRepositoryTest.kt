package com.tnstory.mobileappusim

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.tnstory.mobileappusim.core.model.ConfirmationStatus
import com.tnstory.mobileappusim.core.model.JourneyStage
import com.tnstory.mobileappusim.core.model.UserConfirmation
import com.tnstory.mobileappusim.data.preferences.DataStorePreferenceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStorePreferenceRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun persistsOnlyAllowlistedNonSensitiveKeysAndResetsCleanly() = runTest {
        val file = tempFolder.newFile("progress_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { file },
        )
        val repository = DataStorePreferenceRepository(dataStore, clockMillis = { 42_000L })

        repository.saveStage(JourneyStage.COMPATIBILITY)
        repository.savePhysicalUsimBeforeChecked(true)
        repository.saveUserConfirmation(
            UserConfirmation(
                installed = ConfirmationStatus.CONFIRMED,
                lineActive = ConfirmationStatus.CONFIRMED,
                dataWorking = ConfirmationStatus.UNANSWERED,
                physicalUsimContinuous = ConfirmationStatus.CONFIRMED,
            ),
        )

        val saved = repository.progress.first()
        assertEquals(JourneyStage.COMPATIBILITY, saved.lastStage)
        assertTrue(saved.hasCompletedIntro)
        assertTrue(saved.physicalUsimBeforeChecked)
        assertEquals(ConfirmationStatus.CONFIRMED, saved.userConfirmation.installed)
        assertEquals(ConfirmationStatus.UNANSWERED, saved.userConfirmation.dataWorking)
        assertEquals(42_000L, saved.updatedAtMillis)

        // Verify raw DataStore contains zero non-allowlisted keys
        val rawPrefs: Preferences = dataStore.data.first()
        val keyNames = rawPrefs.asMap().keys.map { it.name }.toSet()
        assertTrue(
            "Unexpected keys persisted: $keyNames",
            DataStorePreferenceRepository.ALLOWED_KEYS.containsAll(keyNames),
        )

        repository.resetProgress()
        val afterReset = repository.progress.first()
        assertEquals(JourneyStage.HOME, afterReset.lastStage)
        assertEquals(ConfirmationStatus.UNANSWERED, afterReset.userConfirmation.installed)
    }
}
