package com.voicetrust.ai.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class DarkSignalSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp
)

@Immutable
data class DarkSignalRadius(
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp
)

@Immutable
data class DarkSignalDimensions(
    val minTouchTarget: Dp = 48.dp,
    val hairlineStroke: Dp = 1.dp,
    val topBarHeight: Dp = 64.dp,
    val bottomBarHeight: Dp = 72.dp
)

@Immutable
data class DarkSignalTokens(
    val spacing: DarkSignalSpacing = DarkSignalSpacing(),
    val radius: DarkSignalRadius = DarkSignalRadius(),
    val dimensions: DarkSignalDimensions = DarkSignalDimensions()
)

val LocalDarkSignalTokens = staticCompositionLocalOf { DarkSignalTokens() }
