package com.tnstory.mobileappusim.feature.recovery

import com.tnstory.mobileappusim.core.model.PlatformActivationOutcome
import com.tnstory.mobileappusim.core.platform.EsimCapabilitySnapshot

/** Builds strictly non-secret support checklists for carrier or gift-sender inquiries. */
object SupportRouter {
    fun actionLabel(action: RecoveryAction): String = when (action) {
        RecoveryAction.RETRY_IMPORT -> "QR 이미지 다시 가져오기"
        RecoveryAction.SWITCH_TO_MANUAL -> "코드/링크 직접 입력하기"
        RecoveryAction.OPEN_SIM_SETTINGS_GUIDE -> "Android SIM 설정 열기 (안내 전용)"
        RecoveryAction.GO_TO_CONFIRMATION -> "상태 확인 화면으로 이동"
        RecoveryAction.GO_TO_HELP -> "초보자 도움말 보기"
        RecoveryAction.GO_TO_COMPATIBILITY -> "기기 호환성 다시 확인"
    }

    fun buildNonSecretChecklist(
        trigger: RecoveryTrigger,
        capability: EsimCapabilitySnapshot,
        outcome: PlatformActivationOutcome,
    ): String {
        val outcomeName = outcome::class.simpleName ?: "Unknown"
        return buildString {
            appendLine("• Android API: ${capability.androidApiLevel}")
            appendLine("• eSIM 하드웨어 기능: ${if (capability.hasEsimHardwareFeature) "지원" else "미확인/미지원"}")
            appendLine("• eUICC 관리 활성화: ${if (capability.isEuiccEnabled) "활성" else "비활성"}")
            appendLine("• 안내 분류: ${trigger.name}")
            appendLine("• 최근 상태 코드: $outcomeName")
            append("• 보안 안내: 활성화 코드, QR 이미지, 링크, 전화번호는 포함되지 않습니다.")
        }
    }
}
