package com.tnstory.mobileappusim

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tnstory.mobileappusim.core.model.ConfirmationStatus
import com.tnstory.mobileappusim.core.model.UserConfirmation
import com.tnstory.mobileappusim.feature.recovery.RecoveryClassifier
import com.tnstory.mobileappusim.feature.recovery.RecoveryTrigger
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhysicalUsimJourneyTest {
    @Test
    fun physicalUsimContinuityIssueRoutesToPriorityRecovery() {
        val confirmation = UserConfirmation(
            installed = ConfirmationStatus.CONFIRMED,
            lineActive = ConfirmationStatus.CONFIRMED,
            dataWorking = ConfirmationStatus.CONFIRMED,
            physicalUsimContinuous = ConfirmationStatus.ISSUE_REPORTED,
        )
        assertEquals(
            RecoveryTrigger.USER_REPORT_PHYSICAL_USIM_ISSUE,
            RecoveryClassifier.fromUserConfirmation(confirmation),
        )
    }
}
