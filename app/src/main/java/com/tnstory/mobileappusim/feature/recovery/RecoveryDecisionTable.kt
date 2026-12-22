package com.tnstory.mobileappusim.feature.recovery

import com.tnstory.mobileappusim.core.model.EvidenceLevel
import com.tnstory.mobileappusim.core.model.EvidenceSource

enum class RecoveryTrigger {
    PARSER_OR_RESOURCE_REJECTED,
    PICKER_OR_SCANNER_UNAVAILABLE_OR_TIMEOUT,
    ESIM_HARDWARE_ABSENT,
    EUICC_UNAVAILABLE,
    RESOLVABLE_CALLBACK,
    CALLBACK_OK_NEEDS_USER_REPORT,
    CALLBACK_ERROR,
    RESOLUTION_RETURN_OR_NO_CALLBACK,
    MANAGEMENT_RETURN,
    USER_REPORT_PROFILE_ISSUE,
    USER_REPORT_LINE_ISSUE,
    USER_REPORT_DATA_ISSUE,
    USER_REPORT_PHYSICAL_USIM_ISSUE,
    UNKNOWN,
}

enum class RecoveryAction {
    RETRY_IMPORT,
    SWITCH_TO_MANUAL,
    OPEN_SIM_SETTINGS_GUIDE,
    GO_TO_CONFIRMATION,
    GO_TO_HELP,
    GO_TO_COMPATIBILITY,
}

data class RecoveryGuidance(
    val trigger: RecoveryTrigger,
    val evidenceSource: EvidenceSource,
    val evidenceLevel: EvidenceLevel,
    val title: String,
    val explanation: String,
    val safeSteps: List<String>,
    val usimSafetyNote: String,
    val recommendedActions: List<RecoveryAction>,
)

/**
 * Evidence-gated recovery decision table preserving the exact safe wording contract.
 * Never recommends deleting profiles, performing network resets, or disabling physical USIM.
 */
object RecoveryDecisionTable {
    private const val DEFAULT_USIM_SAFETY =
        "현재 사용 중인 물리 USIM은 그대로 두세요. 기존 회선을 끄거나 네트워크를 초기화하지 않는 것이 안전합니다."

