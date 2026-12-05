package com.voicetrust.ai.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

enum class SignalStatusTone {
    NEUTRAL,
    ACCENT,
    SAFE,
    WARNING,
    CRITICAL
}

/**
 * Accessible status indicator that pairs an explicit icon and label
 * so state is never communicated by color alone.
 */
@Composable
fun SignalStatusIndicator(
    label: String,
    tone: SignalStatusTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val colors = VoiceTrustThemeTokens.colors
    val (accent, container, defaultIcon) = when (tone) {
        SignalStatusTone.NEUTRAL -> Triple(colors.textSecondary, colors.surfaceContainer, Icons.Rounded.HelpOutline)
        SignalStatusTone.ACCENT -> Triple(colors.purpleOnContainer, colors.purpleContainer, Icons.Rounded.VerifiedUser)
        SignalStatusTone.SAFE -> Triple(colors.safe, colors.safeContainer, Icons.Rounded.CheckCircle)
        SignalStatusTone.WARNING -> Triple(colors.warning, colors.warningContainer, Icons.Rounded.ReportProblem)
        SignalStatusTone.CRITICAL -> Triple(colors.crimsonOnContainer, colors.crimsonContainer, Icons.Rounded.GppBad)
    }

    Surface(
        modifier = modifier.semantics { contentDescription = "Status: $label" },
        shape = RoundedCornerShape(8.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon ?: defaultIcon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
    }
}

/**
 * Semantic risk classification label pairing distinct iconography,
 * plain-language risk tier, and accessible contrast.
 */
@Composable
fun SignalRiskLabel(
    tier: RiskAssessmentTier,
    modifier: Modifier = Modifier
) {
    val (label, tone, icon) = when (tier) {
        RiskAssessmentTier.UNVERIFIED -> Triple(
            "Unverified",
            SignalStatusTone.NEUTRAL,
            Icons.Rounded.HelpOutline
        )
        RiskAssessmentTier.INCONCLUSIVE -> Triple(
            "Inconclusive · Verify Directly",
            SignalStatusTone.NEUTRAL,
            Icons.Rounded.HelpOutline
        )
        RiskAssessmentTier.LOW -> Triple(
            "Low Risk",
            SignalStatusTone.SAFE,
            Icons.Rounded.VerifiedUser
        )
        RiskAssessmentTier.ELEVATED -> Triple(
            "Suspicious · Verify Caller",
            SignalStatusTone.WARNING,
            Icons.Rounded.ReportProblem
        )
        RiskAssessmentTier.HIGH -> Triple(
            "High Risk · Synthetic Signal",
            SignalStatusTone.CRITICAL,
            Icons.Rounded.GppBad
        )
    }

    SignalStatusIndicator(
        label = label,
        tone = tone,
        icon = icon,
        modifier = modifier
    )
}
