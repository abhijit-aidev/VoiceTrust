package com.voicetrust.ai.services

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.voicetrust.ai.R

/**
 * Availability state of Android Quick Settings Tile support on the current device.
 */
enum class QuickTileAvailability {
    /** Device form factor (e.g., Android TV, Wear, Automotive) does not support standard QS tiles. */
    UNAVAILABLE_DEVICE,
    /** Supported Android phone/tablet; user has not added the tile yet. */
    AVAILABLE_NOT_ADDED,
    /** User has added the VoiceTrust AI tile to Quick Settings. */
    ADDED
}

/**
 * Result of requesting the supported Android 13+ user-confirmed Add Tile prompt.
 */
enum class QuickTileAddRequestOutcome {
    ADDED,
    ALREADY_ADDED,
    DENIED,
    MANUAL_REQUIRED,
    UNAVAILABLE
}

/**
 * Platform helper for supported Quick Settings Tile availability, refresh, and user-confirmed
 * placement prompt (API 33+ StatusBarManager.requestAddTileService). Never silently adds tiles
 * or modifies system settings without explicit user confirmation.
 */
object QuickTileHelper {

    fun isQuickSettingsSupported(context: Context): Boolean {
        val pm = context.packageManager ?: return false
        val isTv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val isWatch = pm.hasSystemFeature(PackageManager.FEATURE_WATCH)
        val isAuto = pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
        return !isTv && !isWatch && !isAuto
    }

    fun getTileAvailability(context: Context, isTileAdded: Boolean): QuickTileAvailability {
        if (!isQuickSettingsSupported(context)) {
            return QuickTileAvailability.UNAVAILABLE_DEVICE
        }
        return if (isTileAdded) {
            QuickTileAvailability.ADDED
        } else {
            QuickTileAvailability.AVAILABLE_NOT_ADDED
        }
    }

    fun supportsSystemAddTilePrompt(context: Context): Boolean {
        if (!isQuickSettingsSupported(context)) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return context.getSystemService(StatusBarManager::class.java) != null
    }

    fun requestTileRefresh(context: Context) {
        if (!isQuickSettingsSupported(context)) return
        runCatching {
            val component = ComponentName(context.applicationContext, VoiceTrustQuickTileService::class.java)
            TileService.requestListeningState(context.applicationContext, component)
        }
    }

    /**
     * Opens Android's supported user-confirmed Quick Settings add-tile dialog on Android 13+.
     * On Android 8–12 (API 26–32), returns MANUAL_REQUIRED so the UI displays manual Edit steps.
     */
    fun requestAddTileWithUserConfirmation(
        context: Context,
        onOutcome: (QuickTileAddRequestOutcome) -> Unit
    ) {
        if (!isQuickSettingsSupported(context)) {
            onOutcome(QuickTileAddRequestOutcome.UNAVAILABLE)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onOutcome(QuickTileAddRequestOutcome.MANUAL_REQUIRED)
            return
        }
        requestAddTileApi33(context, onOutcome)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun requestAddTileApi33(
        context: Context,
        onOutcome: (QuickTileAddRequestOutcome) -> Unit
    ) {
        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
        if (statusBarManager == null) {
            onOutcome(QuickTileAddRequestOutcome.UNAVAILABLE)
            return
        }

        runCatching {
            val component = ComponentName(context.applicationContext, VoiceTrustQuickTileService::class.java)
            val label = context.getString(R.string.qs_tile_label)
            val icon = Icon.createWithResource(context, R.drawable.ic_qs_voicetrust_tile)

            statusBarManager.requestAddTileService(
                component,
                label,
                icon,
                context.mainExecutor
            ) { resultCode ->
                val outcome = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        QuickTileAddRequestOutcome.ADDED
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        QuickTileAddRequestOutcome.ALREADY_ADDED
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED ->
                        QuickTileAddRequestOutcome.DENIED
                    else -> QuickTileAddRequestOutcome.MANUAL_REQUIRED
                }
                onOutcome(outcome)
            }
        }.onFailure {
            onOutcome(QuickTileAddRequestOutcome.UNAVAILABLE)
        }
    }
}
