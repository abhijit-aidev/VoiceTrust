package com.voicetrust.ai.services

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.voicetrust.ai.MainActivity
import com.voicetrust.ai.R
import com.voicetrust.ai.VoiceTrustApplication
import com.voicetrust.ai.data.local.UserPreferences
import com.voicetrust.ai.navigation.VoiceTrustDestination
import com.voicetrust.ai.utils.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Battery-conscious Android Quick Settings TileService for VoiceTrust AI.
 *
 * - Reflects actual app state (Call-State detection opt-in + permission + onboarding).
 * - Never claims continuous cellular audio monitoring or runs persistent background services.
 * - Opens Voice Lab (or Onboarding/Home if setup is incomplete) using Android 14+ PendingIntent
 *   API or legacy collapse API on API 26–33.
 */
class VoiceTrustQuickTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    override fun onTileAdded() {
        super.onTileAdded()
        launchBounded {
            getConfigStore()?.setQuickTileAdded(true)
            refreshTileState()
        }
    }

    override fun onTileRemoved() {
        super.onTileRemoved()
        launchBounded {
            getConfigStore()?.setQuickTileAdded(false)
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        tileScope?.cancel()
        tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        tileScope?.launch {
            refreshTileState()
        }
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onDestroy() {
        tileScope?.cancel()
        tileScope = null
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        val launchAction = {
            launchBounded {
                val prefs = runCatching { getConfigStore()?.userPreferences?.first() }.getOrNull()
                val targetRoute = if (prefs?.onboardingCompleted == true) {
                    VoiceTrustDestination.VOICE_LAB.route
                } else {
                    VoiceTrustDestination.HOME.route
                }
                openVoiceTrustTarget(targetRoute)
            }
        }

        if (isLocked) {
            unlockAndRun { launchAction() }
        } else {
            launchAction()
        }
    }

    private suspend fun refreshTileState() {
        val tile = qsTile ?: return
        val prefs = runCatching { getConfigStore()?.userPreferences?.first() }
            .getOrNull() ?: UserPreferences()

        val hasTelephony = PermissionHelper.hasTelephonyHardware(this)
        val hasPhonePerm = PermissionHelper.hasPhoneStatePermission(this)

        val tilePresentation = resolvePresentation(
            onboardingCompleted = prefs.onboardingCompleted,
            callStateDetectionEnabled = prefs.callStateDetectionEnabled,
            hasTelephonyHardware = hasTelephony,
            hasPhoneStatePermission = hasPhonePerm
        )

        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_voicetrust_tile)
        tile.label = getString(R.string.qs_tile_label)
        tile.state = tilePresentation.tileState

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(tilePresentation.subtitleResId)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = getString(tilePresentation.subtitleResId)
        }

        tile.updateTile()
    }

    private fun openVoiceTrustTarget(targetRoute: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TARGET_ROUTE, targetRoute)
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    REQUEST_CODE_OPEN_VOICE_LAB,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun launchBounded(block: suspend () -> Unit) {
        val scope = tileScope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also {
            tileScope = it
        }
        scope.launch { block() }
    }

    private fun getConfigStore() =
        (application as? VoiceTrustApplication)?.container?.configurationStore

    private data class TilePresentation(
        val tileState: Int,
        val subtitleResId: Int
    )

    companion object {
        private const val REQUEST_CODE_OPEN_VOICE_LAB = 6001

        private fun resolvePresentation(
            onboardingCompleted: Boolean,
            callStateDetectionEnabled: Boolean,
            hasTelephonyHardware: Boolean,
            hasPhoneStatePermission: Boolean
        ): TilePresentation {
            return when {
                !onboardingCompleted -> TilePresentation(
                    tileState = Tile.STATE_INACTIVE,
                    subtitleResId = R.string.qs_tile_subtitle_setup
                )
                callStateDetectionEnabled && hasTelephonyHardware && hasPhoneStatePermission ->
                    TilePresentation(
                        tileState = Tile.STATE_ACTIVE,
                        subtitleResId = R.string.qs_tile_subtitle_call_state
                    )
                callStateDetectionEnabled && !hasPhoneStatePermission -> TilePresentation(
                    tileState = Tile.STATE_INACTIVE,
                    subtitleResId = R.string.qs_tile_subtitle_perm_off
                )
                else -> TilePresentation(
                    tileState = Tile.STATE_INACTIVE,
                    subtitleResId = R.string.qs_tile_subtitle_voice_lab
                )
            }
        }
    }
}
