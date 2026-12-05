package com.voicetrust.ai.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.voicetrust.ai.components.ProtectionRing
import com.voicetrust.ai.components.SignalAccentCard
import com.voicetrust.ai.components.SignalAlertDialog
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalCore
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalIconButton
import com.voicetrust.ai.components.SignalKeyValueRow
import com.voicetrust.ai.components.SignalPrimaryButton
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalSectionHeader
import com.voicetrust.ai.components.SignalStatusIndicator
import com.voicetrust.ai.components.SignalStatusTone
import com.voicetrust.ai.components.SignalStepProgressBar
import com.voicetrust.ai.components.ThreatMeter
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import com.voicetrust.ai.utils.NotificationPermissionStatus
import com.voicetrust.ai.utils.PermissionHelper

private const val TOTAL_ONBOARDING_STEPS = 5

@Composable
fun OnboardingScreen(
    isReplay: Boolean,
    notificationPermissionAsked: Boolean,
    onNotificationPermissionPrompted: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    onExitReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentStep by rememberSaveable { mutableIntStateOf(1) }
    var showNotificationRationaleDialog by rememberSaveable { mutableStateOf(false) }
    var notificationStatus by rememberSaveable {
        mutableStateOf(
            PermissionHelper.checkNotificationPermissionStatus(context, notificationPermissionAsked)
        )
    }

    // Refresh permission status if user returns from Android Settings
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

    val finishAction = if (isReplay) onExitReplay else onCompleteOnboarding

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top progress header with Back and Skip controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
                ) {
                    if (currentStep > 1) {
                        SignalIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Previous step",
                            onClick = { currentStep -= 1 }
                        )
                    } else if (isReplay) {
                        SignalIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close guide",
                            onClick = onExitReplay
                        )
                    }
                    Text(
                        text = "Step $currentStep of $TOTAL_ONBOARDING_STEPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted
                    )
                }

                if (currentStep < TOTAL_ONBOARDING_STEPS) {
                    TextButton(onClick = finishAction) {
                        Text(
                            text = if (isReplay) "Close" else "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            SignalStepProgressBar(
                currentStep = currentStep,
                totalSteps = TOTAL_ONBOARDING_STEPS
            )
        }

        // Animated step content
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            label = "OnboardingStepContent",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { step ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.md),
                verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)
            ) {
                when (step) {
                    1 -> WelcomeStepContent()
                    2 -> ProblemStepContent()
                    3 -> ProtectionStepContent()
                    4 -> PrivacyFirstStepContent(
                        notificationStatus = notificationStatus,
                        onRequestNotificationsClick = { showNotificationRationaleDialog = true },
                        onOpenSettingsClick = { PermissionHelper.openAppNotificationSettings(context) }
                    )
                    5 -> GetStartedStepContent(isReplay = isReplay)
                }
            }
        }

        // Anchored primary action footer
        SignalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.md),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
        ) {
            if (currentStep < TOTAL_ONBOARDING_STEPS) {
                SignalPrimaryButton(
                    text = "Continue",
                    onClick = { currentStep += 1 },
                    leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                SignalPrimaryButton(
                    text = if (isReplay) "Return to VoiceTrust AI" else "Enter VoiceTrust AI",
                    onClick = finishAction,
                    leadingIcon = Icons.Rounded.Shield,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showNotificationRationaleDialog) {
        SignalAlertDialog(
            title = "Why Allow Notifications?",
            message = "Notifications let VoiceTrust AI show an immediate warning if a verified voice check detects high synthetic-voice risk. We will not send marketing messages.",
            confirmText = "Continue to Android Prompt",
            dismissText = "Not Now",
            onConfirm = {
                showNotificationRationaleDialog = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = {
                showNotificationRationaleDialog = false
            },
            icon = Icons.Rounded.NotificationsActive
        )
    }
}

@Composable
private fun WelcomeStepContent() {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    SignalAccentCard(accentColor = colors.purple) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)
        ) {
            SignalCore(size = 104.dp)
            Text(
                text = "DARK SIGNAL — VOICE SECURITY",
                style = MaterialTheme.typography.labelMedium,
                color = colors.purpleOnContainer
            )
            Text(
                text = "VoiceTrust AI",
                style = MaterialTheme.typography.displaySmall,
                color = colors.textPrimary
            )
            Text(
                text = "Don't Trust Every Voice. Verify It.",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
        }
    }

    SignalCard {
        SignalSectionHeader(
            title = "Personal Voice Security",
            supportingText = "VoiceTrust AI helps you spot AI-generated voices and voice-cloning scams before you send money or share codes."
        )
    }
}

@Composable
private fun ProblemStepContent() {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text(
            text = "The Problem",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary
        )
        Text(
            text = "Short audio clips from social media or voicemail can now be cloned in seconds.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary
        )
    }

    SignalCard {
        SignalSectionHeader(
            title = "01. Familiar Voices Can Be Cloned",
            supportingText = "Scammers imitate family members, managers, or bank staff with realistic tone and emotion."
        )
    }

    SignalCard {
        SignalSectionHeader(
            title = "02. Urgency Creates Pressure",
            supportingText = "Fraud calls push for fast transfers, gift cards, or one-time passcodes before you pause."
        )
    }

    SignalCard {
        SignalSectionHeader(
            title = "03. Human Ears Alone Can Miss It",
            supportingText = "Synthetic speech often sounds convincing on phone audio. Verification adds a calm second check."
        )
    }
}

