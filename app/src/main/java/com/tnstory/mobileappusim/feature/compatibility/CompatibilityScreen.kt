package com.tnstory.mobileappusim.feature.compatibility

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
import com.tnstory.mobileappusim.core.platform.EsimCapabilitySnapshot

@Composable
fun CompatibilityScreen(
    snapshot: EsimCapabilitySnapshot,
    physicalUsimBeforeChecked: Boolean,
    onPhysicalUsimCheckedChange: (Boolean) -> Unit,
    onRefreshCapability: () -> Unit,
    onProceedToImport: () -> Unit,
    onOpenRecovery: () -> Unit,
    onOpenSimSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    MobileResponsiveScaffold(
        title = "기기 호환성 확인",
        stepIndex = 1,
        totalSteps = 4,
        onNavigateBack = onNavigateBack,
        onOpenHelp = onOpenHelp,
        bottomContent = {
            if (snapshot.canAttemptPublicDownload) {
                AccessiblePrimaryButton(
                    text = "선물 QR/코드 가져오기로 이동",
                    enabled = physicalUsimBeforeChecked,
                    onClick = onProceedToImport,
                    leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                )
            } else {
                AccessiblePrimaryButton(
                    text = "안전한 해결 안내 보기",
                    onClick = onOpenRecovery,
                    leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                )
                AccessibleSecondaryButton(
                    text = "Android SIM 설정 열기 (안내 전용)",
                    onClick = onOpenSimSettings,
                    leadingIcon = Icons.Rounded.Settings,
                )
            }
            AccessibleSecondaryButton(
                text = "호환성 다시 확인",
                onClick = onRefreshCapability,
                leadingIcon = Icons.Rounded.Refresh,
            )
        },
    ) {
        Text(
            text = "이 기기에서 eSIM을 설정할 수 있는지 확인합니다",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        InfoCard {
            EvidenceStatusBadge(
                label = if (snapshot.hasEsimHardwareFeature) {
                    "플랫폼 확인됨 · eSIM 하드웨어 지원"
                } else {
                    "플랫폼 확인됨 · eSIM 기능 미보고"
                },
                tone = if (snapshot.hasEsimHardwareFeature) BadgeTone.SUCCESS else BadgeTone.ERROR,
                liveRegion = true,
            )
            Text(
                text = "Android API ${snapshot.androidApiLevel} 기준 FEATURE_TELEPHONY_EUICC 조회 결과입니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        InfoCard {
            EvidenceStatusBadge(
                label = if (snapshot.isEuiccEnabled) {
                    "플랫폼 확인됨 · eUICC 관리 활성"
                } else {
                    "플랫폼 확인됨 · eUICC 비활성 (원인 미확인)"
                },
                tone = if (snapshot.isEuiccEnabled) BadgeTone.SUCCESS else BadgeTone.WARNING,
                liveRegion = true,
            )
            Text(
                text = if (snapshot.isEuiccEnabled) {
                    "Android eUICC 관리자를 통해 공개 다운로드 요청을 시도할 수 있습니다."
                } else {
                    "비활성 원인은 앱이 확정할 수 없습니다(통신사 제한·기기 정책·설정 상태 등). 설정 안내를 참고해 주세요."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PhysicalUsimSafetyBanner()

        InfoCard {
            Text(
                text = "시작 전 물리 USIM 점검",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = physicalUsimBeforeChecked,
                        role = Role.Checkbox,
                        onValueChange = onPhysicalUsimCheckedChange,
                    )
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(
                    checked = physicalUsimBeforeChecked,
                    onCheckedChange = null,
                )
                Text(
                    text = "현재 사용 중인 물리 USIM의 통화·문자·데이터가 정상 작동함을 확인했습니다.",
                    style = MaterialTheme.typography.bodyLarge,
                    softWrap = true,
                )
            }
            if (!physicalUsimBeforeChecked && snapshot.canAttemptPublicDownload) {
                Text(
                    text = "다음 단계로 가기 전에 기존 회선 상태를 한 번 확인하고 체크해 주세요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
