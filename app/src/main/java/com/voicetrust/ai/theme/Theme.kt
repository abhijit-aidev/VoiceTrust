package com.voicetrust.ai.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

private val DarkSignalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object VoiceTrustThemeTokens {
    val tokens: DarkSignalTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalDarkSignalTokens.current

    val colors: DarkSignalExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDarkSignalColors.current
}

@Composable
fun VoiceTrustTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    tokens: DarkSignalTokens = DarkSignalTokens(),
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) DarkSignalColorScheme else LightSignalColorScheme
    val extendedColors = if (useDarkTheme) DarkSignalDarkExtendedColors else DarkSignalLightExtendedColors

    CompositionLocalProvider(
        LocalDarkSignalTokens provides tokens,
        LocalDarkSignalColors provides extendedColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DarkSignalTypography,
            shapes = DarkSignalShapes,
            content = content
        )
    }
}
