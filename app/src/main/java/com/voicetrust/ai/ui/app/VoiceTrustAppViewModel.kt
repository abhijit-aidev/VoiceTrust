package com.voicetrust.ai.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicetrust.ai.ai.ModelReadinessState
import com.voicetrust.ai.data.local.FamilySafeWordMetadata
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.navigation.VoiceTrustDestination
import com.voicetrust.ai.repository.VoiceTrustRepository
import com.voicetrust.ai.services.CallMonitoringStatus
import com.voicetrust.ai.services.MonitoringServiceState
import com.voicetrust.ai.theme.ThemeMode
import com.voicetrust.ai.utils.AppResult
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Ephemeral UI feedback for Family Safe Word and Privacy Center data deletion actions.
 * Plaintext safe word is NEVER cached in persistent storage or logs and is cleared on hide/leave.
 */
data class SafetyAndPrivacySessionState(
    val revealedSafeWord: String? = null,
    val safeWordFeedback: String? = null,
    val safeWordError: String? = null,
    val dataActionFeedback: String? = null,
    val dataActionError: String? = null
)

/**
 * Immutable app-level UI state exposed via unidirectional data flow (UDF).
 */
data class VoiceTrustAppUiState(
    val isPreferencesLoaded: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val notificationPermissionAsked: Boolean = false,
    val callStateDetectionEnabled: Boolean = false,
    val phoneStatePermissionAsked: Boolean = false,
    val quickTileAdded: Boolean = false,
    val lastMaintenanceEpochMs: Long? = null,
    val pendingExternalRoute: String? = null,
    val currentRoute: String = VoiceTrustDestination.startDestination.route,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val isAppInitialized: Boolean = true,
    val inferenceReadiness: ModelReadinessState = ModelReadinessState.NOT_LOADED,
    val monitoringServiceState: MonitoringServiceState = MonitoringServiceState.STOPPED,
    val callMonitoringStatus: CallMonitoringStatus = CallMonitoringStatus.NOT_ENABLED,
    val analysisHistory: AppResult<List<VoiceAnalysisRecord>> = AppResult.Loading,
    val familySafeWordMetadata: FamilySafeWordMetadata = FamilySafeWordMetadata(),
    val safetyPrivacySession: SafetyAndPrivacySessionState = SafetyAndPrivacySessionState()
) {
    val savedHistoryCount: Int
        get() = (analysisHistory as? AppResult.Success)?.data?.size ?: 0

    /**
     * Truthful top-bar protection status shown on the Home screen.
     * Never reports "Protected" unless active authorized audio analysis is genuinely running.
     */
    val topBarProtectionStatus: String
        get() = when {
            callMonitoringStatus == CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE ->
                "Call detected — live audio unavailable"
            callMonitoringStatus == CallMonitoringStatus.CALL_DETECTED_RINGING ->
                "Call detected · Live audio unavailable"
            monitoringServiceState == MonitoringServiceState.ACTIVE &&
                callMonitoringStatus == CallMonitoringStatus.AUTHORIZED_AUDIO_AVAILABLE &&
                inferenceReadiness == ModelReadinessState.READY ->
                "Shield Active · Authorized Audio"
            callMonitoringStatus == CallMonitoringStatus.NO_CALL_DETECTED ->
                "Call-State Active · No Call Detected"
            callMonitoringStatus == CallMonitoringStatus.PERMISSION_DENIED ->
                "Phone Permission Off · Manual Check"
            callMonitoringStatus == CallMonitoringStatus.UNSUPPORTED_DEVICE ->
                "No Telephony · Manual Check"
            callMonitoringStatus == CallMonitoringStatus.INTERRUPTED ->
                "Call Listener Interrupted · Manual"
            else ->
                "Auto-Shield Off · Manual Check"
        }
}

