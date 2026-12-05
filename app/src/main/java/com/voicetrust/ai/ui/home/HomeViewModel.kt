package com.voicetrust.ai.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicetrust.ai.ai.ModelReadinessState
import com.voicetrust.ai.components.SignalStatusTone
import com.voicetrust.ai.domain.model.SafetyTip
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.repository.VoiceTrustRepository
import com.voicetrust.ai.services.CallMonitoringStatus
import com.voicetrust.ai.services.MonitoringServiceState
import com.voicetrust.ai.utils.AppResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Truthful protection state derived strictly from active service and inference status.
 * Never reports "Protected" unless live authorized audio verification is genuinely running.
 */
data class ProtectionOverviewModel(
    val statusBadge: String,
    val statusTone: SignalStatusTone,
    val ringTitle: String,
    val ringSubtitle: String,
    val ringProgress: Float,
    val headline: String,
    val explanation: String,
    val isWarning: Boolean
)

sealed interface RecentActivityState {
    data object Loading : RecentActivityState
    data object Empty : RecentActivityState
    data class Content(val records: List<VoiceAnalysisRecord>) : RecentActivityState
    data class Error(val message: String) : RecentActivityState
}

data class HomeUiState(
    val protection: ProtectionOverviewModel = ProtectionOverviewModel(
        statusBadge = "Auto-Shield Off",
        statusTone = SignalStatusTone.NEUTRAL,
        ringTitle = "Manual",
        ringSubtitle = "Shield Off",
        ringProgress = 0f,
        headline = "Manual Verification Mode",
        explanation = "Real-time background monitoring is off. Use Analyze Audio in Voice Lab to inspect a voice clip.",
        isWarning = false
    ),
    val recentActivity: RecentActivityState = RecentActivityState.Loading,
    val safetyTip: SafetyTip = SafetyTip(
        id = "callback",
        title = "Hang Up and Call Back",
        body = "If someone claiming to be a relative or bank demands urgent money, hang up and dial their saved number directly."
    ),
    val tipIndex: Int = 0,
    val tipCount: Int = 1,
    val callStateDetectionEnabled: Boolean = false,
    val phoneStatePermissionAsked: Boolean = false,
    val callMonitoringStatus: CallMonitoringStatus = CallMonitoringStatus.NOT_ENABLED,
    val inferenceReadiness: ModelReadinessState = ModelReadinessState.NOT_LOADED
)

