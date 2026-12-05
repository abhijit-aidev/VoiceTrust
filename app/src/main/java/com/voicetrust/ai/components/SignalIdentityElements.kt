package com.voicetrust.ai.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import kotlin.math.cos
import kotlin.math.sin

enum class VoicePulseMode {
    STANDBY,
    LISTENING,
    ANALYZING,
    ALERT
}

/**
 * Signal Core: Concentric precision acoustic-security emblem with radial tick marks.
 */
@Composable
fun SignalCore(
    isHighRisk: Boolean = false,
    size: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val colors = VoiceTrustThemeTokens.colors
    val primaryAccent = if (isHighRisk) colors.crimson else colors.purple
    val ringMuted = colors.hairlineBorder

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = if (isHighRisk) "Signal Core: High Risk Alert" else "Signal Core: Armed"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val radius = this.size.minDimension / 2f
            val center = Offset(radius, radius)

            // Outer calibrated tick ring
            val tickCount = 24
            for (index in 0 until tickCount) {
                val angleRad = Math.toRadians((index * (360.0 / tickCount)) - 90.0)
                val innerR = radius * if (index % 3 == 0) 0.80f else 0.86f
                val outerR = radius * 0.96f
                val start = Offset(
                    x = center.x + (innerR * cos(angleRad)).toFloat(),
                    y = center.y + (innerR * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (outerR * cos(angleRad)).toFloat(),
                    y = center.y + (outerR * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (index % 3 == 0) primaryAccent else ringMuted,
                    start = start,
                    end = end,
                    strokeWidth = if (index % 3 == 0) 2.2f else 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // Inner precision core rings
            drawCircle(
                color = primaryAccent.copy(alpha = 0.35f),
                radius = radius * 0.66f,
                center = center,
                style = Stroke(width = 2.5f)
            )
            drawCircle(
                color = primaryAccent.copy(alpha = 0.14f),
                radius = radius * 0.52f,
                center = center
            )
        }

        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = primaryAccent,
            modifier = Modifier.size(size * 0.32f)
        )
    }
}

/**
 * Voice Pulse: Multi-bar acoustic amplitude strip reflecting current capture/analysis mode.
 */
@Composable
fun VoicePulse(
    mode: VoicePulseMode = VoicePulseMode.STANDBY,
    amplitudes: List<Float> = listOf(0.22f, 0.36f, 0.52f, 0.74f, 0.90f, 0.62f, 0.84f, 0.48f, 0.34f, 0.24f),
    modifier: Modifier = Modifier
) {
    val colors = VoiceTrustThemeTokens.colors
    val barColor = when (mode) {
        VoicePulseMode.STANDBY -> colors.hairlineBorder
        VoicePulseMode.LISTENING -> colors.purple
        VoicePulseMode.ANALYZING -> colors.purpleOnContainer
        VoicePulseMode.ALERT -> colors.crimson
    }
    val modeLabel = when (mode) {
        VoicePulseMode.STANDBY -> "Standby · Ready for Audio Input"
        VoicePulseMode.LISTENING -> "Listening · Capturing Voice"
        VoicePulseMode.ANALYZING -> "Analyzing · Acoustic Verification"
        VoicePulseMode.ALERT -> "Alert · Synthetic Anomalies Flagged"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Voice Pulse: $modeLabel" },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            val count = amplitudes.size.coerceAtLeast(1)
            val gap = 8.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4.dp.toPx())

            amplitudes.forEachIndexed { index, rawLevel ->
                val clamped = if (mode == VoicePulseMode.STANDBY) {
                    (rawLevel * 0.35f).coerceIn(0.14f, 0.4f)
                } else {
                    rawLevel.coerceIn(0.15f, 1f)
                }
                val barHeight = size.height * clamped
                val left = index * (barWidth + gap)
                val top = (size.height - barHeight) / 2f

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        Text(
            text = modeLabel,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted
        )
    }
}

/**
 * Threat Meter: Calibrated 4-segment voice risk meter paired with explicit text and icon label.
 */
@Composable
fun ThreatMeter(
    tier: RiskAssessmentTier,
    confidencePercent: Int? = null,
    modifier: Modifier = Modifier
) {
    val colors = VoiceTrustThemeTokens.colors
    val activeSegments = when (tier) {
        RiskAssessmentTier.UNVERIFIED -> 0
        RiskAssessmentTier.INCONCLUSIVE -> 2
        RiskAssessmentTier.LOW -> 1
        RiskAssessmentTier.ELEVATED -> 3
        RiskAssessmentTier.HIGH -> 4
    }
    val activeColor = when (tier) {
        RiskAssessmentTier.UNVERIFIED -> colors.hairlineBorder
        RiskAssessmentTier.INCONCLUSIVE -> colors.purple
        RiskAssessmentTier.LOW -> colors.safe
        RiskAssessmentTier.ELEVATED -> colors.warning
        RiskAssessmentTier.HIGH -> colors.crimson
    }
    val readoutText = confidencePercent?.let { "${it.coerceIn(0, 100)} / 100" } ?: "—"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SignalRiskLabel(tier = tier)
            Text(
                text = "Model Score: $readoutText",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val segments = 4
            val gap = 6.dp.toPx()
            val segWidth = (size.width - gap * (segments - 1)) / segments

            for (i in 0 until segments) {
                val filled = i < activeSegments
                drawRoundRect(
                    color = if (filled) activeColor else colors.surfaceContainer,
                    topLeft = Offset(i * (segWidth + gap), 0f),
                    size = Size(segWidth, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
    }
}

/**
 * Protection Ring: Circular sweep arc showing active protection coverage with readable status text.
 */
@Composable
fun ProtectionRing(
    coverageFraction: Float,
    statusTitle: String,
    statusSubtitle: String,
    isWarning: Boolean = false,
    ringSize: Dp = 124.dp,
    modifier: Modifier = Modifier
) {
    val colors = VoiceTrustThemeTokens.colors
    val animatedSweep by androidx.compose.animation.core.animateFloatAsState(
        targetValue = coverageFraction.coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 450),
        label = "ProtectionRingSweep"
    )
    val arcColor = if (isWarning) colors.crimson else colors.purple

    Box(
        modifier = modifier
            .size(ringSize)
            .semantics { contentDescription = "Protection Ring: $statusTitle, $statusSubtitle" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(ringSize)) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)

            drawArc(
                color = colors.surfaceContainer,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedSweep > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = statusTitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = statusSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}
