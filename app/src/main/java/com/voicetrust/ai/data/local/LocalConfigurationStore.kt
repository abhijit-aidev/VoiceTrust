package com.voicetrust.ai.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voicetrust.ai.theme.ThemeMode
import com.voicetrust.ai.utils.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.voiceTrustDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voicetrust_preferences"
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val notificationPermissionAsked: Boolean = false,
    val callStateDetectionEnabled: Boolean = false,
    val phoneStatePermissionAsked: Boolean = false,
    val quickTileAdded: Boolean = false,
    val lastMaintenanceEpochMs: Long? = null
)

/**
 * Local preference persistence contract backed by AndroidX DataStore Preferences.
 */
interface LocalConfigurationStore {
    val userPreferences: Flow<UserPreferences>
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setNotificationPermissionAsked(asked: Boolean)
    suspend fun setCallStateDetectionEnabled(enabled: Boolean)
    suspend fun setPhoneStatePermissionAsked(asked: Boolean)
    suspend fun setQuickTileAdded(added: Boolean)
    suspend fun setLastMaintenanceEpochMs(epochMs: Long)
    suspend fun clearAllPreferences(): AppResult<Unit>
}

class DataStoreConfigurationStore(
    private val context: Context
) : LocalConfigurationStore {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATION_PERMISSION_ASKED = booleanPreferencesKey("notification_permission_asked")
        val CALL_STATE_DETECTION_ENABLED = booleanPreferencesKey("call_state_detection_enabled")
        val PHONE_STATE_PERMISSION_ASKED = booleanPreferencesKey("phone_state_permission_asked")
        val QUICK_TILE_ADDED = booleanPreferencesKey("quick_tile_added")
        val LAST_MAINTENANCE_EPOCH_MS = longPreferencesKey("last_maintenance_epoch_ms")
    }

    override val userPreferences: Flow<UserPreferences> = context.voiceTrustDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val storedMode = prefs[Keys.THEME_MODE]
            val parsedMode = ThemeMode.entries.firstOrNull { it.name == storedMode } ?: ThemeMode.DARK
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                themeMode = parsedMode,
                notificationPermissionAsked = prefs[Keys.NOTIFICATION_PERMISSION_ASKED] ?: false,
                callStateDetectionEnabled = prefs[Keys.CALL_STATE_DETECTION_ENABLED] ?: false,
                phoneStatePermissionAsked = prefs[Keys.PHONE_STATE_PERMISSION_ASKED] ?: false,
                quickTileAdded = prefs[Keys.QUICK_TILE_ADDED] ?: false,
                lastMaintenanceEpochMs = prefs[Keys.LAST_MAINTENANCE_EPOCH_MS]
            )
        }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.voiceTrustDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.voiceTrustDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setNotificationPermissionAsked(asked: Boolean) {
        context.voiceTrustDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PERMISSION_ASKED] = asked
        }
    }

    override suspend fun setCallStateDetectionEnabled(enabled: Boolean) {
        context.voiceTrustDataStore.edit { prefs ->
            prefs[Keys.CALL_STATE_DETECTION_ENABLED] = enabled
        }
    }

    override suspend fun setPhoneStatePermissionAsked(asked: Boolean) {
        context.voiceTrustDataStore.edit { prefs ->
            prefs[Keys.PHONE_STATE_PERMISSION_ASKED] = asked
        }
    }

    override suspend fun setQuickTileAdded(added: Boolean) {
        context.voiceTrustDataStore.edit { prefs ->
            prefs[Keys.QUICK_TILE_ADDED] = added
        }
    }

    override suspend fun setLastMaintenanceEpochMs(epochMs: Long) {
        context.voiceTrustDataStore.edit { prefs ->
            prefs[Keys.LAST_MAINTENANCE_EPOCH_MS] = epochMs
        }
    }

    override suspend fun clearAllPreferences(): AppResult<Unit> {
        return try {
            context.voiceTrustDataStore.edit { prefs ->
                // Preserve onboardingCompleted & themeMode so the user stays in Privacy Center smoothly
                val onboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: true
                val theme = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
                prefs.clear()
                prefs[Keys.ONBOARDING_COMPLETED] = onboarding
                prefs[Keys.THEME_MODE] = theme
            }
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Error("Unable to reset local preferences cleanly.", error)
        }
    }
}
