package com.voicetrust.ai.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.voicetrust.ai.MainActivity
import com.voicetrust.ai.R

interface VoiceTrustNotificationManager {
    fun notifyEvent(event: VoiceTrustNotificationEvent): NotificationDispatchResult
    fun areNotificationsPermitted(): Boolean
}

/**
 * Production Android notification dispatcher backed by NotificationCompat + NotificationDeliveryPolicy.
 * - Uses VISIBILITY_PRIVATE so lock screens never leak sensitive content.
 * - Opens the exact result/settings/home destination when tapped.
 * - Gracefully suppresses notifications when Android 13+ permission or OS toggle is disabled.
 */
class AndroidVoiceTrustNotificationManager(
    context: Context,
    private val policy: NotificationDeliveryPolicy = NotificationDeliveryPolicy()
) : VoiceTrustNotificationManager {

    private val appContext = context.applicationContext

    override fun areNotificationsPermitted(): Boolean {
        val osEnabled = NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        if (!osEnabled) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    @SuppressLint("MissingPermission")
    override fun notifyEvent(event: VoiceTrustNotificationEvent): NotificationDispatchResult {
        val permitted = areNotificationsPermitted()
        val result = policy.evaluate(event = event, notificationsPermitted = permitted)
        val payload = result.payload ?: return result
        if (result.status != NotificationDispatchStatus.POSTED) {
            return result
        }

        VoiceTrustNotificationChannels.registerAll(appContext)

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_TARGET_ROUTE, payload.targetRoute)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            payload.notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, payload.channelId)
            .setSmallIcon(R.drawable.ic_qs_voicetrust_tile)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(
                if (payload.isHighPriority) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setContentIntent(pendingIntent)
            .addAction(
                0,
                if (payload.targetRoute.startsWith("analysis_result/")) "Open Result" else "Open App",
                pendingIntent
            )
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(payload.notificationId, notification)
        }
        return result
    }
}
