package com.voicetrust.ai.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * DARK SIGNAL — VOICE SECURITY core brand palette.
 * Exact brand tokens:
 * - Crimson Red: #A30D32 (high-risk states and important warnings)
 * - Royal Purple: #6425A5 (secondary actions and selected accents)
 * - Off-White: #F5F0E8 (dark-mode readable text & light-mode warm canvas)
 * - Deep Black: #101014 (dark-mode primary canvas & light-mode crisp ink)
 */
object DarkSignalPalette {
    val DeepBlack = Color(0xFF101014)
    val OffWhite = Color(0xFFF5F0E8)
    val CrimsonRed = Color(0xFFA30D32)
    val RoyalPurple = Color(0xFF6425A5)

    // Dark-mode structural surfaces
    val DarkSurfaceElevated = Color(0xFF17171E)
    val DarkSurfaceContainer = Color(0xFF1F1F28)
    val DarkSurfaceContainerHigh = Color(0xFF272733)
    val DarkBorder = Color(0xFF2D2D3A)
    val DarkTextSecondary = Color(0xFFBCB6AD)
    val DarkTextMuted = Color(0xFF85807A)
    val DarkCrimsonContainer = Color(0xFF310E18)
    val DarkCrimsonSoftText = Color(0xFFFF7A96)
    val DarkPurpleContainer = Color(0xFF241438)
    val DarkPurpleSoftText = Color(0xFFC59EFF)
    val DarkSafe = Color(0xFF2EA37E)
    val DarkSafeContainer = Color(0xFF102A22)
    val DarkWarning = Color(0xFFD99B38)
    val DarkWarningContainer = Color(0xFF2E2210)

    // Light-mode crafted surfaces (not a naive inversion)
    val LightSurfaceElevated = Color(0xFFFFFFFF)
    val LightSurfaceContainer = Color(0xFFEBE5DB)
    val LightSurfaceContainerHigh = Color(0xFFE2DBD0)
    val LightBorder = Color(0xFFD6CEC2)
    val LightTextSecondary = Color(0xFF45444D)
    val LightTextMuted = Color(0xFF686671)
    val LightCrimsonContainer = Color(0xFFFBEAED)
    val LightCrimsonText = Color(0xFF8C092A)
    val LightPurpleContainer = Color(0xFFF0E8FA)
    val LightPurpleText = Color(0xFF531D8C)
    val LightSafe = Color(0xFF166B52)
    val LightSafeContainer = Color(0xFFE5F4EE)
    val LightWarning = Color(0xFF945E0B)
    val LightWarningContainer = Color(0xFFFAF0DE)
}

/**
 * Semantic color tokens extending Material 3 ColorScheme for both Dark and Light themes.
 */
@Immutable
data class DarkSignalExtendedColors(
    val isDark: Boolean,
    val canvas: Color,
    val surfaceElevated: Color,
    val surfaceContainer: Color,
    val hairlineBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val crimson: Color,
    val crimsonContainer: Color,
    val crimsonOnContainer: Color,
    val purple: Color,
    val purpleContainer: Color,
    val purpleOnContainer: Color,
    val safe: Color,
    val safeContainer: Color,
    val warning: Color,
    val warningContainer: Color
)

val DarkSignalDarkExtendedColors = DarkSignalExtendedColors(
    isDark = true,
    canvas = DarkSignalPalette.DeepBlack,
    surfaceElevated = DarkSignalPalette.DarkSurfaceElevated,
    surfaceContainer = DarkSignalPalette.DarkSurfaceContainer,
    hairlineBorder = DarkSignalPalette.DarkBorder,
    textPrimary = DarkSignalPalette.OffWhite,
    textSecondary = DarkSignalPalette.DarkTextSecondary,
    textMuted = DarkSignalPalette.DarkTextMuted,
    crimson = DarkSignalPalette.CrimsonRed,
    crimsonContainer = DarkSignalPalette.DarkCrimsonContainer,
    crimsonOnContainer = DarkSignalPalette.DarkCrimsonSoftText,
    purple = DarkSignalPalette.RoyalPurple,
    purpleContainer = DarkSignalPalette.DarkPurpleContainer,
    purpleOnContainer = DarkSignalPalette.DarkPurpleSoftText,
    safe = DarkSignalPalette.DarkSafe,
    safeContainer = DarkSignalPalette.DarkSafeContainer,
    warning = DarkSignalPalette.DarkWarning,
    warningContainer = DarkSignalPalette.DarkWarningContainer
)

