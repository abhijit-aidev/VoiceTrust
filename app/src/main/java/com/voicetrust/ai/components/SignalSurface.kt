package com.voicetrust.ai.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

@Composable
fun SignalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = VoiceTrustThemeTokens.colors.surfaceElevated,
    borderColor: Color = VoiceTrustThemeTokens.colors.hairlineBorder,
    contentPadding: Dp = VoiceTrustThemeTokens.tokens.spacing.md,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.radius.lg),
        color = containerColor,
        border = BorderStroke(tokens.dimensions.hairlineStroke, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Restrained gradient-tinted card used strictly for high-clarity primary
 * focal panels such as Signal Core and Protection Ring headers.
 */
@Composable
fun SignalAccentCard(
    modifier: Modifier = Modifier,
    accentColor: Color = VoiceTrustThemeTokens.colors.purple,
    contentPadding: Dp = VoiceTrustThemeTokens.tokens.spacing.lg,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val tintAlpha = if (colors.isDark) 0.14f else 0.07f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.radius.xl),
        color = colors.surfaceElevated,
        border = BorderStroke(tokens.dimensions.hairlineStroke, accentColor.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = tintAlpha),
                            colors.surfaceElevated
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun SignalDivider(
    modifier: Modifier = Modifier,
    color: Color = VoiceTrustThemeTokens.colors.hairlineBorder
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = VoiceTrustThemeTokens.tokens.dimensions.hairlineStroke,
        color = color
    )
}
