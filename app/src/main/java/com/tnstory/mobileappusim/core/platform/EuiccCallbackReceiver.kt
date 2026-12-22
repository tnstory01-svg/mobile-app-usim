package com.tnstory.mobileappusim.core.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.tnstory.mobileappusim.R
import com.tnstory.mobileappusim.app.MainActivity
import com.tnstory.mobileappusim.app.MobileAppUsimApplication

/** Non-exported receiver for explicit Android eUICC download callbacks. */
class EuiccCallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DOWNLOAD_CALLBACK) return
        val operationId = intent.getStringExtra(EXTRA_OPERATION_ID) ?: return
        val app = context.applicationContext as? MobileAppUsimApplication ?: return
        val needsResolution = app.compositionRoot.euiccActivationTransport.onSystemCallback(
            operationId = operationId,
            resultCode = resultCode,
            callbackIntent = intent,
        )
        if (needsResolution) {
            postResolutionNotificationIfPermitted(context, operationId)
        }
    }

    private fun postResolutionNotificationIfPermitted(context: Context, operationId: String) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.resolution_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.resolution_notification_channel_description)
        }
        notificationManager.createNotificationChannel(channel)
        if (notificationManager.getNotificationChannel(CHANNEL_ID)?.importance ==
            NotificationManager.IMPORTANCE_NONE
        ) {
            return
        }

        // Only carry non-secret navigation flag; the framework callback Intent stays in memory.
        val openIntent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_ACTIVATION_FROM_NOTIFICATION)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            context,
            operationId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        try {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setContentTitle(context.getString(R.string.resolution_notification_title))
                    .setContentText(context.getString(R.string.resolution_notification_body))
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build(),
            )
        } catch (_: SecurityException) {
            // Notifications denied on Android 13+; user can still continue directly in-app.
        }
    }

    companion object {
        const val ACTION_DOWNLOAD_CALLBACK = "com.tnstory.mobileappusim.action.EUICC_DOWNLOAD_CALLBACK"
        const val ACTION_OPEN_ACTIVATION_FROM_NOTIFICATION = "com.tnstory.mobileappusim.action.OPEN_ACTIVATION"
        const val EXTRA_OPERATION_ID = "operation_id"
        private const val CHANNEL_ID = "esim_resolution_alerts"
        private const val NOTIFICATION_ID = 4101
    }
}
