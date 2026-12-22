package com.tnstory.mobileappusim.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import com.tnstory.mobileappusim.core.model.JourneyStage
import com.tnstory.mobileappusim.data.preferences.NonSensitiveProgress

@Composable
fun HomeScreen(
    savedProgress: NonSensitiveProgress,
    onStartSetup: () -> Unit,
    onResumeStage: (JourneyStage) -> Unit,
    onCheckCompatibility: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    MobileResponsiveScaffold(
        title = "eSIM 도우미",
        onOpenHelp = onOpenHelp,
        bottomContent = {
            AccessiblePrimaryButton(
                text = "eSIM 설정 시작하기",
                onClick = onStartSetup,
                leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
            )
            AccessibleSecondaryButton(
                text = "기기 호환성 먼저 확인",
                onClick = onCheckCompatibility,
                leadingIcon = Icons.Rounded.Search,
            )
        },
    ) {
        Text(
            text = "기존 물리 USIM을 지키면서 선물받은 eSIM을 차근차근 설정해 보세요",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            softWrap = true,
            modifier = Modifier.semantics { heading() },
        )

        PhysicalUsimSafetyBanner()

        if (savedProgress.hasCompletedIntro &&
            savedProgress.lastStage != JourneyStage.HOME &&
            savedProgress.lastStage != JourneyStage.HELP
        ) {
            InfoCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                borderColor = MaterialTheme.colorScheme.primary,
            ) {
                EvidenceStatusBadge(
                    label = "이어서 진행 가능 (비민감 단계만 저장됨)",
                    tone = BadgeTone.INFO,
                )
                Text(
                    text = "마지막 단계: ${savedProgress.lastStage.koreanLabel()}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "활성화 코드나 QR 이미지는 기기에 저장되지 않으므로 필요할 때 다시 선택합니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AccessibleSecondaryButton(
                    text = "${savedProgress.lastStage.koreanLabel()} 화면 열기",
                    onClick = { onResumeStage(savedProgress.lastStage) },
                )
            }
        }

        InfoCard {
            Text(
                text = "간단한 3단계 안내",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            StepRow(
                number = "1",
                title = "기기 지원 및 물리 USIM 확인",
                description = "eSIM 하드웨어 지원과 eUICC 활성 상태를 시스템 사실 기준으로 점검합니다.",
            )
            StepRow(
                number = "2",
                title = "선물 QR 이미지 또는 코드 전달",
                description = "앱은 네트워크를 사용하지 않고 기기 안에서만 검증한 뒤 Android 시스템으로 1회 전달합니다.",
            )
            StepRow(
                number = "3",
                title = "직접 확인 및 안전한 복구 안내",
                description = "프로필 표시, 회선, 데이터, 물리 USIM 유지 여부를 4가지로 나눠 확인합니다.",
            )
        }

        InfoCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "기기 내부에서만 처리되는 개인정보 원칙",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Text(
                text = "이 앱은 인터넷, 카메라, 저장소, 전화 상태 권한을 요구하지 않으며, 계정이나 외부 서버를 사용하지 않습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AccessibleSecondaryButton(
                text = "초보자 도움말 및 자주 묻는 질문",
                onClick = onOpenHelp,
                leadingIcon = Icons.Rounded.Info,
            )
        }
    }
}

@Composable
private fun StepRow(
    number: String,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EvidenceStatusBadge(
            label = number,
            tone = BadgeTone.INFO,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true,
            )
        }
    }
}

private fun JourneyStage.koreanLabel(): String = when (this) {
    JourneyStage.HOME -> "처음 화면"
    JourneyStage.COMPATIBILITY -> "기기 호환성 확인"
    JourneyStage.IMPORT_GIFT -> "선물 QR/코드 가져오기"
    JourneyStage.ACTIVATION -> "시스템 활성화 상태"
    JourneyStage.CONFIRMATION -> "완료 항목 확인"
    JourneyStage.RECOVERY -> "안전한 복구 안내"
    JourneyStage.HELP -> "초보자 도움말"
}
