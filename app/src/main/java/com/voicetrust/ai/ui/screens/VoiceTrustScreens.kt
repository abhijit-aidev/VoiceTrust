package com.voicetrust.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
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
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalKeyValueRow
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalSectionHeader
import com.voicetrust.ai.components.SignalStatusIndicator
import com.voicetrust.ai.components.SignalStatusTone
import com.voicetrust.ai.services.QuickTileAddRequestOutcome
import com.voicetrust.ai.services.QuickTileAvailability
import com.voicetrust.ai.services.QuickTileHelper
import com.voicetrust.ai.theme.ThemeMode
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import com.voicetrust.ai.utils.NotificationPermissionStatus
import com.voicetrust.ai.utils.PermissionHelper
import java.text.DateFormat
import java.util.Date

// HistoryScreen -> com.voicetrust.ai.ui.history.HistoryScreen
// SafetyScreen -> com.voicetrust.ai.ui.safety.SafetyScreen
// PrivacyCenterScreen -> com.voicetrust.ai.ui.privacy.PrivacyCenterScreen

@Composable
fun SettingsScreen(
    currentThemeMode: ThemeMode,
    quickTileAdded: Boolean,
    lastMaintenanceEpochMs: Long?,
    notificationPermissionAsked: Boolean = false,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onQuickTileAddedChanged: (Boolean) -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val tileAvailability = QuickTileHelper.getTileAvailability(context, quickTileAdded)
    val supportsSystemAddPrompt = QuickTileHelper.supportsSystemAddTilePrompt(context)
    var tileFeedbackMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var notificationStatus by rememberSaveable {
        mutableStateOf(
            PermissionHelper.checkNotificationPermissionStatus(context, notificationPermissionAsked)
        )
    }

    DisposableEffect(lifecycleOwner, notificationPermissionAsked) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationStatus = PermissionHelper.checkNotificationPermissionStatus(
                    context = context,
                    hasAskedBefore = notificationPermissionAsked
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val formattedMaintenanceTime = lastMaintenanceEpochMs?.let { epoch ->
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(epoch))
    } ?: "Scheduled · Pending first run"

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Text(
                text = "Appearance & System",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Manage DARK SIGNAL themes, Android Quick Settings tile setup, notifications, and battery-safe background behavior.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        }

        SignalCard {
            SignalSectionHeader(
                title = "Theme Mode",
                supportingText = "Saved locally in Android DataStore · Active: ${currentThemeMode.name}"
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val isSelected = mode == currentThemeMode
                    if (isSelected) {
                        SignalSecondaryButton(
                            text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                            onClick = { onSelectThemeMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        SignalGhostButton(
                            text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                            onClick = { onSelectThemeMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Settings Tile Setup & Availability
        SignalCard {
            SignalSectionHeader(
                title = "Quick Settings Tile",
                supportingText = "Open Voice Lab in one tap from Android Quick Settings without running persistent background services."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))

            when (tileAvailability) {
                QuickTileAvailability.ADDED -> {
                    SignalStatusIndicator(
                        label = "Added to Quick Settings",
                        tone = SignalStatusTone.SAFE,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
                QuickTileAvailability.AVAILABLE_NOT_ADDED -> {
                    SignalStatusIndicator(
                        label = "Available · Not Added Yet",
                        tone = SignalStatusTone.NEUTRAL,
                        icon = Icons.Rounded.Widgets
                    )
                }
                QuickTileAvailability.UNAVAILABLE_DEVICE -> {
                    SignalStatusIndicator(
                        label = "Unavailable on This Device",
                        tone = SignalStatusTone.WARNING,
                        icon = Icons.Rounded.Block
                    )
                }
            }

            Spacer(modifier = Modifier.height(tokens.spacing.sm))

            if (tileAvailability == QuickTileAvailability.UNAVAILABLE_DEVICE) {
                Text(
                    text = "This device form factor does not expose standard Android Quick Settings tiles. Open VoiceTrust AI directly from your launcher anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            } else {
                Text(
                    text = "VoiceTrust AI never adds tiles silently or alters system settings without your action. Follow Android's supported Edit flow below:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(tokens.spacing.sm))
                SignalDivider()
                SignalKeyValueRow(label = "01. Open Shade", value = "Swipe down twice from top")
                SignalDivider()
                SignalKeyValueRow(label = "02. Edit Tiles", value = "Tap the Edit (pencil) icon")
                SignalDivider()
                SignalKeyValueRow(label = "03. Drag Tile", value = "Move \"VoiceTrust AI\" up")
                SignalDivider()
                SignalKeyValueRow(label = "Tap Action", value = "Opens Voice Lab directly")

                if (tileAvailability == QuickTileAvailability.AVAILABLE_NOT_ADDED && supportsSystemAddPrompt) {
                    Spacer(modifier = Modifier.height(tokens.spacing.md))
                    SignalSecondaryButton(
                        text = "Request Android Add-Tile Prompt",
                        onClick = {
                            QuickTileHelper.requestAddTileWithUserConfirmation(context) { outcome ->
                                when (outcome) {
                                    QuickTileAddRequestOutcome.ADDED -> {
                                        onQuickTileAddedChanged(true)
                                        tileFeedbackMessage = "VoiceTrust AI tile added to Quick Settings."
                                    }
                                    QuickTileAddRequestOutcome.ALREADY_ADDED -> {
                                        onQuickTileAddedChanged(true)
                                        tileFeedbackMessage = "The VoiceTrust AI tile is already in your Quick Settings."
                                    }
                                    QuickTileAddRequestOutcome.DENIED -> {
                                        tileFeedbackMessage = "Not added. You can still drag the tile manually via Quick Settings Edit anytime."
                                    }
                                    QuickTileAddRequestOutcome.MANUAL_REQUIRED -> {
                                        tileFeedbackMessage = "Use the 3 manual steps above to drag the tile into Quick Settings."
                                    }
                                    QuickTileAddRequestOutcome.UNAVAILABLE -> {
                                        tileFeedbackMessage = "Quick Settings prompt is unavailable on this device."
                                    }
                                }
                            }
                        },
                        leadingIcon = Icons.Rounded.Widgets,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (tileFeedbackMessage != null) {
                    Spacer(modifier = Modifier.height(tokens.spacing.sm))
                    Text(
                        text = tileFeedbackMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        // Background Reliability & Battery-Safe Policy
        SignalCard {
            SignalSectionHeader(
                title = "Background Reliability & Battery",
                supportingText = "Only genuinely required deferrable work runs in the background—no idle foreground services or hidden audio capture."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Foreground Service", value = "None running (battery-safe)")
            SignalDivider()
            SignalKeyValueRow(label = "Call-State Listener", value = "Lifecycle-bound (ON_START / ON_STOP)")
            SignalDivider()
            SignalKeyValueRow(label = "Deferrable Upkeep", value = "WorkManager · Daily (battery OK)")
            SignalDivider()
            SignalKeyValueRow(label = "Last Upkeep Sync", value = formattedMaintenanceTime)
            SignalDivider()
            SignalKeyValueRow(label = "Continuous Audio", value = "Not running or claimed")
        }

        // Notification Channels & Android Notification Settings Shortcut
        SignalCard {
            SignalSectionHeader(
                title = "Alerts & Notifications",
                supportingText = "Privacy-safe lock-screen previews · Separate channels for security alerts, analysis updates, and protection status."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            when (notificationStatus) {
                NotificationPermissionStatus.GRANTED,
                NotificationPermissionStatus.NOT_REQUIRED_BY_OS -> {
                    SignalStatusIndicator(
                        label = "Notifications Allowed",
                        tone = SignalStatusTone.SAFE,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
                NotificationPermissionStatus.DENIED -> {
                    SignalStatusIndicator(
                        label = "Notifications Denied · In-App Alerts Active",
                        tone = SignalStatusTone.WARNING,
                        icon = Icons.Rounded.NotificationsOff
                    )
                }
                NotificationPermissionStatus.NOT_REQUESTED -> {
                    SignalStatusIndicator(
                        label = "Not Requested Yet · Optional",
                        tone = SignalStatusTone.NEUTRAL,
                        icon = Icons.Rounded.NotificationsActive
                    )
                }
            }
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Security Alerts", value = "Suspicious & High Risk results")
            SignalDivider()
            SignalKeyValueRow(label = "Analysis Updates", value = "Completed & inconclusive scans")
            SignalDivider()
            SignalKeyValueRow(label = "Protection Status", value = "Call-state & upkeep changes")
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            SignalSecondaryButton(
                text = "Open Android Notification Settings",
                onClick = { PermissionHelper.openAppNotificationSettings(context) },
                leadingIcon = Icons.Rounded.Settings,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SignalCard {
            SignalSectionHeader(
                title = "Privacy & Onboarding",
                supportingText = "Review data handling, manage permissions, delete local data, or replay the introduction anytime."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                SignalSecondaryButton(
                    text = "Open Privacy Center",
                    onClick = onOpenPrivacyCenter,
                    leadingIcon = Icons.Rounded.Lock,
                    modifier = Modifier.fillMaxWidth()
                )
                SignalGhostButton(
                    text = "Replay Onboarding Tour",
                    onClick = onReplayOnboarding,
                    leadingIcon = Icons.Rounded.Replay,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        SignalCard {
            SignalSectionHeader(
                title = "About & Design Profile",
                supportingText = "DARK SIGNAL — VOICE SECURITY · v1.0.0"
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Headings", value = "Space Grotesk")
            SignalDivider()
            SignalKeyValueRow(label = "Body Copy", value = "Inter")
            SignalDivider()
            SignalKeyValueRow(label = "Technical Values", value = "JetBrains Mono")
            SignalDivider()
            SignalKeyValueRow(label = "AI Model Target", value = "AASIST (MIT, clovaai/aasist)")
        }
    }
}