class VoiceTrustAppViewModel(
    private val repository: VoiceTrustRepository,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val currentRoute = MutableStateFlow(VoiceTrustDestination.startDestination.route)
    private val pendingExternalRoute = MutableStateFlow<String?>(null)
    private val safetyPrivacySession = MutableStateFlow(SafetyAndPrivacySessionState())

    private val coreAppFlow = combine(
        currentRoute,
        pendingExternalRoute,
        repository.userPreferences,
        repository.runtimeState,
        repository.analysisHistory
    ) { route, externalRoute, prefs, runtime, history ->
        VoiceTrustAppUiState(
            isPreferencesLoaded = true,
            onboardingCompleted = prefs.onboardingCompleted,
            notificationPermissionAsked = prefs.notificationPermissionAsked,
            callStateDetectionEnabled = prefs.callStateDetectionEnabled,
            phoneStatePermissionAsked = prefs.phoneStatePermissionAsked,
            quickTileAdded = prefs.quickTileAdded,
            lastMaintenanceEpochMs = prefs.lastMaintenanceEpochMs,
            pendingExternalRoute = externalRoute,
            currentRoute = route,
            themeMode = prefs.themeMode,
            isAppInitialized = runtime.isAppInitialized,
            inferenceReadiness = runtime.inferenceReadiness,
            monitoringServiceState = runtime.monitoringServiceState,
            callMonitoringStatus = runtime.callMonitoringStatus,
            analysisHistory = history
        )
    }

    val uiState: StateFlow<VoiceTrustAppUiState> = combine(
        coreAppFlow,
        repository.familySafeWordMetadata,
        safetyPrivacySession
    ) { baseState, safeWordMeta, session ->
        baseState.copy(
            familySafeWordMetadata = safeWordMeta,
            safetyPrivacySession = session
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = VoiceTrustAppUiState()
    )

    fun onRouteChanged(route: String) {
        currentRoute.update { route }
        // Never keep a revealed safe word in memory after navigating away from Safety
        if (route != VoiceTrustDestination.SAFETY.route) {
            hideFamilySafeWord()
        }
    }

    fun onExternalRouteRequested(route: String) {
        pendingExternalRoute.update { route }
    }

    fun onExternalRouteConsumed() {
        pendingExternalRoute.update { null }
    }

    fun onThemeModeSelected(mode: ThemeMode) {
        viewModelScope.launch(dispatchers.io) {
            repository.setThemeMode(mode)
        }
    }

    fun onOnboardingCompleted() {
        viewModelScope.launch(dispatchers.io) {
            repository.setOnboardingCompleted(true)
        }
    }

    fun onNotificationPermissionPrompted() {
        viewModelScope.launch(dispatchers.io) {
            repository.setNotificationPermissionAsked(true)
        }
    }

    fun onQuickTileAddedChanged(added: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            repository.setQuickTileAdded(added)
        }
    }

    fun deleteAnalysisRecord(recordId: String) {
        viewModelScope.launch(dispatchers.io) {
            when (val result = repository.deleteAnalysisRecord(recordId)) {
                is AppResult.Success -> Unit
                is AppResult.Error -> {
                    safetyPrivacySession.update {
                        it.copy(dataActionError = result.message, dataActionFeedback = null)
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun clearAnalysisHistory() {
        viewModelScope.launch(dispatchers.io) {
            when (val result = repository.clearAnalysisHistory()) {
                is AppResult.Success -> {
                    safetyPrivacySession.update {
                        it.copy(
                            dataActionFeedback = "All saved analysis history entries were permanently deleted from this device.",
                            dataActionError = null
                        )
                    }
                }
                is AppResult.Error -> {
                    safetyPrivacySession.update {
                        it.copy(dataActionError = result.message, dataActionFeedback = null)
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun saveFamilySafeWord(phrase: String) {
        viewModelScope.launch(dispatchers.io) {
            when (val result = repository.saveFamilySafeWord(phrase)) {
                is AppResult.Success -> {
                    safetyPrivacySession.update {
                        it.copy(
                            revealedSafeWord = null,
                            safeWordFeedback = "Family Safe Word encrypted locally and masked by default.",
                            safeWordError = null
                        )
                    }
                }
                is AppResult.Error -> {
                    safetyPrivacySession.update {
                        it.copy(
                            safeWordError = result.message,
                            safeWordFeedback = null
                        )
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun revealFamilySafeWord() {
        viewModelScope.launch(dispatchers.io) {
            when (val result = repository.revealFamilySafeWord()) {
                is AppResult.Success -> {
                    safetyPrivacySession.update {
                        it.copy(
                            revealedSafeWord = result.data,
                            safeWordError = null
                        )
                    }
                }
                is AppResult.Error -> {
                    safetyPrivacySession.update {
                        it.copy(
                            revealedSafeWord = null,
                            safeWordError = result.message
                        )
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun hideFamilySafeWord() {
        safetyPrivacySession.update { it.copy(revealedSafeWord = null) }
    }

    fun disableFamilySafeWord() {
        viewModelScope.launch(dispatchers.io) {
            when (val result = repository.disableFamilySafeWord()) {
                is AppResult.Success -> {
                    safetyPrivacySession.update {
                        it.copy(
                            revealedSafeWord = null,
                            safeWordFeedback = "Family Safe Word and its local encryption key were permanently erased.",
                            safeWordError = null,
                            dataActionFeedback = "Family Safe Word was erased from this device.",
                            dataActionError = null
                        )
                    }
                }
                is AppResult.Error -> {
                    safetyPrivacySession.update {
                        it.copy(
                            safeWordError = result.message,
                            dataActionError = result.message,
                            dataActionFeedback = null
                        )
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteAllLocalData() {
        viewModelScope.launch(dispatchers.io) {
            when (val result = repository.deleteAllLocalData()) {
                is AppResult.Success -> {
                    safetyPrivacySession.update {
                        it.copy(
                            revealedSafeWord = null,
                            safeWordFeedback = null,
                            safeWordError = null,
                            dataActionFeedback = "All local analysis history, encrypted Family Safe Word, and optional monitoring preferences were erased.",
                            dataActionError = null
                        )
                    }
                }
                is AppResult.Error -> {
                    safetyPrivacySession.update {
                        it.copy(
                            dataActionError = result.message,
                            dataActionFeedback = null
                        )
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun clearSafetyAndPrivacyFeedback() {
        safetyPrivacySession.update {
            it.copy(
                safeWordFeedback = null,
                safeWordError = null,
                dataActionFeedback = null,
                dataActionError = null
            )
        }
    }

    /**
     * Synchronizes Android Telephony listener state on app start/resume and after device restart.
     */
    fun onLifecycleStartOrResume() {
        val state = uiState.value
        if (!state.isPreferencesLoaded) return
        repository.syncCallStateMonitor(
            isEnabledByUser = state.callStateDetectionEnabled,
            hasAskedPermissionBefore = state.phoneStatePermissionAsked
        )
    }

    /**
     * Unregisters telephony listeners and clears any revealed sensitive safe word when UI stops.
     */
    fun onLifecycleStop() {
        hideFamilySafeWord()
        repository.stopCallStateMonitor()
    }

    override fun onCleared() {
        super.onCleared()
        hideFamilySafeWord()
        repository.stopCallStateMonitor()
    }

    companion object {
        fun provideFactory(
            repository: VoiceTrustRepository,
            dispatchers: DispatcherProvider
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(VoiceTrustAppViewModel::class.java)) {
                    return VoiceTrustAppViewModel(repository, dispatchers) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
