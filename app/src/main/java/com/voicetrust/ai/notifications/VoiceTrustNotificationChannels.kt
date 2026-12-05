package com.voicetrust.ai.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Registers dedicated Android notification channels so users can control security alerts,
 * routine completed checks, and background upkeep independently in Android Settings.
 */
object VoiceTrustNotificationChannels {

    const val CHANNEL_SECURITY_ALERTS = "voicetrust_security_alerts"
    const val CHANNEL_ANALYSIS_UPDATES = "voicetrust_analysis_updates"
    const val CHANNEL_PROTECTION_STATUS = "voicetrust_protection_status"

    fun registerAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val securityAlerts = NotificationChannel(
            CHANNEL_SECURITY_ALERTS,
            "Suspicious & High-Risk Results",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when an on-device voice analysis detects suspicious or high-risk synthetic speech indicators."
            setShowBadge(true)
        }

        val analysisUpdates = NotificationChannel(
            CHANNEL_ANALYSIS_UPDATES,
            "Completed Voice Checks",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Updates when a requested voice analysis finishes with a Low Risk or Inconclusive result."
            setShowBadge(false)
        }

        val protectionStatus = NotificationChannel(
            CHANNEL_PROTECTION_STATUS,
            "Protection & Background Upkeep",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet updates when a supported protection setting changes or scheduled maintenance finishes."
            setShowBadge(false)
        }

        manager.createNotificationChannels(
            listOf(securityAlerts, analysisUpdates, protectionStatus)
        )
    }
}
