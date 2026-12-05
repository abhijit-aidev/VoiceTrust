package com.voicetrust.ai.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Runtime permission state for features that require Android OS access.
 */
enum class NotificationPermissionStatus {
    /** Android 12 and below do not require runtime POST_NOTIFICATIONS permission. */
    NOT_REQUIRED_BY_OS,
    /** User has not yet been prompted; safe to show rationale and request once. */
    NOT_REQUESTED,
    /** Permission granted by user. */
    GRANTED,
    /** Denied previously; do not re-prompt automatically—offer route to Android settings. */
    DENIED
}

enum class PhoneStatePermissionStatus {
    NOT_REQUESTED,
    GRANTED,
    DENIED
}

object PermissionHelper {

    fun requiresNotificationRuntimePermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }

    fun hasTelephonyHardware(context: Context): Boolean {
        return context.packageManager?.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) == true
    }

    fun hasPhoneStatePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun checkPhoneStatePermissionStatus(
        context: Context,
        hasAskedBefore: Boolean
    ): PhoneStatePermissionStatus {
        return when {
            hasPhoneStatePermission(context) -> PhoneStatePermissionStatus.GRANTED
            hasAskedBefore -> PhoneStatePermissionStatus.DENIED
            else -> PhoneStatePermissionStatus.NOT_REQUESTED
        }
    }

    fun checkNotificationPermissionStatus(
        context: Context,
        hasAskedBefore: Boolean
    ): NotificationPermissionStatus {
        if (!requiresNotificationRuntimePermission()) {
            return NotificationPermissionStatus.NOT_REQUIRED_BY_OS
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        return when {
            granted -> NotificationPermissionStatus.GRANTED
            hasAskedBefore -> NotificationPermissionStatus.DENIED
            else -> NotificationPermissionStatus.NOT_REQUESTED
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            buildAppDetailsIntent(context)
        }
        runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        runCatching {
            context.startActivity(buildAppDetailsIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun buildAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
    }
}
