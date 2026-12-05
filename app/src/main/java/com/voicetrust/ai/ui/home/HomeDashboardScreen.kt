package com.voicetrust.ai.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.PhoneEnabled
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.components.ProtectionRing
import com.voicetrust.ai.components.SignalAccentCard
import com.voicetrust.ai.components.SignalAlertDialog
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalEmptyState
import com.voicetrust.ai.components.SignalErrorState
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalLoadingState
import com.voicetrust.ai.components.SignalPrimaryButton
import com.voicetrust.ai.components.SignalRiskLabel
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalSectionHeader
import com.voicetrust.ai.components.SignalStatusIndicator
import com.voicetrust.ai.components.SignalStatusTone
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.services.CallMonitoringStatus
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import com.voicetrust.ai.utils.PermissionHelper
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeDashboardScreen(
    uiState: HomeUiState,
    onAnalyzeAudio: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenAnalysisResult: (String) -> Unit = {},
    onNextSafetyTip: () -> Unit,
    onRetryRecentActivity: () -> Unit,
    onEnableCallStateDetection: () -> Unit,
    onDisableCallStateDetection: () -> Unit,
    onPhoneStatePermissionResult: (Boolean) -> Unit,
    onRetryCallMonitoring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val context = LocalContext.current
    val protection = uiState.protection

    var showPhonePermissionRationale by rememberSaveable { mutableStateOf(false) }

    val phoneStatePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPhoneStatePermissionResult(granted)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)
    ) {
        // 1. Protection Overview + Primary Action ("Analyze Audio")
        SignalAccentCard(
            accentColor = if (protection.isWarning) colors.crimson else colors.purple
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = tokens.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
                ) {
                    SignalStatusIndicator(
                        label = protection.statusBadge,
                        tone = protection.statusTone
                    )
                    Text(
                        text = protection.headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = protection.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                ProtectionRing(
                    coverageFraction = protection.ringProgress,
                    statusTitle = protection.ringTitle,
                    statusSubtitle = protection.ringSubtitle,
                    isWarning = protection.isWarning,
                    ringSize = 112.dp
                )
            }

            Spacer(modifier = Modifier.height(tokens.spacing.md))

            // Prominent Primary Action
            SignalPrimaryButton(
                text = "Analyze Audio",
                onClick = onAnalyzeAudio,
                leadingIcon = Icons.Rounded.GraphicEq,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 2. Quick Actions (Voice Lab, History, Safety)
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            SignalSectionHeader(title = "Quick Actions")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
            ) {
                QuickActionTile(
                    label = "Voice Lab",
                    icon = Icons.Rounded.GraphicEq,
                    onClick = onAnalyzeAudio,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "History",
                    icon = Icons.Rounded.History,
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "Safety",
                    icon = Icons.Rounded.HealthAndSafety,
                    onClick = onOpenSafety,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Recent Activity (Real Stored Results or Loading / Empty / Error)
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                if (uiState.recentActivity is RecentActivityState.Content) {
                    TextButton(onClick = onOpenHistory) {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.purpleOnContainer
                        )
                    }
                }
            }

            when (val activity = uiState.recentActivity) {
                is RecentActivityState.Loading -> {
                    SignalLoadingState(
                        title = "Loading Recent Activity",
                        supportingText = "Reading locally saved voice verification records."
                    )
                }
                is RecentActivityState.Error -> {
                    SignalErrorState(
                        title = "Unable to Load History",
                        supportingText = activity.message,
                        actionLabel = "Retry",
                        onRetry = onRetryRecentActivity
                    )
                }
                is RecentActivityState.Empty -> {
                    SignalEmptyState(
                        title = "No Voice Analyses Yet",
                        supportingText = "Your completed checks from Voice Lab will appear here. Nothing is fabricated or pre-populated.",
                        icon = Icons.Rounded.History,
                        actionLabel = "Analyze Audio",
                        onAction = onAnalyzeAudio
                    )
                }
                is RecentActivityState.Content -> {
                    SignalCard {
                        activity.records.forEachIndexed { index, record ->
                            if (index > 0) {
                                SignalDivider()
                            }
                            RecentAnalysisRow(
                                record = record,
                                onClick = { onOpenAnalysisResult(record.id) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Anti-Scam Safety Tip
        SignalCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = colors.purpleOnContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Safety Tip · ${uiState.tipIndex + 1}/${uiState.tipCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.purpleOnContainer
                    )
                }
                TextButton(onClick = onNextSafetyTip) {
                    Text(
                        text = "Next Tip",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(tokens.spacing.xs))
            Text(
                text = uiState.safetyTip.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.xxs))
            Text(
                text = uiState.safetyTip.body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalGhostButton(
                text = "Open Safety Guide",
                onClick = onOpenSafety,
                leadingIcon = Icons.Rounded.HealthAndSafety
            )
        }

        // 5. Call Monitoring Status (Supported Android Telephony State & Honest Limitations)
        SignalCard {
            val status = uiState.callMonitoringStatus
            val isElevatedCallAlert =
                status == CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE ||
                    status == CallMonitoringStatus.CALL_DETECTED_RINGING

            val tone = when (status) {
                CallMonitoringStatus.AUTHORIZED_AUDIO_AVAILABLE -> SignalStatusTone.SAFE
                CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE,
                CallMonitoringStatus.CALL_DETECTED_RINGING,
                CallMonitoringStatus.PERMISSION_DENIED,
                CallMonitoringStatus.INTERRUPTED -> SignalStatusTone.WARNING
                CallMonitoringStatus.NO_CALL_DETECTED,
                CallMonitoringStatus.NOT_ENABLED,
                CallMonitoringStatus.UNSUPPORTED_DEVICE -> SignalStatusTone.NEUTRAL
            }

            val icon = when (status) {
                CallMonitoringStatus.AUTHORIZED_AUDIO_AVAILABLE -> Icons.Rounded.PhoneInTalk
                CallMonitoringStatus.CALL_DETECTED_RINGING -> Icons.Rounded.RingVolume
                CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE -> Icons.Rounded.PhoneDisabled
                CallMonitoringStatus.NO_CALL_DETECTED -> Icons.Rounded.PhoneEnabled
                CallMonitoringStatus.INTERRUPTED -> Icons.Rounded.WarningAmber
                CallMonitoringStatus.PERMISSION_DENIED,
                CallMonitoringStatus.NOT_ENABLED,
                CallMonitoringStatus.UNSUPPORTED_DEVICE -> Icons.Rounded.PhoneDisabled
            }

            SignalSectionHeader(
                title = "Call Status",
                supportingText = "Supported Android call-state detection · Never reads call logs or live cellular audio."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalStatusIndicator(
                label = status.label,
                tone = tone,
                icon = icon
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = status.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isElevatedCallAlert) colors.textPrimary else colors.textSecondary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))

            when (status) {
                CallMonitoringStatus.NOT_ENABLED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                        SignalSecondaryButton(
                            text = "Enable Call-State Detection",
                            onClick = {
                                if (PermissionHelper.hasPhoneStatePermission(context)) {
                                    onEnableCallStateDetection()
                                } else if (uiState.phoneStatePermissionAsked) {
                                    PermissionHelper.openAppDetailsSettings(context)
                                } else {
                                    showPhonePermissionRationale = true
                                }
                            },
                            leadingIcon = Icons.Rounded.PhoneEnabled,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SignalGhostButton(
                            text = "Analyze Recording in Voice Lab",
                            onClick = onAnalyzeAudio,
                            leadingIcon = Icons.Rounded.GraphicEq,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                CallMonitoringStatus.PERMISSION_DENIED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                        SignalSecondaryButton(
                            text = "Open Android Settings",
                            onClick = { PermissionHelper.openAppDetailsSettings(context) },
                            leadingIcon = Icons.Rounded.Settings,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SignalGhostButton(
                            text = "Analyze Recording in Voice Lab",
                            onClick = onAnalyzeAudio,
                            leadingIcon = Icons.Rounded.GraphicEq,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                CallMonitoringStatus.INTERRUPTED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                        SignalSecondaryButton(
                            text = "Retry Call Detection",
                            onClick = onRetryCallMonitoring,
                            leadingIcon = Icons.Rounded.Refresh,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SignalGhostButton(
                            text = "Analyze Recording in Voice Lab",
                            onClick = onAnalyzeAudio,
                            leadingIcon = Icons.Rounded.GraphicEq,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                CallMonitoringStatus.UNSUPPORTED_DEVICE -> {
                    SignalGhostButton(
                        text = "Analyze Recording in Voice Lab",
                        onClick = onAnalyzeAudio,
                        leadingIcon = Icons.Rounded.GraphicEq,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CallMonitoringStatus.NO_CALL_DETECTED,
                CallMonitoringStatus.CALL_DETECTED_RINGING,
                CallMonitoringStatus.CALL_DETECTED_AUDIO_UNAVAILABLE,
                CallMonitoringStatus.AUTHORIZED_AUDIO_AVAILABLE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                        SignalSecondaryButton(
                            text = "Analyze Recording in Voice Lab",
                            onClick = onAnalyzeAudio,
                            leadingIcon = Icons.Rounded.GraphicEq,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SignalGhostButton(
                            text = "Turn Off Call Detection",
                            onClick = onDisableCallStateDetection,
                            leadingIcon = Icons.Rounded.PhoneDisabled,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showPhonePermissionRationale) {
        SignalAlertDialog(
            title = "Why Phone State Permission?",
            message = "VoiceTrust AI uses Android's Phone State permission only to know when a call is idle, ringing, or active while the app is open. It never reads caller phone numbers, call logs, contacts, or live cellular call audio.",
            confirmText = "Continue to Android Prompt",
            dismissText = "Not Now",
            onConfirm = {
                showPhonePermissionRationale = false
                phoneStatePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
            },
            onDismiss = { showPhonePermissionRationale = false },
            icon = Icons.Rounded.PhoneEnabled
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 82.dp),
        shape = RoundedCornerShape(tokens.radius.lg),
        color = colors.surfaceElevated,
        border = BorderStroke(tokens.dimensions.hairlineStroke, colors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = tokens.spacing.sm, vertical = tokens.spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.purpleOnContainer,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentAnalysisRow(
    record: VoiceAnalysisRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val formattedDate = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(record.analyzedAtEpochMs))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = tokens.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = record.sourceLabel,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${record.durationSeconds}s",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SignalRiskLabel(tier = record.riskTier)
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}
