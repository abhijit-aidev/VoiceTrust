package com.voicetrust.ai.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

enum class InAppAlertSeverity {
    INFO,
    SAFE,
    WARNING,
    HIGH_RISK
}

/**
 * Consistent DARK SIGNAL in-app alert banner communicating meaningful outcomes
 * calmly with distinct iconography, accessible contrast, and clear next actions.
 */
@Composable
fun SignalInAppAlertBanner(
    title: String,
    message: String,
    severity: InAppAlertSeverity,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    val (accentColor, containerColor, icon: ImageVector) = when (severity) {
        InAppAlertSeverity.HIGH_RISK -> Triple(
            colors.crimsonOnContainer,
            colors.crimsonContainer,
            Icons.Rounded.GppBad
        )
        InAppAlertSeverity.WARNING -> Triple(
            colors.warning,
            colors.warningContainer,
            Icons.Rounded.ReportProblem
        )
        InAppAlertSeverity.SAFE -> Triple(
            colors.safe,
            colors.safeContainer,
            Icons.Rounded.VerifiedUser
        )
        InAppAlertSeverity.INFO -> Triple(
            colors.purpleOnContainer,
            colors.purpleContainer,
            Icons.Rounded.Info
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "$title. $message" },
        shape = RoundedCornerShape(tokens.radius.lg),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(tokens.spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                if (onDismiss != null) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss alert",
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(tokens.spacing.sm))
                if (severity == InAppAlertSeverity.HIGH_RISK) {
                    SignalDangerButton(
                        text = actionLabel,
                        onClick = onAction,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    SignalSecondaryButton(
                        text = actionLabel,
                        onClick = onAction,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
