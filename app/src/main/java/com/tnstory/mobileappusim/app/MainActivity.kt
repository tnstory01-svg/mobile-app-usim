package com.tnstory.mobileappusim.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.tnstory.mobileappusim.core.designsystem.UsimTheme
import com.tnstory.mobileappusim.core.platform.EuiccActivationTransport
import com.tnstory.mobileappusim.core.platform.EuiccCallbackReceiver
import com.tnstory.mobileappusim.core.security.SensitiveScreenPolicy

class MainActivity : ComponentActivity() {
    private var openActivationSignal by mutableIntStateOf(0)
    private var launchedManagementGuide = false

    private val compositionRoot: AppCompositionRoot
        get() = (application as MobileAppUsimApplication).compositionRoot

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.decorView.filterTouchesWhenObscured = true

        handleExternalIntent(intent)

        setContent {
            UsimTheme {
                AppNavHost(
                    compositionRoot = compositionRoot,
                    openActivationSignal = openActivationSignal,
                    onSensitiveScreenChanged = { isSensitive ->
                        SensitiveScreenPolicy.applyToWindow(window, isSensitive)
                    },
                    onLaunchResolution = {
                        compositionRoot.euiccActivationTransport.launchResolution(this)
                    },
                    onOpenSimSettingsGuide = {
                        val opened = compositionRoot.managementUiGuide.openSimSettings(this)
                        if (opened) {
                            launchedManagementGuide = true
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExternalIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        compositionRoot.euiccActivationTransport.checkTimeout()
        if (launchedManagementGuide) {
            launchedManagementGuide = false
            compositionRoot.euiccActivationTransport.recordManagementUiReturn()
        }
    }

    @Deprecated("Required for EuiccManager.startResolutionActivity callback contract.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == EuiccActivationTransport.RESOLUTION_REQUEST_CODE) {
            compositionRoot.euiccActivationTransport.onResolutionActivityResult(resultCode)
        }
    }

    /** Only accepts the internal non-secret resolution alert action; strips all other extras silently. */
    private fun handleExternalIntent(incoming: Intent?) {
        if (incoming?.action == EuiccCallbackReceiver.ACTION_OPEN_ACTIVATION_FROM_NOTIFICATION) {
            openActivationSignal += 1
        } else {
            incoming?.replaceExtras(Bundle())
        }
    }
}
