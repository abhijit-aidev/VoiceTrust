package com.voicetrust.ai.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.voicetrust.ai.components.SignalBottomBar
import com.voicetrust.ai.components.SignalIconButton
import com.voicetrust.ai.components.SignalTopBar
import com.voicetrust.ai.navigation.AnalysisRoutes
import com.voicetrust.ai.navigation.OnboardingRoutes
import com.voicetrust.ai.navigation.TopBarDestination
import com.voicetrust.ai.navigation.VoiceTrustDestination
import com.voicetrust.ai.navigation.VoiceTrustNavHost
import com.voicetrust.ai.navigation.navigateToTopLevel
import com.voicetrust.ai.navigation.navigateToUtility
import com.voicetrust.ai.data.audio.AudioPreviewPlayer
import com.voicetrust.ai.repository.VoiceTrustRepository
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

@Composable
fun VoiceTrustAppRoot(
    viewModel: VoiceTrustAppViewModel,
    repository: VoiceTrustRepository,
    createAudioPreviewPlayer: () -> AudioPreviewPlayer,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = VoiceTrustThemeTokens.colors
    val lifecycleOwner = LocalLifecycleOwner.current

    // Lifecycle-aware call-state monitor registration:
    // - Syncs on ON_START / ON_RESUME (handles permission revocation/grant & restart recovery)
    // - Unregisters cleanly on ON_STOP to avoid unnecessary battery usage
    DisposableEffect(
        lifecycleOwner,
        uiState.isPreferencesLoaded,
        uiState.callStateDetectionEnabled,
        uiState.phoneStatePermissionAsked
    ) {
        if (
            uiState.isPreferencesLoaded &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        ) {
            viewModel.onLifecycleStartOrResume()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START,
                Lifecycle.Event.ON_RESUME -> viewModel.onLifecycleStartOrResume()
                Lifecycle.Event.ON_STOP -> viewModel.onLifecycleStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Wait for initial DataStore read so returning users never flash onboarding
    if (!uiState.isPreferencesLoaded) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.canvas)
        )
        return
    }

    val startRoute = remember(uiState.isPreferencesLoaded) {
        if (uiState.onboardingCompleted) {
            VoiceTrustDestination.startDestination.route
        } else {
            OnboardingRoutes.FIRST_RUN
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: startRoute

    val isOnboarding = OnboardingRoutes.isOnboardingRoute(currentRoute)
    val isAnalysisResult = AnalysisRoutes.isResultRoute(currentRoute)
    val topLevelDestination = VoiceTrustDestination.fromRoute(currentRoute)
    val utilityDestination = TopBarDestination.fromRoute(currentRoute)

    LaunchedEffect(currentRoute) {
        viewModel.onRouteChanged(currentRoute)
    }

    // Deep-link handling for Android Quick Settings Tile taps and Notification actions
    LaunchedEffect(
        uiState.isPreferencesLoaded,
        uiState.onboardingCompleted,
        uiState.pendingExternalRoute
    ) {
        val targetRoute = uiState.pendingExternalRoute ?: return@LaunchedEffect
        if (!uiState.isPreferencesLoaded) return@LaunchedEffect

        if (uiState.onboardingCompleted) {
            val topDestination = VoiceTrustDestination.fromRoute(targetRoute)
            val utilityTarget = TopBarDestination.fromRoute(targetRoute)
            when {
                AnalysisRoutes.isResultRoute(targetRoute) -> {
                    navController.navigate(targetRoute) {
                        launchSingleTop = true
                    }
                }
                topDestination != null -> {
                    navController.navigateToTopLevel(topDestination)
                }
                utilityTarget != null -> {
                    navController.navigateToUtility(utilityTarget)
                }
            }
            viewModel.onExternalRouteConsumed()
        } else if (targetRoute == VoiceTrustDestination.HOME.route) {
            viewModel.onExternalRouteConsumed()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
        topBar = {
            if (!isOnboarding) {
                if (isAnalysisResult) {
                    SignalTopBar(
                        title = "Analysis Result",
                        subtitle = "VoiceTrust AI",
                        onNavigateBack = { navController.popBackStack() }
                    )
                } else if (utilityDestination != null) {
                    SignalTopBar(
                        title = utilityDestination.title,
                        subtitle = "VoiceTrust AI",
                        onNavigateBack = { navController.popBackStack() }
                    )
                } else {
                    val activeTab = topLevelDestination ?: VoiceTrustDestination.startDestination
                    val topBarSubtitle = if (activeTab == VoiceTrustDestination.HOME) {
                        uiState.topBarProtectionStatus
                    } else {
                        activeTab.title
                    }
                    SignalTopBar(
                        title = "VoiceTrust AI",
                        subtitle = topBarSubtitle,
                        actions = {
                            SignalIconButton(
                                icon = Icons.Outlined.AdminPanelSettings,
                                contentDescription = "Open Privacy Center",
                                onClick = { navController.navigateToUtility(TopBarDestination.PRIVACY_CENTER) }
                            )
                            SignalIconButton(
                                icon = Icons.Outlined.Settings,
                                contentDescription = "Open Settings",
                                onClick = { navController.navigateToUtility(TopBarDestination.SETTINGS) }
                            )
                        }
                    )
                }
            }
        },
        bottomBar = {
            if (!isOnboarding && topLevelDestination != null) {
                SignalBottomBar(
                    currentDestination = topLevelDestination,
                    onSelectDestination = { destination ->
                        if (destination != topLevelDestination) {
                            navController.navigateToTopLevel(destination)
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        VoiceTrustNavHost(
            navController = navController,
            startDestinationRoute = startRoute,
            appUiState = uiState,
            repository = repository,
            createAudioPreviewPlayer = createAudioPreviewPlayer,
            onSelectThemeMode = viewModel::onThemeModeSelected,
            onCompleteOnboarding = viewModel::onOnboardingCompleted,
            onNotificationPermissionPrompted = viewModel::onNotificationPermissionPrompted,
            onQuickTileAddedChanged = viewModel::onQuickTileAddedChanged,
            onDeleteAnalysisRecord = viewModel::deleteAnalysisRecord,
            onClearAnalysisHistory = viewModel::clearAnalysisHistory,
            onSaveFamilySafeWord = viewModel::saveFamilySafeWord,
            onRevealFamilySafeWord = viewModel::revealFamilySafeWord,
            onHideFamilySafeWord = viewModel::hideFamilySafeWord,
            onDisableFamilySafeWord = viewModel::disableFamilySafeWord,
            onDeleteAllLocalData = viewModel::deleteAllLocalData,
            onClearSafetyPrivacyFeedback = viewModel::clearSafetyAndPrivacyFeedback,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}
