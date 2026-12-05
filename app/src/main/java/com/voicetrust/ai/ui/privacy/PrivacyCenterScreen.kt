package com.voicetrust.ai.ui.privacy

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.voicetrust.ai.components.InAppAlertSeverity
import com.voicetrust.ai.components.SignalAlertDialog
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalDangerButton
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalInAppAlertBanner
import com.voicetrust.ai.components.SignalKeyValueRow
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalSectionHeader
import com.voicetrust.ai.components.SignalStatusIndicator
import com.voicetrust.ai.components.SignalStatusTone
import com.voicetrust.ai.data.local.FamilySafeWordMetadata
import com.voicetrust.ai.services.CallMonitoringStatus
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import com.voicetrust.ai.utils.NotificationPermissionStatus
import com.voicetrust.ai.utils.PermissionHelper
import com.voicetrust.ai.utils.PhoneStatePermissionStatus

/**
 * Phase 14 — Dedicated Privacy Center.
 * Covers all 6 required sections truthfully without exaggerated security claims:
 * 1. Data Processing
 * 2. Stored Information
 * 3. Audio Privacy
 * 4. Permissions
 * 5. Delete My Data
 * 6. Privacy Information
 */
@Composable
fun PrivacyCenterScreen(
    notificationPermissionAsked: Boolean,
    phoneStatePermissionAsked: Boolean,
    callMonitoringStatus: CallMonitoringStatus,
    historyCount: Int,
    safeWordMetadata: FamilySafeWordMetadata,
    dataActionFeedback: String?,
    dataActionError: String?,
    onNotificationPermissionPrompted: () -> Unit,
    onDeleteAnalysisHistory: () -> Unit,
    onDeleteSafeWord: () -> Unit,
    onDeleteAllLocalData: () -> Unit,
    onClearDataFeedback: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showNotificationRationale by rememberSaveable { mutableStateOf(false) }
    var confirmClearHistory by rememberSaveable { mutableStateOf(false) }
    var confirmClearSafeWord by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }

    var notificationStatus by rememberSaveable {
        mutableStateOf(
            PermissionHelper.checkNotificationPermissionStatus(context, notificationPermissionAsked)
        )
    }
    var phoneStateStatus by rememberSaveable {
        mutableStateOf(
            PermissionHelper.checkPhoneStatePermissionStatus(context, phoneStatePermissionAsked)
        )
    }

    DisposableEffect(lifecycleOwner, notificationPermissionAsked, phoneStatePermissionAsked) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationStatus = PermissionHelper.checkNotificationPermissionStatus(
                    context = context,
                    hasAskedBefore = notificationPermissionAsked
                )
                phoneStateStatus = PermissionHelper.checkPhoneStatePermissionStatus(
                    context = context,
                    hasAskedBefore = phoneStatePermissionAsked
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationPermissionPrompted()
        notificationStatus = if (granted) {
            NotificationPermissionStatus.GRANTED
        } else {
            NotificationPermissionStatus.DENIED
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Text(
                text = "Privacy Center",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Plain-language details on how VoiceTrust AI handles selected audio, local storage, Android permissions, and data deletion.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        }

        if (dataActionFeedback != null) {
            SignalInAppAlertBanner(
                title = "Local Data Updated",
                message = dataActionFeedback,
                severity = InAppAlertSeverity.SAFE,
                onDismiss = onClearDataFeedback
            )
        }

        if (dataActionError != null) {
            SignalInAppAlertBanner(
                title = "Storage Operation Issue",
                message = dataActionError,
                severity = InAppAlertSeverity.HIGH_RISK,
                onDismiss = onClearDataFeedback
            )
        }

        // Section 1: Data Processing
        SignalCard {
            SignalSectionHeader(
                title = "1. Data Processing",
                supportingText = "What is processed when you select an audio file in Voice Lab."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = "When you pick an audio clip through Android's system file picker, VoiceTrust AI decodes the file in memory, resamples it to 16 kHz mono for the AASIST anti-spoofing model, and runs ONNX Runtime Mobile locally on your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Audio Analysis Mode", value = "On-device only (ONNX Runtime)")
            SignalDivider()
            SignalKeyValueRow(label = "Cloud Audio Processing", value = "Not implemented in this build")
            SignalDivider()
            SignalKeyValueRow(label = "Cellular Call Audio", value = "Not accessed (OS restricted)")
        }

        // Section 2: Stored Information
        SignalCard {
            SignalSectionHeader(
                title = "2. Stored Information",
                supportingText = "Only the local records needed for app functionality are stored on your device."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(
                label = "Analysis History",
                value = "$historyCount saved metadata ${if (historyCount == 1) "entry" else "entries"} (Room DB)"
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Raw Audio Files",
                value = "Not stored by default"
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Family Safe Word",
                value = if (safeWordMetadata.isEnabled) {
                    "Enabled · Android Keystore AES-256-GCM"
                } else {
                    "Not configured"
                }
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "App Preferences",
                value = "DataStore (theme, onboarding, opt-ins)"
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Cloud / Device Backup",
                value = "Disabled (allowBackup=false + XML rules)"
            )
        }

        // Section 3: Audio Privacy
        SignalCard {
            SignalSectionHeader(
                title = "3. Audio Privacy",
                supportingText = "How temporary audio buffers are handled during and after analysis."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = "Selected audio is never automatically uploaded. Temporary PCM and float tensor arrays created during preprocessing are zeroed and released in a finally block when analysis completes, fails, or is cancelled. History stores only report metadata (timestamp, label, risk tier, and model score), not raw audio clips.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Automatic Uploads", value = "None (no INTERNET permission)")
            SignalDivider()
            SignalKeyValueRow(label = "Temporary RAM Buffers", value = "Zeroed & released after each run")
            SignalDivider()
            SignalKeyValueRow(label = "Notification Previews", value = "No filenames or sensitive content")
        }

        // Section 4: Permissions
        SignalCard {
            val phoneStateValue = when {
                callMonitoringStatus == CallMonitoringStatus.UNSUPPORTED_DEVICE ->
                    "Unavailable (no telephony hardware)"
                phoneStateStatus == PhoneStatePermissionStatus.GRANTED ->
                    "Allowed (call state only, no audio)"
                phoneStateStatus == PhoneStatePermissionStatus.DENIED ->
                    "Denied (enable anytime in Settings)"
                else ->
                    "Optional (only if you enable Call-State)"
            }
            SignalSectionHeader(
                title = "4. Permissions",
                supportingText = "VoiceTrust AI declares only two optional permissions and never requests broad storage, contacts, call logs, or accessibility access."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))

            when (notificationStatus) {
                NotificationPermissionStatus.NOT_REQUIRED_BY_OS -> {
                    SignalStatusIndicator(
                        label = "Notifications · Managed by Android (< API 33)",
                        tone = SignalStatusTone.SAFE,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
                NotificationPermissionStatus.GRANTED -> {
                    SignalStatusIndicator(
                        label = "Notifications Allowed (POST_NOTIFICATIONS)",
                        tone = SignalStatusTone.SAFE,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
                NotificationPermissionStatus.NOT_REQUESTED -> {
                    SignalSecondaryButton(
                        text = "Allow Alert Notifications",
                        onClick = { showNotificationRationale = true },
                        leadingIcon = Icons.Rounded.NotificationsActive,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                NotificationPermissionStatus.DENIED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                        SignalStatusIndicator(
                            label = "Notifications Denied · In-App Alerts Active",
                            tone = SignalStatusTone.WARNING,
                            icon = Icons.Rounded.NotificationsOff
                        )
                        Text(
                            text = "You can re-enable or revoke notification permission anytime in Android Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "POST_NOTIFICATIONS", value = "Suspicious & completed scan alerts")
            SignalDivider()
            SignalKeyValueRow(label = "READ_PHONE_STATE", value = phoneStateValue)
            SignalDivider()
            SignalKeyValueRow(label = "INTERNET", value = "Not declared by VoiceTrust AI")
            SignalDivider()
            SignalKeyValueRow(label = "RECORD_AUDIO", value = "Not declared (file import only)")
            SignalDivider()
            SignalKeyValueRow(label = "Storage / Contacts / Logs", value = "Never requested (uses SAF picker)")

            Spacer(modifier = Modifier.height(tokens.spacing.md))
            SignalGhostButton(
                text = "Manage or Revoke Permissions in Android Settings",
                onClick = { PermissionHelper.openAppDetailsSettings(context) },
                leadingIcon = Icons.Rounded.Settings,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 5: Delete My Data
        SignalCard {
            SignalSectionHeader(
                title = "5. Delete My Data",
                supportingText = "Remove saved analysis history, erase your encrypted Family Safe Word, or clear all local app data on this device."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))

            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                SignalGhostButton(
                    text = "Delete Analysis History ($historyCount)",
                    onClick = { confirmClearHistory = true },
                    enabled = historyCount > 0,
                    leadingIcon = Icons.Rounded.DeleteOutline,
                    modifier = Modifier.fillMaxWidth()
                )
                SignalGhostButton(
                    text = "Erase Family Safe Word",
                    onClick = { confirmClearSafeWord = true },
                    enabled = safeWordMetadata.isEnabled,
                    leadingIcon = Icons.Rounded.Key,
                    modifier = Modifier.fillMaxWidth()
                )
                SignalDangerButton(
                    text = "Delete All Local App Data",
                    onClick = { confirmDeleteAll = true },
                    leadingIcon = Icons.Rounded.DeleteForever,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Section 6: Privacy Information
        SignalCard {
            SignalSectionHeader(
                title = "6. Privacy Information",
                supportingText = "Honest disclosure of what is implemented in this release and what remains outside app control."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = "• VoiceTrust AI does not include analytics SDKs, ad trackers, user accounts, or remote audio upload servers in this build.\n" +
                    "• Typography uses Android's Google Play Services Downloadable Fonts provider (`com.google.android.gms.fonts`), which may fetch font files via Play Services if they are not already cached on your device.\n" +
                    "• On-device voice-clone scoring uses the bundled AASIST ONNX model (`assets/models/aasist.onnx`, MIT License) trained on ASVspoof 2019 LA; raw scores are uncalibrated and can be wrong.\n" +
                    "• No mobile app can guarantee complete protection against scams or compromised devices. Always verify urgent requests independently.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            SignalGhostButton(
                text = "Replay Onboarding & Privacy Guide",
                onClick = onReplayOnboarding,
                leadingIcon = Icons.Rounded.Replay,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showNotificationRationale) {
        SignalAlertDialog(
            title = "Why Allow Notifications?",
            message = "Notifications let VoiceTrust AI alert you if a voice check completes with a Suspicious or High Risk result. Notifications never display filenames or sensitive audio content.",
            confirmText = "Continue to Android Prompt",
            dismissText = "Not Now",
            onConfirm = {
                showNotificationRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { showNotificationRationale = false },
            icon = Icons.Rounded.NotificationsActive
        )
    }

    if (confirmClearHistory) {
        SignalAlertDialog(
            title = "Delete All Analysis History?",
            message = "This permanently removes all $historyCount saved analysis reports from the local Room database on this device.",
            confirmText = "Delete History",
            dismissText = "Cancel",
            onConfirm = {
                confirmClearHistory = false
                onDeleteAnalysisHistory()
            },
            onDismiss = { confirmClearHistory = false },
            icon = Icons.Rounded.DeleteOutline
        )
    }

    if (confirmClearSafeWord) {
        SignalAlertDialog(
            title = "Erase Family Safe Word?",
            message = "This removes your encrypted Family Safe Word and deletes its Android Keystore key from this device.",
            confirmText = "Erase Safe Word",
            dismissText = "Cancel",
            onConfirm = {
                confirmClearSafeWord = false
                onDeleteSafeWord()
            },
            onDismiss = { confirmClearSafeWord = false },
            icon = Icons.Rounded.Key
        )
    }

    if (confirmDeleteAll) {
        SignalAlertDialog(
            title = "Delete All Local App Data?",
            message = "This permanently deletes all saved analysis reports, erases your Family Safe Word and Keystore key, and resets call-state and maintenance preferences on this device.",
            confirmText = "Delete All Data",
            dismissText = "Cancel",
            onConfirm = {
                confirmDeleteAll = false
                onDeleteAllLocalData()
            },
            onDismiss = { confirmDeleteAll = false },
            icon = Icons.Rounded.DeleteForever
        )
    }
}