@Composable
private fun ProtectionStepContent() {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text(
            text = "Your Protection",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary
        )
        Text(
            text = "Simple tools designed for fast verification and clear warnings.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary
        )
    }

    SignalAccentCard(accentColor = colors.purple) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
            ) {
                Text(
                    text = "Voice Lab & Warnings",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Every check pairs clear labels and icons so risk is easy to read.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
            ProtectionRing(
                coverageFraction = 0.75f,
                statusTitle = "4 Pillars",
                statusSubtitle = "Voice Shield",
                ringSize = 104.dp
            )
        }
        Spacer(modifier = Modifier.height(tokens.spacing.md))
        ThreatMeter(tier = RiskAssessmentTier.ELEVATED, confidencePercent = null)
    }

    SignalCard {
        SignalSectionHeader(title = "Included in VoiceTrust AI")
        Spacer(modifier = Modifier.height(tokens.spacing.xs))
        SignalDivider()
        SignalKeyValueRow(label = "Audio Analysis", value = "Voice Lab inspection")
        SignalDivider()
        SignalKeyValueRow(label = "Suspicious Warnings", value = "Clear risk tiers")
        SignalDivider()
        SignalKeyValueRow(label = "Scan History", value = "Local verification log")
        SignalDivider()
        SignalKeyValueRow(label = "Safety Guidance", value = "Step-by-step defense")
    }
}

@Composable
private fun PrivacyFirstStepContent(
    notificationStatus: NotificationPermissionStatus,
    onRequestNotificationsClick: () -> Unit,
    onOpenSettingsClick: () -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text(
            text = "Privacy First",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary
        )
        Text(
            text = "We only ask for permissions when a feature genuinely needs them.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary
        )
    }

    SignalCard {
        SignalSectionHeader(
            title = "How Your Data Is Handled Today",
            supportingText = "Transparent facts backed by this app's actual implementation."
        )
        Spacer(modifier = Modifier.height(tokens.spacing.xs))
        SignalDivider()
        SignalKeyValueRow(label = "Audio Processed", value = "None during onboarding")
        SignalDivider()
        SignalKeyValueRow(label = "Where It Runs", value = "On-device first · No cloud upload")
        SignalDivider()
        SignalKeyValueRow(label = "Phone State", value = "Optional on Home · No call audio")
        SignalDivider()
        SignalKeyValueRow(label = "Not Requested", value = "Contacts, Call Logs, Accessibility")
    }

    SignalCard {
        SignalSectionHeader(
            title = "Suspicious-Voice Alert Notifications",
            supportingText = "Optional. Used strictly to surface high-risk voice warnings—never ads."
        )
        Spacer(modifier = Modifier.height(tokens.spacing.sm))

        when (notificationStatus) {
            NotificationPermissionStatus.NOT_REQUIRED_BY_OS -> {
                SignalStatusIndicator(
                    label = "Allowed by Android (< API 33)",
                    tone = SignalStatusTone.SAFE,
                    icon = Icons.Rounded.CheckCircle
                )
            }
            NotificationPermissionStatus.GRANTED -> {
                SignalStatusIndicator(
                    label = "Notifications Allowed",
                    tone = SignalStatusTone.SAFE,
                    icon = Icons.Rounded.CheckCircle
                )
            }
            NotificationPermissionStatus.NOT_REQUESTED -> {
                SignalSecondaryButton(
                    text = "Allow Alert Notifications",
                    onClick = onRequestNotificationsClick,
                    leadingIcon = Icons.Rounded.NotificationsActive,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            NotificationPermissionStatus.DENIED -> {
                Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                    SignalStatusIndicator(
                        label = "Notifications Off",
                        tone = SignalStatusTone.WARNING,
                        icon = Icons.Rounded.NotificationsOff
                    )
                    Text(
                        text = "Instant notification alerts are unavailable while disabled. You can still use VoiceTrust AI and turn alerts on anytime in Android settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    SignalGhostButton(
                        text = "Open Android Settings",
                        onClick = onOpenSettingsClick,
                        leadingIcon = Icons.Rounded.Settings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun GetStartedStepContent(isReplay: Boolean) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    SignalAccentCard(accentColor = colors.purple) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)
        ) {
            SignalCore(size = 96.dp)
            Text(
                text = if (isReplay) "Guide Complete" else "You're Ready to Verify",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Microphone access is not requested now—it will only be asked when you choose to record audio in Voice Lab.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        }
    }

    SignalCard {
        SignalSectionHeader(
            title = "Revisit Anytime",
            supportingText = "You can review privacy guarantees, permission explanations, or replay this guide anytime from the Privacy Center or Settings in the top bar."
        )
    }
}
