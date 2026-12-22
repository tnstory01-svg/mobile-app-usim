package com.tnstory.mobileappusim.feature.recovery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tnstory.mobileappusim.core.designsystem.AccessiblePrimaryButton
import com.tnstory.mobileappusim.core.designsystem.AccessibleSecondaryButton
import com.tnstory.mobileappusim.core.designsystem.BadgeTone
import com.tnstory.mobileappusim.core.designsystem.EvidenceStatusBadge
import com.tnstory.mobileappusim.core.designsystem.InfoCard
import com.tnstory.mobileappusim.core.designsystem.MobileResponsiveScaffold
import com.tnstory.mobileappusim.core.designsystem.PhysicalUsimSafetyBanner
import com.tnstory.mobileappusim.core.model.EvidenceLevel
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.platform.EsimCapabilitySnapshot

@Composable
fun RecoveryScreen(
    guidance: RecoveryGuidance,
    capability: EsimCapabilitySnapshot,
    outcome: PlatformActivationOutcome,
    onAction: (RecoveryAction) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    val badgeTone = when (guidance.evidenceLevel) {
        EvidenceLevel.CONFIRMED_PLATFORM -> BadgeTone.WARNING
        EvidenceLevel.CONFIRMED_LOCAL -> BadgeTone.INFO
        EvidenceLevel.USER_REPORTED -> BadgeTone.WARNING
        EvidenceLevel.INFERRED -> BadgeTone.WARNING
        EvidenceLevel.UNVERIFIED -> BadgeTone.INFO
    }

    val badgeLabel = when (guidance.evidenceLevel) {
        EvidenceLevel.CONFIRMED_PLATFORM -> "플랫폼 확인 · ${guidance.evidenceSource.koreanName()}"
        EvidenceLevel.CONFIRMED_LOCAL -> "로컬 확인 · ${guidance.evidenceSource.koreanName()}"
        EvidenceLevel.USER_REPORTED -> "사용자 보고 · 근본 원인 미확인"
        EvidenceLevel.INFERRED -> "추정 · 원인 미확인"
        EvidenceLevel.UNVERIFIED -> "미확인 · ${guidance.evidenceSource.koreanName()}"
    }

    val checklist = SupportRouter.buildNonSecretChecklist(
        trigger = guidance.trigger,
        capability = capability,
        outcome = outcome,
    )

    MobileResponsiveScaffold(
        title = "안전한 복구 안내",
        onNavigateBack = onNavigateBack,
        onOpenHelp = onOpenHelp,
        bottomContent = {
            guidance.recommendedActions.forEachIndexed { index, action ->
                val icon = when (action) {
                    RecoveryAction.RETRY_IMPORT -> Icons.Rounded.Refresh
                    RecoveryAction.OPEN_SIM_SETTINGS_GUIDE -> Icons.Rounded.Settings
                    RecoveryAction.GO_TO_HELP -> Icons.Rounded.Info
                    else -> null
                }
                if (index == 0) {
                    AccessiblePrimaryButton(
                        text = SupportRouter.actionLabel(action),
                        onClick = { onAction(action) },
                        leadingIcon = icon,
                    )
                } else {
                    AccessibleSecondaryButton(
                        text = SupportRouter.actionLabel(action),
                        onClick = { onAction(action) },
                        leadingIcon = icon,
                    )
                }
            }
        },
    ) {
        EvidenceStatusBadge(
            label = badgeLabel,
            tone = badgeTone,
            liveRegion = true,
        )

        Text(
            text = guidance.title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        Text(
            text = guidance.explanation,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = true,
        )

        PhysicalUsimSafetyBanner(text = guidance.usimSafetyNote)

        InfoCard {
            Text(
                text = "안전한 점검 순서",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                guidance.safeSteps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodyLarge,
                        softWrap = true,
                    )
                }
            }
        }

        InfoCard {
            Text(
                text = "통신사·발송처 문의용 비민감 요약",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = checklist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true,
            )
        }
    }
}

private fun com.tnstory.mobileappusim.core.model.EvidenceSource.koreanName(): String = when (this) {
    com.tnstory.mobileappusim.core.model.EvidenceSource.ANDROID_FEATURE -> "Android 기기 기능"
    com.tnstory.mobileappusim.core.model.EvidenceSource.EUICC_MANAGER -> "Android eUICC"
    com.tnstory.mobileappusim.core.model.EvidenceSource.ANDROID_CALLBACK -> "Android 콜백"
    com.tnstory.mobileappusim.core.model.EvidenceSource.FRAMEWORK_ACTIVITY_RETURN -> "화면 복귀"
    com.tnstory.mobileappusim.core.model.EvidenceSource.LOCAL_PARSER -> "로컬 파서"
    com.tnstory.mobileappusim.core.model.EvidenceSource.LOCAL_DECODER -> "로컬 QR 디코더"
    com.tnstory.mobileappusim.core.model.EvidenceSource.LOCAL_COMPONENT -> "앱 내부"
    com.tnstory.mobileappusim.core.model.EvidenceSource.USER_REPORT -> "사용자 보고"
    com.tnstory.mobileappusim.core.model.EvidenceSource.NONE -> "근거 없음"
}
