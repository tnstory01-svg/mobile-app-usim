package com.tnstory.mobileappusim.feature.importgift

import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tnstory.mobileappusim.core.designsystem.AccessiblePrimaryButton
import com.tnstory.mobileappusim.core.designsystem.AccessibleSecondaryButton
import com.tnstory.mobileappusim.core.designsystem.InfoCard
import com.tnstory.mobileappusim.core.security.SensitiveEditText
import com.tnstory.mobileappusim.core.security.SensitiveEditTextPolicy

/**
 * Ephemeral manual input card for encoded SGP.22 body (`1$...`) or HTTPS gift link.
 *
 * Uses [SensitiveEditText] configured via [SensitiveEditTextPolicy] (no saved state, autofill,
 * personalized learning, copy/cut/share, or third-party PROCESS_TEXT actions) and clears text
 * synchronously on ON_PAUSE/ON_STOP, submit, cancel, and disposal.
 * Never reads or writes the system clipboard.
 */
@Composable
fun ManualActivationInput(
    isLinkMode: Boolean,
    clearSignal: Int,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Plain remember (NOT rememberSaveable) so raw codes never enter SavedState bundles.
    var inputText by remember(isLinkMode) { mutableStateOf("") }
    var editTextRef by remember { mutableStateOf<EditText?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Synchronously clear plaintext on ON_PAUSE / ON_STOP without waiting for Recomposer resume.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                inputText = ""
                editTextRef?.text?.clear()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            inputText = ""
            editTextRef?.text?.clear()
        }
    }

    LaunchedEffect(clearSignal) {
        inputText = ""
        editTextRef?.text?.clear()
    }

    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    InfoCard(modifier = modifier) {
        Text(
            text = if (isLinkMode) "HTTPS 선물 링크 입력" else "활성화 코드 본문 직접 입력",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = if (isLinkMode) {
                "activationCode 또는 lpa 매개변수 1개만 포함한 https:// 링크를 입력해 주세요. 앱이 링크를 열거나 접속하지 않습니다."
            } else {
                "LPA: 접두사를 뺀 1\$로 시작하는 본문만 입력해 주세요. 입력값은 화면 이탈·제출 시 즉시 지워집니다."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = true,
        )

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            factory = { context ->
                SensitiveEditText(context).apply {
                    SensitiveEditTextPolicy.configure(this)
                    minLines = 2
                    maxLines = 4
                    hint = if (isLinkMode) {
                        "https://example.com/esim?activationCode=1%24..."
                    } else {
                        "1\$SMDP주소\$매칭ID"
                    }
                    contentDescription = if (isLinkMode) {
                        "HTTPS eSIM 선물 링크 입력란"
                    } else {
                        "eSIM 활성화 코드 본문 입력란"
                    }
                    setTextColor(textColor)
                    setHintTextColor(hintColor)
                    setBackgroundResource(android.R.drawable.edit_text)
                    val padPx = (12 * resources.displayMetrics.density).toInt()
                    setPadding(padPx, padPx, padPx, padPx)
                    doAfterTextChanged { editable ->
                        inputText = editable?.toString().orEmpty()
                    }
                    setOnEditorActionListener { _, actionId, _ ->
                        if (actionId == EditorInfo.IME_ACTION_DONE && inputText.isNotBlank()) {
                            val value = inputText
                            inputText = ""
                            text?.clear()
                            onSubmit(value)
                            true
                        } else {
                            false
                        }
                    }
                    editTextRef = this
                }
            },
            update = { view ->
                view.setTextColor(textColor)
                view.setHintTextColor(hintColor)
                view.hint = if (isLinkMode) {
                    "https://example.com/esim?activationCode=1%24..."
                } else {
                    "1\$SMDP주소\$매칭ID"
                }
                view.contentDescription = if (isLinkMode) {
                    "HTTPS eSIM 선물 링크 입력란"
                } else {
                    "eSIM 활성화 코드 본문 입력란"
                }
                editTextRef = view
            },
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccessiblePrimaryButton(
                text = "검증 후 시스템으로 전달",
                enabled = inputText.isNotBlank(),
                onClick = {
                    val value = inputText
                    inputText = ""
                    editTextRef?.text?.clear()
                    onSubmit(value)
                },
            )
            AccessibleSecondaryButton(
                text = "지우고 취소",
                onClick = {
                    inputText = ""
                    editTextRef?.text?.clear()
                    onCancel()
                },
            )
        }
    }
}
