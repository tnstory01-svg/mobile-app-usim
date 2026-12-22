package com.tnstory.mobileappusim.feature.activation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tnstory.mobileappusim.core.designsystem.AccessiblePrimaryButton
import com.tnstory.mobileappusim.core.designsystem.AccessibleSecondaryButton
import com.tnstory.mobileappusim.core.designsystem.BadgeTone
import com.tnstory.mobileappusim.core.designsystem.EvidenceStatusBadge
import com.tnstory.mobileappusim.core.designsystem.InfoCard
import com.tnstory.mobileappusim.core.designsystem.MobileResponsiveScaffold
import com.tnstory.mobileappusim.core.designsystem.PhysicalUsimSafetyBanner
import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import kotlinx.coroutines.delay

@Composable
fun ActivationScreen(
    outcome: PlatformActivationOutcome,
    deadlineAtMillis: Long?,
    onCheckTimeout: (Long) -> Unit,
    onLaunchResolution: () -> Unit,
    onOpenSimSettingsGuide: () -> Unit,
    onGoToConfirmation: () -> Unit,
    onOpenRecovery: () -> Unit,
    onRetryImport: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(deadlineAtMillis) {
        if (deadlineAtMillis != null) {
            while (true) {
                val current = System.currentTimeMillis()
                nowMillis = current
                onCheckTimeout(current)
                if (current >= deadlineAtMillis) {
                    break
                }
                delay(1_000L)
            }
        }
    }

    val remainingSeconds = deadlineAtMillis?.let { ((it - nowMillis).coerceAtLeast(0L) / 1000L) }
    val description = outcome.describeKorean()

    MobileResponsiveScaffold(
        title = "시스템 활성화 상태",
        stepIndex = 3,
        totalSteps = 4,
        onNavigateBack = onNavigateBack,
        onOpenHelp = onOpenHelp,
        bottomContent = {
            when (outcome) {
                is PlatformActivationOutcome.InitialCallbackResolvableError -> {
                    if (outcome.canLaunchResolution) {
                        AccessiblePrimaryButton(
                            text = "Android 시스템 확인 단계 열기",
                            onClick = onLaunchResolution,
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        )
                    } else {
                        AccessiblePrimaryButton(
                            text = "해결 안내 보기",
                            onClick = onOpenRecovery,
                        )
                    }
                }
                PlatformActivationOutcome.InitialCallbackOk,
                PlatformActivationOutcome.ResolutionCallbackOk,
                -> {
                    AccessiblePrimaryButton(
                        text = "완료 항목 직접 확인하기",
                        onClick = onGoToConfirmation,
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    )
                }
                is PlatformActivationOutcome.AppSubmissionFailedLocally,
                PlatformActivationOutcome.InitialCallbackError,
                PlatformActivationOutcome.ResolutionCallbackError,
                PlatformActivationOutcome.ResolutionCallbackResolvableError,
                PlatformActivationOutcome.ResolutionLaunchFailedLocally,
                PlatformActivationOutcome.PlatformOutcomeUnknown,
                -> {
                    AccessiblePrimaryButton(
                        text = "안전한 복구 안내 보기",
                        onClick = onOpenRecovery,
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    )
                    AccessibleSecondaryButton(
                        text = "QR/코드 다시 가져오기",
                        onClick = onRetryImport,
                        leadingIcon = Icons.Rounded.Refresh,
                    )
                }
                PlatformActivationOutcome.ManagementUiReturned -> {
                    AccessiblePrimaryButton(
                        text = "완료 항목 직접 확인하기",
                        onClick = onGoToConfirmation,
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    )
                    AccessibleSecondaryButton(
                        text = "QR/코드 다시 가져오기",
                        onClick = onRetryImport,
                    )
                }
                PlatformActivationOutcome.Idle -> {
                    AccessiblePrimaryButton(
                        text = "QR/코드 가져오기로 이동",
                        onClick = onRetryImport,
                    )
                }
                PlatformActivationOutcome.AppSubmissionStarted,
                is PlatformActivationOutcome.AppSubmissionDispatched,
                is PlatformActivationOutcome.ResolutionUiLaunched,
                is PlatformActivationOutcome.ResolutionUiReturned,
                -> {
                    AccessibleSecondaryButton(
                        text = "현재 상태 기준 안내 보기",
                        onClick = onOpenRecovery,
                    )
                }
            }
            AccessibleSecondaryButton(
                text = "Android SIM 설정 열기 (안내 전용)",
                onClick = onOpenSimSettingsGuide,
                leadingIcon = Icons.Rounded.Settings,
            )
        },
    ) {
        Text(
            text = "앱 전달 사실과 Android 콜백 결과를 구분해 보여드립니다",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        InfoCard {
            EvidenceStatusBadge(
                label = description.badge,
                tone = description.tone,
                liveRegion = true,
            )
            Text(
                text = description.title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = description.detail,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true,
            )
            if (remainingSeconds != null && description.showSpinner) {
                val mins = remainingSeconds / 60L
                val secs = remainingSeconds % 60L
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(
                        text = "시스템 콜백 대기 중 (남은 시간 %d:%02d)".format(mins, secs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        PhysicalUsimSafetyBanner()

        InfoCard {
            Text(
                text = "안내 전용 설정 주의사항",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = "Android SIM 설정 화면은 활성화 코드를 전달하지 않으며, 설정 화면에서 돌아오는 것만으로 설치 성공을 확정하지 않습니다. (switchAfterDownload=false로 물리 USIM 자동 전환을 막고 있습니다.)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class OutcomeDisplay(
    val badge: String,
    val title: String,
    val detail: String,
    val tone: BadgeTone,
    val showSpinner: Boolean = false,
)

private fun PlatformActivationOutcome.describeKorean(): OutcomeDisplay = when (this) {
    PlatformActivationOutcome.Idle -> OutcomeDisplay(
        badge = "대기 중 · 미확인",
        title = "아직 시스템에 전달된 요청이 없습니다",
        detail = "이전 단계에서 QR 이미지나 활성화 코드를 검증한 뒤 시스템에 전달해 주세요.",
        tone = BadgeTone.INFO,
    )
    PlatformActivationOutcome.AppSubmissionStarted -> OutcomeDisplay(
        badge = "앱 내부 전환 · 플랫폼 미확인",
        title = "시스템 요청을 준비하고 있습니다",
        detail = "앱 내부 호출 시작 단계이며 아직 Android 응답이 도착하지 않았습니다.",
        tone = BadgeTone.INFO,
        showSpinner = true,
    )
    is PlatformActivationOutcome.AppSubmissionDispatched -> OutcomeDisplay(
        badge = "앱 전달됨 · 플랫폼 미확인",
        title = "Android 시스템에 다운로드 요청을 전달했습니다",
        detail = "전달 완료는 설치 성공이 아닙니다. 최대 5분 이내 도착하는 Android 시스템 콜백을 기다립니다.",
        tone = BadgeTone.INFO,
        showSpinner = true,
    )
    is PlatformActivationOutcome.AppSubmissionFailedLocally -> OutcomeDisplay(
        badge = "로컬 확인됨 · 요청 미전달",
        title = "로컬 호출 단계에서 요청이 거절되었습니다",
        detail = when (reason) {
            PlatformActivationOutcome.LocalSubmissionFailureReason.ESIM_UNSUPPORTED ->
                "기기에서 eSIM 하드웨어 기능을 보고하지 않았습니다."
            PlatformActivationOutcome.LocalSubmissionFailureReason.ESIM_DISABLED ->
                "현재 eUICC 관리 기능이 비활성 상태입니다."
            PlatformActivationOutcome.LocalSubmissionFailureReason.ALREADY_IN_PROGRESS ->
                "이미 대기 중인 요청이 있습니다."
            PlatformActivationOutcome.LocalSubmissionFailureReason.REQUEST_REJECTED ->
                "시스템 보안 정책 또는 입력 인자 검증에서 요청이 거절되었습니다."
            PlatformActivationOutcome.LocalSubmissionFailureReason.SUBMISSION_CONSUMED ->
                "1회용 요청이 이미 사용되었습니다. 다시 가져오기를 진행해 주세요."
        },
        tone = BadgeTone.ERROR,
    )
    PlatformActivationOutcome.InitialCallbackOk -> OutcomeDisplay(
        badge = "플랫폼 확인됨 · 초기 콜백 성공",
        title = "Android 시스템이 작업 완료를 알렸습니다",
        detail = "시스템 다운로드 단계가 완료되었습니다. 실제 프로필·회선·데이터·물리 USIM 상태는 다음 화면에서 직접 확인해 주세요.",
        tone = BadgeTone.SUCCESS,
    )
    is PlatformActivationOutcome.InitialCallbackResolvableError -> OutcomeDisplay(
        badge = "플랫폼 확인됨 · 추가 확인 필요",
        title = "Android 시스템 확인 단계가 필요합니다",
        detail = if (canLaunchResolution) {
            "아래 버튼으로 시스템 확인 화면을 열어 동의 절차를 진행해 주세요. 최종 결과는 새 콜백으로 확인됩니다."
        } else {
            "앱 프로세스가 재시작되어 임시 시스템 확인 데이터를 보유하지 않습니다. 안전한 복구 안내를 따라주세요."
        },
        tone = BadgeTone.WARNING,
    )
    PlatformActivationOutcome.InitialCallbackError -> OutcomeDisplay(
        badge = "플랫폼 확인됨 · 초기 콜백 오류",
        title = "시스템이 활성화 오류를 보고했습니다",
        detail = "정확한 통신사 내부 원인은 앱이 확정할 수 없습니다. 복구 안내를 확인해 주세요.",
        tone = BadgeTone.ERROR,
    )
    PlatformActivationOutcome.ResolutionLaunchFailedLocally -> OutcomeDisplay(
        badge = "로컬 확인됨 · 확인 화면 실행 실패",
        title = "시스템 확인 화면을 열지 못했습니다",
        detail = "이 경우 플랫폼 콜백 성공/실패를 주장할 수 없습니다. 복구 안내를 따라주세요.",
        tone = BadgeTone.ERROR,
    )
    is PlatformActivationOutcome.ResolutionUiLaunched -> OutcomeDisplay(
        badge = "앱 내부 전환 · 결과 대기 중",
        title = "시스템 확인 화면을 열었습니다",
        detail = "화면이 닫혀도 최종 결과는 새 Android 콜백으로만 확정됩니다.",
        tone = BadgeTone.INFO,
        showSpinner = true,
    )
    is PlatformActivationOutcome.ResolutionUiReturned -> OutcomeDisplay(
        badge = "화면 복귀 · 미확인 (비종료 상태)",
        title = "시스템 확인 화면에서 돌아왔습니다",
        detail = "화면 복귀만으로는 성공이나 실패를 확정할 수 없습니다. 남은 시간 동안 새 콜백을 기다립니다.",
        tone = BadgeTone.WARNING,
        showSpinner = true,
    )
    PlatformActivationOutcome.ResolutionCallbackOk -> OutcomeDisplay(
        badge = "플랫폼 확인됨 · 최종 콜백 성공",
        title = "확인 절차 이후 시스템 완료 콜백을 받았습니다",
        detail = "다음 화면에서 프로필, 회선, 데이터, 물리 USIM 유지 여부를 4가지로 나눠 확인해 주세요.",
        tone = BadgeTone.SUCCESS,
    )
    PlatformActivationOutcome.ResolutionCallbackResolvableError -> OutcomeDisplay(
        badge = "플랫폼 확인됨 · 추가 해결 반복 불가",
        title = "시스템이 다시 추가 확인을 요청했습니다",
        detail = "안전 정책상 요청 체인당 1회만 확인 화면을 엽니다. 복구 안내를 확인해 주세요.",
        tone = BadgeTone.WARNING,
    )
    PlatformActivationOutcome.ResolutionCallbackError -> OutcomeDisplay(
        badge = "플랫폼 확인됨 · 최종 콜백 오류",
        title = "확인 절차 이후 시스템 오류 콜백을 받았습니다",
        detail = "안전한 복구 안내를 확인하고 통신사·선물 발송처에 코드 상태를 문의해 주세요.",
        tone = BadgeTone.ERROR,
    )
    PlatformActivationOutcome.PlatformOutcomeUnknown -> OutcomeDisplay(
        badge = "미확인 · 콜백 미수신",
        title = "5분 동안 시스템 콜백이 도착하지 않았습니다",
        detail = "성공이나 실패로 단정하지 않습니다. 늦게 도착하는 콜백은 무시되며, SIM 설정 목록을 직접 확인해 주세요.",
        tone = BadgeTone.WARNING,
    )
    PlatformActivationOutcome.ManagementUiReturned -> OutcomeDisplay(
        badge = "설정 복귀 · 미확인 (안내 전용)",
        title = "Android SIM 설정 화면에서 돌아왔습니다",
        detail = "설정 복귀 사실만으로는 활성화 성공이 증명되지 않습니다. 확인 화면에서 직접 점검해 주세요.",
        tone = BadgeTone.INFO,
    )
}
