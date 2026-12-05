package com.voicetrust.ai.services

import kotlinx.coroutines.flow.StateFlow

enum class MonitoringServiceState {
    STOPPED,
    PREPARED,
    ACTIVE
}

/**
 * Honest state of supported Android call-state detection.
 * Explicitly distinguishes:
 * - No call detected
 * - Call detected (ringing)
 * - Call detected — live audio unavailable (active cellular call on standard Android)
 * - Authorized audio available (only if a legitimate supported audio source provides it)
 * plus reliable system states (Not Enabled, Permission Denied, Unsupported Device, Interrupted).
 */
enum class CallMonitoringStatus(
    val label: String,
    val explanation: String
) {
    NOT_ENABLED(
        label = "Call-State Detection Off",
        explanation = "Optional call-state detection is off. Enable it to see when a call is active, or open Voice Lab anytime to inspect a recording."
    ),
    UNSUPPORTED_DEVICE(
        label = "Not Supported on This Device",
        explanation = "This device does not expose Android cellular telephony hardware. You can still analyze audio recordings directly in Voice Lab."
    ),
    PERMISSION_DENIED(
        label = "Phone Permission Needed",
        explanation = "Call-state detection is unavailable while Phone permission is turned off. VoiceTrust AI will not ask again—enable it anytime in Android Settings."
    ),
    INTERRUPTED(
        label = "Call Detection Interrupted",
        explanation = "Android interrupted the telephony listener. Tap Retry or reopen the app to resume call-state detection."
    ),
    NO_CALL_DETECTED(
        label = "No call detected",
        explanation = "Monitoring Android call state without polling. Note: standard Android apps cannot directly capture live cellular call audio."
    ),
    CALL_DETECTED_RINGING(
        label = "Call detected",
        explanation = "An incoming phone call is ringing. Remember that VoiceTrust AI cannot listen to live cellular call audio—verify urgent requests calmly or inspect recordings in Voice Lab."
    ),
    CALL_DETECTED_AUDIO_UNAVAILABLE(
        label = "Call detected — live audio unavailable.",
        explanation = "An active phone call is in progress, and Android restricts ordinary apps from capturing cellular call audio. Hang up and call back on a saved number, or analyze a saved voice clip in Voice Lab."
    ),
    AUTHORIZED_AUDIO_AVAILABLE(
        label = "Authorized audio available",
        explanation = "An authorized, user-initiated audio source is available for analysis in Voice Lab."
    )
}

/**
 * Lifecycle-aware call-state monitoring contract.
 */
interface CallStateMonitor {
    val serviceState: StateFlow<MonitoringServiceState>
    val callMonitoringStatus: StateFlow<CallMonitoringStatus>
    fun syncState(isEnabledByUser: Boolean, hasAskedPermissionBefore: Boolean)
    fun startIfAuthorized(isEnabledByUser: Boolean, hasAskedPermissionBefore: Boolean)
    fun stop()
}
