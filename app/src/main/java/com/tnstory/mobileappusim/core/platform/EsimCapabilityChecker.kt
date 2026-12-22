package com.tnstory.mobileappusim.core.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.euicc.EuiccManager
import com.tnstory.mobileappusim.core.model.EvidenceLevel

/** Non-secret snapshot of platform eSIM hardware and eUICC enablement facts. */
data class EsimCapabilitySnapshot(
    val hasEsimHardwareFeature: Boolean,
    val isEuiccEnabled: Boolean,
    val androidApiLevel: Int,
    val featureEvidence: EvidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM,
    val enabledEvidence: EvidenceLevel = EvidenceLevel.CONFIRMED_PLATFORM,
    val disabledCauseEvidence: EvidenceLevel = EvidenceLevel.UNVERIFIED,
) {
    val canAttemptPublicDownload: Boolean
        get() = hasEsimHardwareFeature && isEuiccEnabled
}

interface EsimCapabilityChecker {
    fun check(): EsimCapabilitySnapshot
}

class AndroidEsimCapabilityChecker(
    private val context: Context,
) : EsimCapabilityChecker {
    override fun check(): EsimCapabilitySnapshot {
        val hasHardwareFeature = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_TELEPHONY_EUICC,
        )
        val manager = context.getSystemService(EuiccManager::class.java)
        val isEnabled = hasHardwareFeature && manager?.isEnabled == true
        return EsimCapabilitySnapshot(
            hasEsimHardwareFeature = hasHardwareFeature,
            isEuiccEnabled = isEnabled,
            androidApiLevel = Build.VERSION.SDK_INT,
        )
    }
}