    private val entries: Map<RecoveryTrigger, RecoveryGuidance> = mapOf(
        RecoveryTrigger.PARSER_OR_RESOURCE_REJECTED to RecoveryGuidance(
            trigger = RecoveryTrigger.PARSER_OR_RESOURCE_REJECTED,
            evidenceSource = EvidenceSource.LOCAL_PARSER,
            evidenceLevel = EvidenceLevel.CONFIRMED_LOCAL,
            title = "활성화 코드를 안전하게 읽지 못했습니다",
            explanation = "입력한 이미지, 코드 또는 링크에서 지원하는 eSIM 활성화 형식을 확인하지 못했습니다. 입력 원문은 저장되거나 화면에 다시 표시되지 않습니다.",
            safeSteps = listOf(
                "원본 QR 이미지가 흐리거나 잘리지 않았는지 확인하고 다시 선택해 보세요.",
                "직접 입력 시에는 LPA: 접두사 없이 1\$로 시작하는 본문만 입력해 주세요.",
                "계속 실패하면 선물 발송처나 통신사에 지원 형식 여부를 문의해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.RETRY_IMPORT,
                RecoveryAction.SWITCH_TO_MANUAL,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.PICKER_OR_SCANNER_UNAVAILABLE_OR_TIMEOUT to RecoveryGuidance(
            trigger = RecoveryTrigger.PICKER_OR_SCANNER_UNAVAILABLE_OR_TIMEOUT,
            evidenceSource = EvidenceSource.LOCAL_COMPONENT,
            evidenceLevel = EvidenceLevel.CONFIRMED_LOCAL,
            title = "가져오기 방법이 완료되지 않았습니다",
            explanation = "이미지 선택 취소, 스캐너 미지원 또는 5초 처리 제한 시간 초과로 작업이 중단되었습니다. 시간 초과된 이전 결과는 무시됩니다.",
            safeSteps = listOf(
                "다른 QR 이미지를 선택하거나 직접 코드 입력 방식을 사용해 보세요.",
                "해상도가 매우 큰 이미지라면 화면 캡처본처럼 가벼운 이미지로 다시 시도할 수 있습니다.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.RETRY_IMPORT,
                RecoveryAction.SWITCH_TO_MANUAL,
            ),
        ),
        RecoveryTrigger.ESIM_HARDWARE_ABSENT to RecoveryGuidance(
            trigger = RecoveryTrigger.ESIM_HARDWARE_ABSENT,
            evidenceSource = EvidenceSource.ANDROID_FEATURE,
            evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM,
            title = "이 기기에서 eSIM 기능을 확인하지 못했습니다",
            explanation = "Android 시스템이 eSIM 하드웨어 지원 기능(FEATURE_TELEPHONY_EUICC)을 보고하지 않았습니다.",
            safeSteps = listOf(
                "기기 모델과 구매 국가별 eSIM 지원 여부를 제조사 또는 통신사에 확인해 주세요.",
                "선물받은 eSIM을 다른 지원 기기에서 사용할 수 있는지 발송처에 문의해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.GO_TO_COMPATIBILITY,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.EUICC_UNAVAILABLE to RecoveryGuidance(
            trigger = RecoveryTrigger.EUICC_UNAVAILABLE,
            evidenceSource = EvidenceSource.EUICC_MANAGER,
            evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM,
            title = "현재 eSIM 관리 기능이 비활성 상태입니다",
            explanation = "하드웨어 기능은 있으나 시스템 eUICC 관리 기능이 비활성화되어 있습니다. 비활성 원인은 앱이 확정할 수 없습니다(미확인).",
            safeSteps = listOf(
                "Android SIM 설정 화면에서 eSIM 관리 메뉴가 표시되는지 확인해 주세요.",
                "기기 통신사 잠금이나 관리 정책 제한 여부는 제조사·통신사에 문의해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.GO_TO_COMPATIBILITY,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.RESOLVABLE_CALLBACK to RecoveryGuidance(
            trigger = RecoveryTrigger.RESOLVABLE_CALLBACK,
            evidenceSource = EvidenceSource.ANDROID_CALLBACK,
            evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM,
            title = "Android 시스템 확인 단계가 필요합니다",
            explanation = "시스템 콜백이 추가 사용자 동의나 확인 절차를 요청했습니다. 이 앱은 대신 승인하지 않습니다.",
            safeSteps = listOf(
                "활성화 상태 화면에서 시스템 확인 단계 열기 버튼을 눌러 안내를 완료해 주세요.",
                "시스템 화면이 닫혀도 최종 결과는 새 콜백이 도착해야 확정됩니다.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.GO_TO_HELP,
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
            ),
        ),
        RecoveryTrigger.CALLBACK_OK_NEEDS_USER_REPORT to RecoveryGuidance(
            trigger = RecoveryTrigger.CALLBACK_OK_NEEDS_USER_REPORT,
            evidenceSource = EvidenceSource.ANDROID_CALLBACK,
            evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM,
            title = "시스템이 작업 완료를 알렸습니다",
            explanation = "콜백 완료는 Android 다운로드 단계 기준입니다. 실제 프로필 표시, 회선 켜짐, 데이터 작동, 물리 USIM 유지 여부는 직접 확인해야 합니다.",
            safeSteps = listOf(
                "확인 화면에서 4가지 항목을 차례로 점검해 주세요.",
                "아직 회선이나 데이터가 동작하지 않아도 기존 물리 USIM 설정은 바꾸지 마세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.GO_TO_CONFIRMATION,
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
            ),
        ),
        RecoveryTrigger.CALLBACK_ERROR to RecoveryGuidance(
            trigger = RecoveryTrigger.CALLBACK_ERROR,
            evidenceSource = EvidenceSource.ANDROID_CALLBACK,
            evidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM,
            title = "Android 시스템이 오류를 보고했습니다",
            explanation = "시스템 콜백에서 활성화 단계가 완료되지 않았다고 응답했습니다. 세부 통신사 원인은 앱에서 단정하지 않습니다.",
            safeSteps = listOf(
                "안정적인 Wi-Fi 환경인지 확인한 뒤 새 코드 또는 같은 QR 이미지로 재시도 가능 여부를 발송처에 확인하세요.",
                "이미 사용된 코드인지 통신사·선물 발송처에 점검을 요청해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.RETRY_IMPORT,
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.RESOLUTION_RETURN_OR_NO_CALLBACK to RecoveryGuidance(
            trigger = RecoveryTrigger.RESOLUTION_RETURN_OR_NO_CALLBACK,
            evidenceSource = EvidenceSource.FRAMEWORK_ACTIVITY_RETURN,
            evidenceLevel = EvidenceLevel.UNVERIFIED,
            title = "시스템 결과를 아직 확인하지 못했습니다",
            explanation = "시스템 화면 복귀나 5분 경과만으로는 성공 또는 실패를 확정할 수 없습니다.",
            safeSteps = listOf(
                "Android SIM 설정 화면에서 새 eSIM 프로필이 추가되었는지 먼저 살펴보세요.",
                "추가되지 않았다면 발송처에 코드 상태를 확인한 뒤 다시 시도해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.GO_TO_CONFIRMATION,
                RecoveryAction.RETRY_IMPORT,
            ),
        ),
        RecoveryTrigger.MANAGEMENT_RETURN to RecoveryGuidance(
            trigger = RecoveryTrigger.MANAGEMENT_RETURN,
            evidenceSource = EvidenceSource.FRAMEWORK_ACTIVITY_RETURN,
            evidenceLevel = EvidenceLevel.UNVERIFIED,
            title = "SIM 설정 화면에서 돌아왔습니다",
            explanation = "Android SIM 설정 화면은 안내 전용이며, 돌아온 사실만으로 eSIM 활성화가 증명되지 않습니다.",
            safeSteps = listOf(
                "설정에서 변경한 내용을 바탕으로 확인 화면의 4가지 항목을 직접 점검해 주세요.",
                "설정을 더 진행하려면 다시 SIM 설정 안내를 열 수 있습니다.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.GO_TO_CONFIRMATION,
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.RETRY_IMPORT,
            ),
        ),
        RecoveryTrigger.USER_REPORT_PROFILE_ISSUE to RecoveryGuidance(
            trigger = RecoveryTrigger.USER_REPORT_PROFILE_ISSUE,
            evidenceSource = EvidenceSource.USER_REPORT,
            evidenceLevel = EvidenceLevel.USER_REPORTED,
            title = "eSIM 프로필이 보이지 않을 때 점검",
            explanation = "사용자 확인 기준으로 프로필 표시 문제가 보고되었습니다. 근본 원인은 아직 미확인입니다.",
            safeSteps = listOf(
                "Android SIM 설정 화면의 SIM 목록을 새로 확인해 보세요.",
                "잠시 기다린 뒤에도 보이지 않으면 통신사·선물 발송처에 프로파일 상태를 확인해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.GO_TO_CONFIRMATION,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.USER_REPORT_LINE_ISSUE to RecoveryGuidance(
            trigger = RecoveryTrigger.USER_REPORT_LINE_ISSUE,
            evidenceSource = EvidenceSource.USER_REPORT,
            evidenceLevel = EvidenceLevel.USER_REPORTED,
            title = "eSIM 회선이 켜지지 않을 때 점검",
            explanation = "사용자 확인 기준으로 회선 활성 문제가 보고되었습니다. 근본 원인은 미확인입니다.",
            safeSteps = listOf(
                "SIM 설정에서 새 eSIM 회선 스위치가 켜져 있는지 확인하되 기존 물리 USIM 스위치는 유지하세요.",
                "문제가 계속되면 개통 시점이나 통신사 제한 여부를 문의해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.GO_TO_CONFIRMATION,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.USER_REPORT_DATA_ISSUE to RecoveryGuidance(
            trigger = RecoveryTrigger.USER_REPORT_DATA_ISSUE,
            evidenceSource = EvidenceSource.USER_REPORT,
            evidenceLevel = EvidenceLevel.USER_REPORTED,
            title = "eSIM 데이터가 동작하지 않을 때 점검",
            explanation = "사용자 확인 기준으로 모바일 데이터 문제가 보고되었습니다. 근본 원인은 미확인입니다.",
            safeSteps = listOf(
                "SIM 설정에서 eSIM 요금제의 사용 가능 지역·시작일과 데이터 로밍 안내를 확인해 주세요.",
                "기본 데이터 SIM을 바꾸기 전에 기존 물리 USIM 통화/문자 유지 여부를 먼저 확인하세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.GO_TO_CONFIRMATION,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.USER_REPORT_PHYSICAL_USIM_ISSUE to RecoveryGuidance(
            trigger = RecoveryTrigger.USER_REPORT_PHYSICAL_USIM_ISSUE,
            evidenceSource = EvidenceSource.USER_REPORT,
            evidenceLevel = EvidenceLevel.USER_REPORTED,
            title = "물리 USIM 상태 우선 점검이 필요합니다",
            explanation = "기존 물리 USIM의 연결 문제가 보고되었습니다. 추가 eSIM 시도는 잠시 멈추고 기존 회선을 먼저 확인하세요.",
            safeSteps = listOf(
                "SIM 설정에서 물리 USIM이 켜져 있고 기본 통화/문자 설정이 유지되는지 살펴보세요.",
                "신호가 돌아오지 않으면 통신사 고객센터에 물리 USIM 회선 상태 점검을 요청해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
        RecoveryTrigger.UNKNOWN to RecoveryGuidance(
            trigger = RecoveryTrigger.UNKNOWN,
            evidenceSource = EvidenceSource.NONE,
            evidenceLevel = EvidenceLevel.UNVERIFIED,
            title = "현재 상태를 확정하지 못했습니다",
            explanation = "확인 가능한 플랫폼 증거가 부족합니다. 안전한 방법으로 상태를 다시 점검할 수 있습니다.",
            safeSteps = listOf(
                "SIM 설정 화면에서 현재 SIM 목록과 물리 USIM 상태를 먼저 확인하세요.",
                "필요하면 처음 단계나 도움말에서 안내를 다시 확인해 주세요.",
            ),
            usimSafetyNote = DEFAULT_USIM_SAFETY,
            recommendedActions = listOf(
                RecoveryAction.OPEN_SIM_SETTINGS_GUIDE,
                RecoveryAction.RETRY_IMPORT,
                RecoveryAction.GO_TO_HELP,
            ),
        ),
    )

    fun guidanceFor(trigger: RecoveryTrigger): RecoveryGuidance =
        entries[trigger] ?: entries.getValue(RecoveryTrigger.UNKNOWN)

    fun allEntries(): List<RecoveryGuidance> = RecoveryTrigger.entries.map { guidanceFor(it) }
}
