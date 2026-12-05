package com.voicetrust.ai.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.navigation.VoiceTrustDestination
import com.voicetrust.ai.theme.DarkSignalPalette
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

@Composable
fun SignalBottomBar(
    currentDestination: VoiceTrustDestination,
    onSelectDestination: (VoiceTrustDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = VoiceTrustThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.canvas)
            .navigationBarsPadding()
    ) {
        SignalDivider()
        NavigationBar(
            containerColor = colors.canvas,
            contentColor = colors.textPrimary,
            tonalElevation = 0.dp
        ) {
            VoiceTrustDestination.entries.forEach { destination ->
                val isSelected = destination == currentDestination
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelectDestination(destination) },
                    alwaysShowLabel = true,
                    icon = {
                        Icon(
                            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = destination.label
                        )
                    },
                    label = {
                        Text(
                            text = destination.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = DarkSignalPalette.OffWhite,
                        selectedTextColor = colors.textPrimary,
                        indicatorColor = colors.purple,
                        unselectedIconColor = colors.textMuted,
                        unselectedTextColor = colors.textMuted
                    )
                )
            }
        }
    }
}
