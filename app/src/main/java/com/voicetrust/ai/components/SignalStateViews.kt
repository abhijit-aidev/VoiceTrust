package com.voicetrust.ai.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

@Composable
fun SignalLoadingState(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    SignalCard(modifier = modifier, contentPadding = tokens.spacing.lg) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
        ) {
            CircularProgressIndicator(
                color = colors.purple,
                trackColor = colors.surfaceContainer,
                strokeWidth = 3.dp,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SignalEmptyState(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    SignalFeedbackStateCard(
        title = title,
        supportingText = supportingText,
        icon = icon,
        accentColor = VoiceTrustThemeTokens.colors.textSecondary,
        actionLabel = actionLabel,
        onAction = onAction,
        isHighRiskAction = false,
        modifier = modifier
    )
}

@Composable
fun SignalErrorState(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    actionLabel: String = "Try Again",
    onRetry: (() -> Unit)? = null
) {
    SignalFeedbackStateCard(
        title = title,
        supportingText = supportingText,
        icon = Icons.Rounded.ErrorOutline,
        accentColor = VoiceTrustThemeTokens.colors.crimsonOnContainer,
        actionLabel = actionLabel,
        onAction = onRetry,
        isHighRiskAction = true,
        modifier = modifier
    )
}

@Composable
fun SignalSuccessState(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    SignalFeedbackStateCard(
        title = title,
        supportingText = supportingText,
        icon = Icons.Rounded.CheckCircleOutline,
        accentColor = VoiceTrustThemeTokens.colors.safe,
        actionLabel = actionLabel,
        onAction = onAction,
        isHighRiskAction = false,
        modifier = modifier
    )
}

@Composable
fun SignalPermissionDeniedState(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    actionLabel: String = "Grant Permission",
    onGrantPermission: (() -> Unit)? = null
) {
    SignalFeedbackStateCard(
        title = title,
        supportingText = supportingText,
        icon = Icons.Rounded.MicOff,
        accentColor = VoiceTrustThemeTokens.colors.crimsonOnContainer,
        actionLabel = actionLabel,
        onAction = onGrantPermission,
        isHighRiskAction = true,
        modifier = modifier
    )
}

@Composable
private fun SignalFeedbackStateCard(
    title: String,
    supportingText: String,
    icon: ImageVector,
    accentColor: Color,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    isHighRiskAction: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    SignalCard(modifier = modifier, contentPadding = tokens.spacing.lg) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(tokens.spacing.xs))
                if (isHighRiskAction) {
                    SignalDangerButton(text = actionLabel, onClick = onAction)
                } else {
                    SignalSecondaryButton(text = actionLabel, onClick = onAction)
                }
            }
        }
    }
}
