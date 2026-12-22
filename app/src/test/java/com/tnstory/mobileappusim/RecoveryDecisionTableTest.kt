package com.tnstory.mobileappusim

import com.tnstory.mobileappusim.core.model.ConfirmationStatus
import com.tnstory.mobileappusim.core.model.EvidenceLevel
import com.tnstory.mobileappusim.core.model.UserConfirmation
import com.tnstory.mobileappusim.feature.recovery.RecoveryClassifier
import com.tnstory.mobileappusim.feature.recovery.RecoveryDecisionTable
import com.tnstory.mobileappusim.feature.recovery.RecoveryTrigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryDecisionTableTest {
    @Test
    fun allRecoveryTriggersHaveNonEmptySafeNonDestructiveGuidance() {
        val entries = RecoveryDecisionTable.allEntries()
        assertEquals(RecoveryTrigger.entries.size, entries.size)

        val destructivePatterns = listOf(
            "프로필을 삭제하세요",
            "프로필을 삭제해",
            "네트워크를 초기화하세요",
            "네트워크를 초기화해",
            "네트워크 설정을 초기화하세요",
            "물리 USIM을 끄세요",
            "물리 USIM을 비활성화하세요",
            "물리 USIM을 제거하세요",
        )

        for (entry in entries) {
            assertTrue("Title empty for ${entry.trigger}", entry.title.isNotBlank())
            assertTrue("Explanation empty for ${entry.trigger}", entry.explanation.isNotBlank())
            assertTrue("Steps empty for ${entry.trigger}", entry.safeSteps.isNotEmpty())
            assertTrue("USIM safety note empty for ${entry.trigger}", entry.usimSafetyNote.isNotBlank())
            assertTrue(
                "USIM safety note must preserve physical USIM for ${entry.trigger}",
                entry.usimSafetyNote.contains("그대로 두세요") &&
                    entry.usimSafetyNote.contains("초기화하지 않는"),
            )

            val combined = (listOf(entry.title, entry.explanation, entry.usimSafetyNote) + entry.safeSteps)
                .joinToString("\n")
            for (bad in destructivePatterns) {
                assertFalse("Destructive wording '$bad' found in ${entry.trigger}", combined.contains(bad))
            }
        }
    }

    @Test
    fun userConfirmationPrioritizesPhysicalUsimIssueFirst() {
        val confirmation = UserConfirmation(
            installed = ConfirmationStatus.ISSUE_REPORTED,
            lineActive = ConfirmationStatus.ISSUE_REPORTED,
            dataWorking = ConfirmationStatus.ISSUE_REPORTED,
            physicalUsimContinuous = ConfirmationStatus.ISSUE_REPORTED,
        )
        assertEquals(
            RecoveryTrigger.USER_REPORT_PHYSICAL_USIM_ISSUE,
            RecoveryClassifier.fromUserConfirmation(confirmation),
        )
        assertEquals(
            EvidenceLevel.USER_REPORTED,
            RecoveryDecisionTable.guidanceFor(RecoveryTrigger.USER_REPORT_PHYSICAL_USIM_ISSUE).evidenceLevel,
        )
    }
}
