package com.tnstory.mobileappusim.feature.confirmation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Home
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
import com.tnstory.mobileappusim.core.model.ConfirmationStatus
import com.tnstory.mobileappusim.core.model.UserConfirmation

@Composable
fun ConfirmationScreen(
    confirmation: UserConfirmation,
    onUpdateConfirmation: (UserConfirmation) -> Unit,
    onOpenSimSettings: () -> Unit,
    onOpenIssueRecovery: () -> Unit,
    onFinishToHome: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    MobileResponsiveScaffold(
        title = "완료 항목 직접 확인",
        stepIndex = 4,
        totalSteps = 4,
        onNavigateBack = onNavigateBack,
        onOpenHelp = onOpenHelp,
        bottomContent = {
            when {
                confirmation.hasAnyIssue -> {
                    AccessiblePrimaryButton(
                        text = "보고된 문제의 해결 안내 보기",
                        onClick = onOpenIssueRecovery,
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    )
                }
                confirmation.allConfirmed -> {
                    AccessiblePrimaryButton(
                        text = "설정 확인 마치고 처음 화면으로",
                        onClick = onFinishToHome,
                        leadingIcon = Icons.Rounded.Home,
                    )
                }
            }
            AccessibleSecondaryButton(
                text = "Android SIM 설정 열기 (안내 전용)",
                onClick = onOpenSimSettings,
                leadingIcon = Icons.Rounded.Settings,
            )
        },
    ) {
        Text(
            text = "4가지 상태를 서로 따로 확인해 주세요",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        if (confirmation.allConfirmed) {
            InfoCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                borderColor = MaterialTheme.colorScheme.primary,
            ) {
                EvidenceStatusBadge(
                    label = "사용자 확인됨 · 4가지 모두 정상",
                    tone = BadgeTone.SUCCESS,
                    liveRegion = true,
                )
                Text(
                    text = "새 eSIM과 기존 물리 USIM이 모두 정상 작동하는 것으로 직접 확인되었습니다. (플랫폼 자동 검증이 아닌 사용자 확인 결과입니다.)",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            PhysicalUsimSafetyBanner()
        }

        ConfirmationQuestionCard(
            title = "1. eSIM 프로필 표시",
            question = "Android SIM 설정 목록에 새 eSIM 프로필이 보이나요?",
            status = confirmation.installed,
            onSelect = { onUpdateConfirmation(confirmation.copy(installed = it)) },
        )

        ConfirmationQuestionCard(
            title = "2. eSIM 회선 켜짐",
            question = "새 eSIM 회선 스위치가 켜짐 상태인가요?",
            status = confirmation.lineActive,
            onSelect = { onUpdateConfirmation(confirmation.copy(lineActive = it)) },
        )

        ConfirmationQuestionCard(
            title = "3. eSIM 데이터 작동",
            question = "Wi-Fi를 끈 상태에서 새 eSIM 데이터가 정상적으로 연결되나요?",
            status = confirmation.dataWorking,
            onSelect = { onUpdateConfirmation(confirmation.copy(dataWorking = it)) },
        )

        ConfirmationQuestionCard(
            title = "4. 물리 USIM 유지 및 정상 작동",
            question = "기존 물리 USIM이 꺼지지 않고 통화·문자·데이터가 이전과 동일하게 작동하나요?",
            status = confirmation.physicalUsimContinuous,
            onSelect = { onUpdateConfirmation(confirmation.copy(physicalUsimContinuous = it)) },
        )
    }
}

@Composable
private fun ConfirmationQuestionCard(
    title: String,
    question: String,
    status: ConfirmationStatus,
    onSelect: (ConfirmationStatus) -> Unit,
) {
    val (badgeText, badgeTone) = when (status) {
        ConfirmationStatus.UNANSWERED -> "미확인 · 선택 필요" to BadgeTone.INFO
        ConfirmationStatus.CONFIRMED -> "사용자 확인됨 · 정상" to BadgeTone.SUCCESS
        ConfirmationStatus.ISSUE_REPORTED -> "사용자 보고 · 문제 있음" to BadgeTone.WARNING
    }

    InfoCard {
        EvidenceStatusBadge(label = badgeText, tone = badgeTone)
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = question,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = true,
        )
        // Stacked full-width buttons ensure clean wrapping on compact phones and 200% font scale.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (status == ConfirmationStatus.CONFIRMED) {
                AccessiblePrimaryButton(
                    text = "예, 정상입니다 (선택됨)",
                    onClick = { onSelect(ConfirmationStatus.CONFIRMED) },
                )
            } else {
                AccessibleSecondaryButton(
                    text = "예, 정상입니다",
                    onClick = { onSelect(ConfirmationStatus.CONFIRMED) },
                )
            }
            if (status == ConfirmationStatus.ISSUE_REPORTED) {
                AccessiblePrimaryButton(
                    text = "문제가 있습니다 (선택됨)",
                    onClick = { onSelect(ConfirmationStatus.ISSUE_REPORTED) },
                )
            } else {
                AccessibleSecondaryButton(
                    text = "문제가 있습니다",
                    onClick = { onSelect(ConfirmationStatus.ISSUE_REPORTED) },
                )
            }
        }
    }
}
