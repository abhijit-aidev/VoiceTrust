package com.voicetrust.ai.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.theme.DarkSignalPalette
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

@Composable
fun SignalPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val containerColor = if (colors.isDark) DarkSignalPalette.OffWhite else DarkSignalPalette.DeepBlack
    val contentColor = if (colors.isDark) DarkSignalPalette.DeepBlack else DarkSignalPalette.OffWhite

    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = tokens.dimensions.minTouchTarget),
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(tokens.radius.md),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = colors.surfaceContainer,
            disabledContentColor = colors.textMuted
        )
    ) {
        ButtonLabelContent(
            text = text,
            isLoading = isLoading,
            leadingIcon = leadingIcon,
            indicatorColor = contentColor
        )
    }
}

@Composable
fun SignalSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = tokens.dimensions.minTouchTarget),
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(tokens.radius.md),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.purple,
            contentColor = DarkSignalPalette.OffWhite,
            disabledContainerColor = colors.purpleContainer,
            disabledContentColor = colors.textMuted
        )
    ) {
        ButtonLabelContent(
            text = text,
            isLoading = isLoading,
            leadingIcon = leadingIcon,
            indicatorColor = DarkSignalPalette.OffWhite
        )
    }
}

@Composable
fun SignalDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = tokens.dimensions.minTouchTarget),
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(tokens.radius.md),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.crimson,
            contentColor = DarkSignalPalette.OffWhite,
            disabledContainerColor = colors.crimsonContainer,
            disabledContentColor = colors.textMuted
        )
    ) {
        ButtonLabelContent(
            text = text,
            isLoading = isLoading,
            leadingIcon = leadingIcon,
            indicatorColor = DarkSignalPalette.OffWhite
        )
    }
}

@Composable
fun SignalGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = tokens.dimensions.minTouchTarget),
        enabled = enabled,
        shape = RoundedCornerShape(tokens.radius.md),
        border = BorderStroke(tokens.dimensions.hairlineStroke, colors.hairlineBorder),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = colors.textPrimary,
            disabledContentColor = colors.textMuted
        )
    ) {
        ButtonLabelContent(
            text = text,
            isLoading = false,
            leadingIcon = leadingIcon,
            indicatorColor = colors.textPrimary
        )
    }
}

@Composable
fun SignalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = VoiceTrustThemeTokens.colors.textPrimary,
    enabled: Boolean = true
) {
    val tokens = VoiceTrustThemeTokens.tokens
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(
            minWidth = tokens.dimensions.minTouchTarget,
            minHeight = tokens.dimensions.minTouchTarget
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else VoiceTrustThemeTokens.colors.textMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun ButtonLabelContent(
    text: String,
    isLoading: Boolean,
    leadingIcon: ImageVector?,
    indicatorColor: Color
) {
    if (isLoading) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = indicatorColor
        )
        Spacer(modifier = Modifier.width(10.dp))
    } else if (leadingIcon != null) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
