package com.tnstory.mobileappusim

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.tnstory.mobileappusim.app.MainActivity
import com.tnstory.mobileappusim.core.platform.EuiccCallbackReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManifestAndMobileContractTest {

    @Test
    fun mergedManifestHasNoProhibitedPermissionsAndProtectsBackupAndOrientation() {
        val context = RuntimeEnvironment.getApplication()
        val pm = context.packageManager
        val packageInfo = pm.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requested = packageInfo.requestedPermissions?.toSet().orEmpty()
        val prohibited = setOf(
            "android.permission.CAMERA",
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_PHONE_STATE",
            "android.permission.INTERNET",
        )
        val violations = requested.intersect(prohibited)
        assertEquals("Prohibited permissions found: $violations", emptySet<String>(), violations)

        val appInfo = pm.getApplicationInfo(context.packageName, 0)
        assertEquals(0, appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)

        val receiverInfo = pm.getReceiverInfo(
            ComponentName(context, EuiccCallbackReceiver::class.java),
            0,
        )
        assertFalse("Callback receiver must not be exported", receiverInfo.exported)

        val activityInfo = pm.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            0,
        )
        assertEquals(
            "Orientation must remain unlocked for mobile/landscape/foldable support",
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            activityInfo.screenOrientation,
        )
    }

    @Test
    fun mainActivityLaunchesCleanly() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.pause().stop().destroy()
    }
}