val DarkSignalLightExtendedColors = DarkSignalExtendedColors(
    isDark = false,
    canvas = DarkSignalPalette.OffWhite,
    surfaceElevated = DarkSignalPalette.LightSurfaceElevated,
    surfaceContainer = DarkSignalPalette.LightSurfaceContainer,
    hairlineBorder = DarkSignalPalette.LightBorder,
    textPrimary = DarkSignalPalette.DeepBlack,
    textSecondary = DarkSignalPalette.LightTextSecondary,
    textMuted = DarkSignalPalette.LightTextMuted,
    crimson = DarkSignalPalette.CrimsonRed,
    crimsonContainer = DarkSignalPalette.LightCrimsonContainer,
    crimsonOnContainer = DarkSignalPalette.LightCrimsonText,
    purple = DarkSignalPalette.RoyalPurple,
    purpleContainer = DarkSignalPalette.LightPurpleContainer,
    purpleOnContainer = DarkSignalPalette.LightPurpleText,
    safe = DarkSignalPalette.LightSafe,
    safeContainer = DarkSignalPalette.LightSafeContainer,
    warning = DarkSignalPalette.LightWarning,
    warningContainer = DarkSignalPalette.LightWarningContainer
)

val LocalDarkSignalColors = staticCompositionLocalOf { DarkSignalDarkExtendedColors }

val DarkSignalColorScheme = darkColorScheme(
    primary = DarkSignalPalette.RoyalPurple,
    onPrimary = DarkSignalPalette.OffWhite,
    primaryContainer = DarkSignalPalette.DarkPurpleContainer,
    onPrimaryContainer = DarkSignalPalette.OffWhite,

    secondary = DarkSignalPalette.RoyalPurple,
    onSecondary = DarkSignalPalette.OffWhite,
    secondaryContainer = DarkSignalPalette.DarkPurpleContainer,
    onSecondaryContainer = DarkSignalPalette.DarkPurpleSoftText,

    tertiary = DarkSignalPalette.DarkSafe,
    onTertiary = DarkSignalPalette.DeepBlack,

    background = DarkSignalPalette.DeepBlack,
    onBackground = DarkSignalPalette.OffWhite,

    surface = DarkSignalPalette.DeepBlack,
    onSurface = DarkSignalPalette.OffWhite,
    surfaceVariant = DarkSignalPalette.DarkSurfaceElevated,
    onSurfaceVariant = DarkSignalPalette.DarkTextSecondary,
    surfaceContainerLowest = DarkSignalPalette.DeepBlack,
    surfaceContainerLow = DarkSignalPalette.DarkSurfaceElevated,
    surfaceContainer = DarkSignalPalette.DarkSurfaceContainer,
    surfaceContainerHigh = DarkSignalPalette.DarkSurfaceContainerHigh,

    outline = DarkSignalPalette.DarkBorder,
    outlineVariant = Color(0xFF23232E),
    error = DarkSignalPalette.CrimsonRed,
    onError = DarkSignalPalette.OffWhite,
    errorContainer = DarkSignalPalette.DarkCrimsonContainer,
    onErrorContainer = DarkSignalPalette.DarkCrimsonSoftText
)

val LightSignalColorScheme = lightColorScheme(
    primary = DarkSignalPalette.RoyalPurple,
    onPrimary = DarkSignalPalette.OffWhite,
    primaryContainer = DarkSignalPalette.LightPurpleContainer,
    onPrimaryContainer = DarkSignalPalette.LightPurpleText,

    secondary = DarkSignalPalette.RoyalPurple,
    onSecondary = DarkSignalPalette.OffWhite,
    secondaryContainer = DarkSignalPalette.LightPurpleContainer,
    onSecondaryContainer = DarkSignalPalette.LightPurpleText,

    tertiary = DarkSignalPalette.LightSafe,
    onTertiary = DarkSignalPalette.OffWhite,

    background = DarkSignalPalette.OffWhite,
    onBackground = DarkSignalPalette.DeepBlack,

    surface = DarkSignalPalette.OffWhite,
    onSurface = DarkSignalPalette.DeepBlack,
    surfaceVariant = DarkSignalPalette.LightSurfaceElevated,
    onSurfaceVariant = DarkSignalPalette.LightTextSecondary,
    surfaceContainerLowest = DarkSignalPalette.LightSurfaceElevated,
    surfaceContainerLow = DarkSignalPalette.OffWhite,
    surfaceContainer = DarkSignalPalette.LightSurfaceContainer,
    surfaceContainerHigh = DarkSignalPalette.LightSurfaceContainerHigh,

    outline = DarkSignalPalette.LightBorder,
    outlineVariant = Color(0xFFE3DCD1),
    error = DarkSignalPalette.CrimsonRed,
    onError = DarkSignalPalette.OffWhite,
    errorContainer = DarkSignalPalette.LightCrimsonContainer,
    onErrorContainer = DarkSignalPalette.LightCrimsonText
)
