package com.tnstory.mobileappusim.feature.importgift

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tnstory.mobileappusim.core.designsystem.AccessiblePrimaryButton
import com.tnstory.mobileappusim.core.designsystem.AccessibleSecondaryButton
import com.tnstory.mobileappusim.core.designsystem.BadgeTone
import com.tnstory.mobileappusim.core.designsystem.EvidenceStatusBadge
import com.tnstory.mobileappusim.core.designsystem.InfoCard
import com.tnstory.mobileappusim.core.designsystem.MobileResponsiveScaffold
import com.tnstory.mobileappusim.core.designsystem.PhysicalUsimSafetyBanner

@Composable
fun GiftImportScreen(
    viewModel: GiftImportViewModel,
    codeScanner: CodeScannerClient,
    openManualModeSignal: Int = 0,
    onNavigateToActivation: () -> Unit,
    onOpenRecoveryForBanner: (ImportErrorBanner) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val imagePicker = rememberQrImagePicker(
        onImageSelected = viewModel::onQrImageSelected,
        onCancelled = viewModel::onPickerCancelled,
    )

    LaunchedEffect(openManualModeSignal) {
        if (openManualModeSignal > 0) {
            viewModel.selectMode(ImportInputMode.MANUAL_BODY)
        }
    }

    LaunchedEffect(state.navigateToActivation) {
        if (state.navigateToActivation) {
            viewModel.consumeNavigationEvent()
            onNavigateToActivation()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onScreenExited()
        }
    }

    MobileResponsiveScaffold(
        title = "선물 QR/코드 가져오기",
        stepIndex = 2,
        totalSteps = 4,
        onNavigateBack = onNavigateBack,
        onOpenHelp = onOpenHelp,
        bottomContent = {
            if (state.selectedMode == ImportInputMode.QR_IMAGE && !state.isDecoding) {
                AccessiblePrimaryButton(
                    text = "갤러리에서 QR 이미지 선택",
                    onClick = imagePicker::open,
                    leadingIcon = Icons.Rounded.Add,
                )
            }
            if (state.isDecoding) {
                AccessibleSecondaryButton(
                    text = "읽기 중단",
                    onClick = viewModel::onCancelDecode,
                    leadingIcon = Icons.Rounded.Close,
                )
            }
        },
    ) {
        Text(
            text = "받은 QR 이미지나 코드를 안전하게 읽어 Android 시스템에 전달합니다",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        EvidenceStatusBadge(
            label = "보안 보호 중 · 화면 캡처 차단 · 기기 내부에서만 처리",
            tone = BadgeTone.INFO,
        )

        PhysicalUsimSafetyBanner()

        if (state.confirmationFlagNotice) {
            InfoCard {
                EvidenceStatusBadge(
                    label = "확인 코드 플래그 감지됨 (시스템 처리)",
                    tone = BadgeTone.WARNING,
                    liveRegion = true,
                )
                Text(
                    text = "통신사가 확인 코드를 요구하면 Android 시스템 확인 화면에서 직접 입력하게 됩니다. 이 앱은 확인 코드를 수집하거나 저장하지 않습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.isDecoding) {
            InfoCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                borderColor = MaterialTheme.colorScheme.primary,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            liveRegion = LiveRegionMode.Polite
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "오프라인으로 QR 코드를 확인하고 있습니다",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "최대 5초 동안 기다리며, 시간 초과 시 늦은 결과는 자동으로 무시됩니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (state.errorBanner != ImportErrorBanner.NONE) {
            val (title, message) = state.errorBanner.koreanText()
            InfoCard(
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                borderColor = MaterialTheme.colorScheme.error,
            ) {
                EvidenceStatusBadge(
                    label = title,
                    tone = BadgeTone.ERROR,
                    liveRegion = true,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (state.errorBanner == ImportErrorBanner.SUBMISSION_BUSY) {
                    AccessibleSecondaryButton(
                        text = "진행 중인 활성화 상태 보기",
                        onClick = onNavigateToActivation,
                    )
                } else {
                    AccessibleSecondaryButton(
                        text = "자세한 해결 안내 보기",
                        onClick = { onOpenRecoveryForBanner(state.errorBanner) },
                    )
                }
            }
        }

        // Primary path: QR image first
        if (state.selectedMode == ImportInputMode.QR_IMAGE) {
            InfoCard {
                Text(
                    text = "방법 1 (권장) · 저장된 QR 이미지 선택",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "문자·이메일로 저장한 QR 캡처본을 선택하면 저장소 권한 없이 오프라인으로 읽습니다. (최대 10 MiB, 4096px 이하)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            ManualActivationInput(
                isLinkMode = state.selectedMode == ImportInputMode.HTTPS_LINK,
                clearSignal = state.shouldClearManualInputToken,
                onSubmit = { raw ->
                    if (state.selectedMode == ImportInputMode.HTTPS_LINK) {
                        viewModel.onHttpsLinkSubmit(raw)
                    } else {
                        viewModel.onManualBodySubmit(raw)
                    }
                },
                onCancel = { viewModel.selectMode(ImportInputMode.QR_IMAGE) },
            )
        }

        // Secondary input switcher stacked vertically for narrow phones & large font scales
        InfoCard {
            Text(
                text = "다른 입력 방법",
                style = MaterialTheme.typography.titleSmall,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.selectedMode != ImportInputMode.QR_IMAGE) {
                    AccessibleSecondaryButton(
                        text = "QR 이미지 선택으로 돌아가기",
                        onClick = { viewModel.selectMode(ImportInputMode.QR_IMAGE) },
                        leadingIcon = Icons.Rounded.Add,
                    )
                }
                if (state.selectedMode != ImportInputMode.MANUAL_BODY) {
                    AccessibleSecondaryButton(
                        text = "활성화 코드 본문 직접 입력 (1\$...)",
                        onClick = { viewModel.selectMode(ImportInputMode.MANUAL_BODY) },
                        leadingIcon = Icons.Rounded.Edit,
                    )
                }
                if (state.selectedMode != ImportInputMode.HTTPS_LINK) {
                    AccessibleSecondaryButton(
                        text = "HTTPS 선물 링크 직접 입력",
                        onClick = { viewModel.selectMode(ImportInputMode.HTTPS_LINK) },
                        leadingIcon = Icons.Rounded.Edit,
                    )
                }
                AccessibleSecondaryButton(
                    text = "다른 기기 화면 QR 스캔 (선택)",
                    enabled = !state.isDecoding,
                    onClick = {
                        val token = viewModel.beginScannerSession()
                        if (token != null) {
                            codeScanner.scan { outcome -> viewModel.onScannerOutcome(token, outcome) }
                        }
                    },
                    leadingIcon = Icons.Rounded.Search,
                )
                Text(
                    text = "선택 스캐너는 Google Play 서비스 모듈을 사용하며 카메라 권한을 요청하지 않습니다. 미지원 기기에서는 위 이미지/직접 입력 방법을 그대로 쓸 수 있습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun ImportErrorBanner.koreanText(): Pair<String, String> = when (this) {
    ImportErrorBanner.NONE -> "" to ""
    ImportErrorBanner.PARSER_LOCAL_FORMAT ->
        "형식 확인 필요" to "지원하는 eSIM 활성화 코드 형식을 안전하게 읽지 못했습니다. 입력 원문은 표시되지 않습니다."
    ImportErrorBanner.PARSER_UNSUPPORTED_VERSION ->
        "버전 미지원" to "SGP.22 버전 1 형식만 지원합니다. 발송처에 코드를 확인해 주세요."
    ImportErrorBanner.PARSER_UNSUPPORTED_EXTENSION ->
        "확장 필드 미지원" to "현재 버전이 지원하는 확장 필드 범위를 벗어났습니다."
    ImportErrorBanner.PARSER_PAYLOAD_TOO_LARGE ->
        "코드 길이 초과" to "활성화 코드 본문은 최대 255 ASCII 문자까지만 처리할 수 있습니다."
    ImportErrorBanner.PARSER_ENVELOPE_NOT_ALLOWED ->
        "LPA: 접두사 제외 필요" to "직접 입력이나 링크 매개변수에는 LPA: 접두사 없이 1\$로 시작하는 본문만 넣어 주세요."
    ImportErrorBanner.PARSER_INVALID_HTTPS_LINK ->
        "링크 형식 확인 필요" to "activationCode 또는 lpa 매개변수 1개만 포함한 https:// 링크여야 합니다."
    ImportErrorBanner.DECODE_NO_QR ->
        "QR 없음" to "선택한 이미지에서 QR 코드를 찾지 못했습니다. 선명한 이미지로 다시 시도해 주세요."
    ImportErrorBanner.DECODE_IMAGE_TOO_LARGE ->
        "이미지 크기 초과" to "10 MiB 이하, 가로·세로 4096px 이하의 이미지를 선택해 주세요."
    ImportErrorBanner.DECODE_INVALID_IMAGE ->
        "이미지 열기 실패" to "선택한 이미지를 읽을 수 없습니다. 다른 이미지를 선택하거나 직접 입력을 사용해 주세요."
    ImportErrorBanner.DECODE_TIMED_OUT ->
        "처리 시간 초과 (5초)" to "응답이 지연되어 현재 가져오기를 중단했습니다. 이전 작업의 늦은 결과는 무시됩니다."
    ImportErrorBanner.DECODE_BUSY ->
        "이전 읽기 마무리 중" to "직전 이미지 처리가 끝날 때까지 잠시 기다린 뒤 다시 시도해 주세요."
    ImportErrorBanner.DECODE_ERROR ->
        "QR 해석 오류" to "QR 코드를 읽는 중 오류가 발생했습니다. 직접 입력 방식을 사용할 수 있습니다."
    ImportErrorBanner.SCANNER_CANCELED ->
        "스캔 취소됨" to "QR 스캔이 완료되지 않았습니다. 이미지 선택이나 직접 입력을 계속 사용할 수 있습니다."
    ImportErrorBanner.SCANNER_UNAVAILABLE ->
        "스캐너 미지원" to "이 기기에서 선택 스캐너를 사용할 수 없습니다. 갤러리 QR 이미지 선택이나 직접 입력을 이용해 주세요."
    ImportErrorBanner.SUBMISSION_BUSY ->
        "이미 시스템 요청 대기 중" to "진행 중인 활성화 요청의 응답을 먼저 확인해 주세요."
}