class HomeViewModel(
    private val repository: VoiceTrustRepository
) : ViewModel() {

    private val safetyTips: List<SafetyTip> = repository.getSafetyTips()
    private val selectedTipIndex = MutableStateFlow(0)
    private val refreshNonce = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.runtimeState,
        repository.userPreferences,
        repository.analysisHistory,
        selectedTipIndex,
        refreshNonce
    ) { runtime, prefs, historyResult, tipIdx, _ ->
        val safeIndex = if (safetyTips.isEmpty()) 0 else tipIdx % safetyTips.size
        val currentTip = safetyTips.getOrElse(safeIndex) { HomeUiState().safetyTip }

        val protection = deriveProtectionOverview(
            serviceState = runtime.monitoringServiceState,
            callStatus = runtime.callMonitoringStatus,
            inferenceReadiness = runtime.inferenceReadiness
        )

        val activityState = when (historyResult) {
            is AppResult.Loading -> RecentActivityState.Loading
            is AppResult.Error -> RecentActivityState.Error(historyResult.message)
            is AppResult.Success -> {
                if (historyResult.data.isEmpty()) {
                    RecentActivityState.Empty
                } else {
                    RecentActivityState.Content(historyResult.data.take(3))
                }
            }
        }

        HomeUiState(
            protection = protection,
            recentActivity = activityState,
            safetyTip = currentTip,
            tipIndex = safeIndex,
            tipCount = safetyTips.size.coerceAtLeast(1),
            callStateDetectionEnabled = prefs.callStateDetectionEnabled,
            phoneStatePermissionAsked = prefs.phoneStatePermissionAsked,
            callMonitoringStatus = runtime.callMonitoringStatus,
            inferenceReadiness = runtime.inferenceReadiness
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = HomeUiState()
    )

    fun onNextSafetyTip() {
        if (safetyTips.isNotEmpty()) {
            selectedTipIndex.update { (it + 1) % safetyTips.size }
        }
    }

    fun onRetryRecentActivity() {
        refreshNonce.update { it + 1 }
    }

    fun onEnableCallStateDetection() {
        viewModelScope.launch {
            repository.setCallStateDetectionEnabled(true)
            repository.syncCallStateMonitor(
                isEnabledByUser = true,
                hasAskedPermissionBefore = uiState.value.phoneStatePermissionAsked
            )
        }
    }

    fun onDisableCallStateDetection() {
        viewModelScope.launch {
            repository.setCallStateDetectionEnabled(false)
            repository.syncCallStateMonitor(
                isEnabledByUser = false,
                hasAskedPermissionBefore = uiState.value.phoneStatePermissionAsked
            )
        }
    }

    fun onPhoneStatePermissionResult(granted: Boolean) {
        viewModelScope.launch {
            repository.setPhoneStatePermissionAsked(true)
            repository.setCallStateDetectionEnabled(granted)
            repository.syncCallStateMonitor(
                isEnabledByUser = granted,
                hasAskedPermissionBefore = true
            )
        }
    }

    fun onRetryCallMonitoring() {
        val current = uiState.value
        repository.syncCallStateMonitor(
            isEnabledByUser = current.callStateDetectionEnabled,
            hasAskedPermissionBefore = current.phoneStatePermissionAsked
        )
    }

    private fun deriveProtectionOverview(
        serviceState: MonitoringServiceState,
        callStatus: CallMonitoringStatus,
        inferenceReadiness: ModelReadinessState
    ): ProtectionOverviewModel {
        return when (callStatus) {
            CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE -> {
                ProtectionOverviewModel(
                    statusBadge = "Live Audio Unavailable",
                    statusTone = SignalStatusTone.WARNING,
                    ringTitle = "Call",
                    ringSubtitle = "No Audio",
                    ringProgress = 0.25f,
                    headline = "Call detected — live audio unavailable.",
                    explanation = "Android does not grant ordinary third-party apps cellular call audio. Hang up and call back on a saved number, or inspect a saved voice clip in Voice Lab.",
                    isWarning = true
                )
            }
            CallMonitoringStatus.CALL_DETECTED_RINGING -> {
                ProtectionOverviewModel(
                    statusBadge = "Call Detected",
                    statusTone = SignalStatusTone.WARNING,
                    ringTitle = "Ringing",
                    ringSubtitle = "No Audio",
                    ringProgress = 0.35f,
                    headline = "Incoming Call Detected",
                    explanation = "VoiceTrust AI sees the call state only—live cellular audio is unavailable on standard Android. Stay cautious if a caller demands urgent money or codes.",
                    isWarning = true
                )
            }
            CallMonitoringStatus.AUTHORIZED_AUDIO_AVAILABLE -> {
                if (
                    serviceState == MonitoringServiceState.ACTIVE &&
                    inferenceReadiness == ModelReadinessState.READY
                ) {
                    ProtectionOverviewModel(
                        statusBadge = "Shield Active",
                        statusTone = SignalStatusTone.SAFE,
                        ringTitle = "Active",
                        ringSubtitle = "Authorized",
                        ringProgress = 1f,
                        headline = "Authorized Voice Shield Running",
                        explanation = "Live audio verification is actively running on your authorized audio stream.",
                        isWarning = false
                    )
                } else {
                    ProtectionOverviewModel(
                        statusBadge = "Audio Source Ready",
                        statusTone = SignalStatusTone.NEUTRAL,
                        ringTitle = "Ready",
                        ringSubtitle = "Voice Lab",
                        ringProgress = 0.5f,
                        headline = "Authorized Audio Available",
                        explanation = "Open Voice Lab to analyze your user-selected or recorded audio clip.",
                        isWarning = false
                    )
                }
            }
            CallMonitoringStatus.NO_CALL_DETECTED -> {
                ProtectionOverviewModel(
                    statusBadge = "Call-State Active",
                    statusTone = SignalStatusTone.NEUTRAL,
                    ringTitle = "Standby",
                    ringSubtitle = "No Call",
                    ringProgress = 0.35f,
                    headline = "Call-State Detection Active",
                    explanation = "No call detected. Android restricts cellular call audio, so use Analyze Audio in Voice Lab whenever you want to inspect a voice clip.",
                    isWarning = false
                )
            }
            CallMonitoringStatus.PERMISSION_DENIED -> {
                ProtectionOverviewModel(
                    statusBadge = "Phone Permission Off",
                    statusTone = SignalStatusTone.WARNING,
                    ringTitle = "Manual",
                    ringSubtitle = "Phone Off",
                    ringProgress = 0f,
                    headline = "Manual Verification Mode",
                    explanation = "Call-state detection is off while Phone permission is denied. You can still analyze any voice recording in Voice Lab.",
                    isWarning = false
                )
            }
            CallMonitoringStatus.INTERRUPTED -> {
                ProtectionOverviewModel(
                    statusBadge = "Listener Paused",
                    statusTone = SignalStatusTone.WARNING,
                    ringTitle = "Paused",
                    ringSubtitle = "Retry",
                    ringProgress = 0.1f,
                    headline = "Call-State Detection Interrupted",
                    explanation = "Android interrupted the telephony listener. Tap Retry below or use Voice Lab for manual voice checks.",
                    isWarning = true
                )
            }
            CallMonitoringStatus.UNSUPPORTED_DEVICE -> {
                ProtectionOverviewModel(
                    statusBadge = "Manual Only",
                    statusTone = SignalStatusTone.NEUTRAL,
                    ringTitle = "Manual",
                    ringSubtitle = "No Radio",
                    ringProgress = 0f,
                    headline = "Manual Verification Mode",
                    explanation = "This device has no cellular telephony hardware. Use Analyze Audio in Voice Lab to inspect voice clips.",
                    isWarning = false
                )
            }
            CallMonitoringStatus.NOT_ENABLED -> {
                ProtectionOverviewModel(
                    statusBadge = "Auto-Shield Off",
                    statusTone = SignalStatusTone.NEUTRAL,
                    ringTitle = "Manual",
                    ringSubtitle = "Shield Off",
                    ringProgress = 0f,
                    headline = "Manual Verification Mode",
                    explanation = "Call-state detection is currently off. Enable it below for call alerts, or use Analyze Audio in Voice Lab anytime.",
                    isWarning = false
                )
            }
        }
    }

    companion object {
        fun provideFactory(
            repository: VoiceTrustRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                    return HomeViewModel(repository) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
