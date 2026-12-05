package com.voicetrust.ai

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicetrust.ai.theme.ThemeMode
import com.voicetrust.ai.theme.VoiceTrustTheme
import com.voicetrust.ai.ui.app.VoiceTrustAppRoot
import com.voicetrust.ai.ui.app.VoiceTrustAppViewModel

class MainActivity : ComponentActivity() {

    private val appViewModel: VoiceTrustAppViewModel by viewModels {
        val container = (application as VoiceTrustApplication).container
        VoiceTrustAppViewModel.provideFactory(
            repository = container.voiceTrustRepository,
            dispatchers = container.dispatchers
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingRouteIntent(intent)

        setContent {
            val uiState by appViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (uiState.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(useDark) {
                val barStyle = if (useDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            VoiceTrustTheme(themeMode = uiState.themeMode) {
                val container = (application as VoiceTrustApplication).container
                VoiceTrustAppRoot(
                    viewModel = appViewModel,
                    repository = container.voiceTrustRepository,
                    createAudioPreviewPlayer = container::createAudioPreviewPlayer
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingRouteIntent(intent)
    }

    private fun handleIncomingRouteIntent(launchIntent: Intent?) {
        val requestedRoute = launchIntent?.getStringExtra(EXTRA_TARGET_ROUTE)
        if (!requestedRoute.isNullOrBlank()) {
            appViewModel.onExternalRouteRequested(requestedRoute)
            launchIntent.removeExtra(EXTRA_TARGET_ROUTE)
        }
    }

    companion object {
        const val EXTRA_TARGET_ROUTE = "com.voicetrust.ai.EXTRA_TARGET_ROUTE"
    }
}
