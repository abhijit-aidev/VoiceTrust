package com.voicetrust.ai.services

import android.content.Context
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import com.voicetrust.ai.utils.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Supported, battery-conscious Android Telephony call-state monitor.
 *
 * - API 31+ (Android 12+): Uses TelephonyManager.registerTelephonyCallback with CallStateListener.
 * - API 26–30 (Android 8.0–11): Uses TelephonyManager.listen with PhoneStateListener.LISTEN_CALL_STATE.
 * - Uses only READ_PHONE_STATE (no call logs, no contacts, no hidden APIs, no Accessibility Service).
 * - Never claims cellular call audio access: CALL_STATE_OFFHOOK maps honestly to
 *   CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE.
 * - Registers only while lifecycle is started/active and unregisters cleanly on stop to avoid battery drain.
 */
class AndroidCallStateMonitor(
    context: Context
) : CallStateMonitor {

    private val appContext = context.applicationContext
    private val telephonyManager: TelephonyManager? =
        appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val _serviceState = MutableStateFlow(MonitoringServiceState.STOPPED)
    override val serviceState: StateFlow<MonitoringServiceState> = _serviceState.asStateFlow()

    private val _callMonitoringStatus = MutableStateFlow(CallMonitoringStatus.NOT_ENABLED)
    override val callMonitoringStatus: StateFlow<CallMonitoringStatus> =
        _callMonitoringStatus.asStateFlow()

    private var api31Callback: Any? = null
    private var legacyListener: Any? = null
    private var isRegistered: Boolean = false

    override fun syncState(isEnabledByUser: Boolean, hasAskedPermissionBefore: Boolean) {
        if (!isDeviceSupported()) {
            unregisterInternal()
            _serviceState.value = MonitoringServiceState.STOPPED
            _callMonitoringStatus.value = CallMonitoringStatus.UNSUPPORTED_DEVICE
            return
        }

        if (!isEnabledByUser) {
            unregisterInternal()
            _serviceState.value = MonitoringServiceState.STOPPED
            _callMonitoringStatus.value = if (
                !PermissionHelper.hasPhoneStatePermission(appContext) && hasAskedPermissionBefore
            ) {
                CallMonitoringStatus.PERMISSION_DENIED
            } else {
                CallMonitoringStatus.NOT_ENABLED
            }
            return
        }

        if (!PermissionHelper.hasPhoneStatePermission(appContext)) {
            unregisterInternal()
            _serviceState.value = MonitoringServiceState.STOPPED
            _callMonitoringStatus.value = CallMonitoringStatus.PERMISSION_DENIED
            return
        }

        // Enabled and authorized: ensure listener is active
        if (!isRegistered) {
            registerInternal()
        }
    }

    override fun startIfAuthorized(isEnabledByUser: Boolean, hasAskedPermissionBefore: Boolean) {
        syncState(isEnabledByUser = isEnabledByUser, hasAskedPermissionBefore = hasAskedPermissionBefore)
    }

    override fun stop() {
        unregisterInternal()
        _serviceState.value = MonitoringServiceState.STOPPED
    }

    private fun isDeviceSupported(): Boolean {
        return telephonyManager != null && PermissionHelper.hasTelephonyHardware(appContext)
    }

    private fun registerInternal() {
        val manager = telephonyManager ?: run {
            _serviceState.value = MonitoringServiceState.STOPPED
            _callMonitoringStatus.value = CallMonitoringStatus.UNSUPPORTED_DEVICE
            return
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                registerApi31Callback(manager)
            } else {
                registerLegacyListener(manager)
            }
            isRegistered = true
            _serviceState.value = MonitoringServiceState.ACTIVE
            if (
                _callMonitoringStatus.value == CallMonitoringStatus.NOT_ENABLED ||
                _callMonitoringStatus.value == CallMonitoringStatus.PERMISSION_DENIED ||
                _callMonitoringStatus.value == CallMonitoringStatus.INTERRUPTED
            ) {
                _callMonitoringStatus.value = CallMonitoringStatus.NO_CALL_DETECTED
            }
        } catch (_: SecurityException) {
            unregisterInternal()
            _serviceState.value = MonitoringServiceState.STOPPED
            _callMonitoringStatus.value = CallMonitoringStatus.PERMISSION_DENIED
        } catch (_: RuntimeException) {
            unregisterInternal()
            _serviceState.value = MonitoringServiceState.STOPPED
            _callMonitoringStatus.value = CallMonitoringStatus.INTERRUPTED
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerApi31Callback(manager: TelephonyManager) {
        val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                handleCallStateChange(state)
            }
        }
        manager.registerTelephonyCallback(appContext.mainExecutor, callback)
        api31Callback = callback
    }

    @Suppress("DEPRECATION")
    private fun registerLegacyListener(manager: TelephonyManager) {
        val listener = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                // Intentionally ignore phoneNumber; VoiceTrust AI never reads or stores caller numbers.
                handleCallStateChange(state)
            }
        }
        manager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        legacyListener = listener
    }

    private fun unregisterInternal() {
        val manager = telephonyManager
        if (manager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val cb = api31Callback as? TelephonyCallback
                    if (cb != null) {
                        manager.unregisterTelephonyCallback(cb)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val listener = legacyListener as? PhoneStateListener
                    if (listener != null) {
                        @Suppress("DEPRECATION")
                        manager.listen(listener, PhoneStateListener.LISTEN_NONE)
                    }
                }
            } catch (_: RuntimeException) {
                // Safely ignore teardown errors on unsupported/restarted telephony stacks
            }
        }
        api31Callback = null
        legacyListener = null
        isRegistered = false
    }

    private fun handleCallStateChange(telephonyState: Int) {
        _callMonitoringStatus.value = mapTelephonyStateToStatus(telephonyState)
    }

    companion object {
        /**
         * Maps Android TelephonyManager call states to honest VoiceTrust statuses.
         * CALL_STATE_OFFHOOK always reports live audio unavailable for ordinary third-party apps.
         */
        fun mapTelephonyStateToStatus(telephonyState: Int): CallMonitoringStatus {
            return when (telephonyState) {
                TelephonyManager.CALL_STATE_IDLE -> CallMonitoringStatus.NO_CALL_DETECTED
                TelephonyManager.CALL_STATE_RINGING -> CallMonitoringStatus.CALL_DETECTED_RINGING
                TelephonyManager.CALL_STATE_OFFHOOK ->
                    CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE
                else -> CallMonitoringStatus.INTERRUPTED
            }
        }
    }
}
