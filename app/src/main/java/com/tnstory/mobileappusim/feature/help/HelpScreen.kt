package com.tnstory.mobileappusim.feature.help

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.tnstory.mobileappusim.core.designsystem.AccessibleSecondaryButton
import com.tnstory.mobileappusim.core.designsystem.BadgeTone
import com.tnstory.mobileappusim.core.designsystem.EvidenceStatusBadge
import com.tnstory.mobileappusim.core.designsystem.InfoCard
import com.tnstory.mobileappusim.core.designsystem.MobileResponsiveScaffold
import com.tnstory.mobileappusim.core.designsystem.PhysicalUsimSafetyBanner

@Composable
fun HelpScreen(
    onOpenSimSettings: () -> Unit,
    onNavigateBack: () -> Unit,
) {
    MobileResponsiveScaffold(
        title = "초보자 도움말",
        onNavigateBack = onNavigateBack,
        bottomContent = {
            AccessibleSecondaryButton(
                text = "Android SIM 설정 열기 (안내 전용)",
                onClick = onOpenSimSettings,
            )
            AccessibleSecondaryButton(
                text = "이전 화면으로 돌아가기",
                onClick = onNavigateBack,
            )
        },
    ) {
        Text(
            text = "처음 eSIM을 설정할 때 꼭 알아두면 좋은 내용",
            style = MaterialTheme.typography.headlineSmall,
            modifier = androidx.compose.ui.Modifier.semantics { heading() },
        )

        PhysicalUsimSafetyBanner()

        InfoCard {
            EvidenceStatusBadge(label = "개인정보 보호 약속", tone = BadgeTone.SUCCESS)
            Text(
                text = "활성화 코드·QR 이미지·선물 링크는 기기 밖으로 전송되거나 앱에 저장되지 않습니다.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = "오프라인 번들 QR 디코더를 사용하며, 앱은 INTERNET / CAMERA / STORAGE / PHONE_STATE 권한을 사용하지 않습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        InfoCard {
            EvidenceStatusBadge(label = "절대 하지 말아야 할 것", tone = BadgeTone.WARNING)
            Text(
                text = "• 작동 중인 물리 USIM을 빼거나 비활성화하지 마세요.\n• 문제를 해결하려고 eSIM 프로필을 섣불리 삭제하지 마세요. (일부 코드는 1회용입니다.)\n• 네트워크 설정 초기화를 함부로 실행하지 마세요.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        InfoCard {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "자주 묻는 질문",
                style = MaterialTheme.typography.titleMedium,
                modifier = androidx.compose.ui.Modifier.semantics { heading() },
            )
            Text(
                text = "Q. LPA:로 시작하는 코드와 1\$로 시작하는 코드는 무엇이 다른가요?",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = "QR 이미지에는 LPA:가 붙어 있지만, Android 시스템에 전달할 때는 LPA:를 떼고 1\$로 시작하는 본문만 전달합니다. 직접 입력할 때는 1\$부터 입력해 주세요.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Q. 확인 코드(Confirmation Code)를 앱에 입력해야 하나요?",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = "아니요. 이 앱은 확인 코드를 수집하거나 저장하지 않습니다. 통신사가 확인 코드를 요구하면 Android 시스템 확인 화면에서 직접 안내됩니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Q. Android SIM 설정 화면을 열었다가 돌아왔는데 성공한 건가요?",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = "아니요. SIM 설정 화면은 안내 전용이며, 돌아온 것만으로는 성공을 증명할 수 없습니다. 상태 확인 화면에서 4가지 항목을 직접 점검해 주세요.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
