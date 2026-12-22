package com.tnstory.mobileappusim.core.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.telephony.euicc.EuiccManager

/**
 * Guide/recovery-only launcher for Android SIM management Settings screens.
 * Never transports activation payloads or proves activation.
 */
interface ManagementUiGuide {
    fun openSimSettings(activity: Activity): Boolean
}

class AndroidManagementUiGuide : ManagementUiGuide {
    override fun openSimSettings(activity: Activity): Boolean {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Intent(Settings.ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS))
            }
            add(Intent(EuiccManager.ACTION_MANAGE_EMBEDDED_SUBSCRIPTIONS))
            add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            try {
                if (intent.resolveActivity(activity.packageManager) != null) {
                    activity.startActivity(intent)
                    return true
                }
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }
        return false
    }
}
