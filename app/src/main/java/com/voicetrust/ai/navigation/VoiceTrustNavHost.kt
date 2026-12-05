package com.voicetrust.ai.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.voicetrust.ai.data.audio.AudioPreviewPlayer
import com.voicetrust.ai.repository.VoiceTrustRepository
import com.voicetrust.ai.theme.ThemeMode
import com.voicetrust.ai.ui.app.VoiceTrustAppUiState
import com.voicetrust.ai.ui.history.HistoryScreen
import com.voicetrust.ai.ui.home.HomeDashboardScreen
import com.voicetrust.ai.ui.home.HomeViewModel
import com.voicetrust.ai.ui.onboarding.OnboardingScreen
import com.voicetrust.ai.ui.privacy.PrivacyCenterScreen
import com.voicetrust.ai.ui.result.AnalysisResultScreen
import com.voicetrust.ai.ui.safety.SafetyScreen
import com.voicetrust.ai.ui.screens.SettingsScreen
import com.voicetrust.ai.ui.voicelab.VoiceLabScreen
import com.voicetrust.ai.ui.voicelab.VoiceLabViewModel

private const val TRANSITION_DURATION_MS = 200

@Composable
fun VoiceTrustNavHost(
    navController: NavHostController,
    startDestinationRoute: String,
    appUiState: VoiceTrustAppUiState,
    repository: VoiceTrustRepository,
    createAudioPreviewPlayer: () -> AudioPreviewPlayer,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onCompleteOnboarding: () -> Unit,
    onNotificationPermissionPrompted: () -> Unit,
    onQuickTileAddedChanged: (Boolean) -> Unit,
    onDeleteAnalysisRecord: (String) -> Unit,
    onClearAnalysisHistory: () -> Unit,
    onSaveFamilySafeWord: (String) -> Unit,
    onRevealFamilySafeWord: () -> Unit,
    onHideFamilySafeWord: () -> Unit,
    onDisableFamilySafeWord: () -> Unit,
    onDeleteAllLocalData: () -> Unit,
    onClearSafetyPrivacyFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestinationRoute,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(TRANSITION_DURATION_MS)) },
        exitTransition = { fadeOut(animationSpec = tween(TRANSITION_DURATION_MS)) }
    ) {
        composable(route = OnboardingRoutes.FIRST_RUN) {
            OnboardingScreen(
                isReplay = false,
                notificationPermissionAsked = appUiState.notificationPermissionAsked,
                onNotificationPermissionPrompted = onNotificationPermissionPrompted,
                onCompleteOnboarding = {
                    onCompleteOnboarding()
                    navController.navigate(VoiceTrustDestination.HOME.route) {
                        popUpTo(OnboardingRoutes.FIRST_RUN) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onExitReplay = {
                    onCompleteOnboarding()
                    navController.navigate(VoiceTrustDestination.HOME.route) {
                        popUpTo(OnboardingRoutes.FIRST_RUN) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = OnboardingRoutes.REPLAY) {
            OnboardingScreen(
                isReplay = true,
                notificationPermissionAsked = appUiState.notificationPermissionAsked,
                onNotificationPermissionPrompted = onNotificationPermissionPrompted,
                onCompleteOnboarding = { navController.popBackStack() },
                onExitReplay = { navController.popBackStack() }
            )
        }

        composable(route = VoiceTrustDestination.HOME.route) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.provideFactory(repository)
            )
            val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()

            HomeDashboardScreen(
                uiState = homeUiState,
                onAnalyzeAudio = { navController.navigateToTopLevel(VoiceTrustDestination.VOICE_LAB) },
                onOpenHistory = { navController.navigateToTopLevel(VoiceTrustDestination.HISTORY) },
                onOpenSafety = { navController.navigateToTopLevel(VoiceTrustDestination.SAFETY) },
                onOpenAnalysisResult = { recordId ->
                    navController.navigate(AnalysisRoutes.resultRoute(recordId)) {
                        launchSingleTop = true
                    }
                },
                onNextSafetyTip = homeViewModel::onNextSafetyTip,
                onRetryRecentActivity = homeViewModel::onRetryRecentActivity,
                onEnableCallStateDetection = homeViewModel::onEnableCallStateDetection,
                onDisableCallStateDetection = homeViewModel::onDisableCallStateDetection,
                onPhoneStatePermissionResult = homeViewModel::onPhoneStatePermissionResult,
                onRetryCallMonitoring = homeViewModel::onRetryCallMonitoring
            )
        }

        composable(route = VoiceTrustDestination.VOICE_LAB.route) {
            val voiceLabViewModel: VoiceLabViewModel = viewModel(
                factory = VoiceLabViewModel.provideFactory(
                    repository = repository,
                    audioPreviewPlayerFactory = createAudioPreviewPlayer
                )
            )
            val voiceLabUiState by voiceLabViewModel.uiState.collectAsStateWithLifecycle()

            VoiceLabScreen(
                uiState = voiceLabUiState,
                onAudioDocumentPicked = voiceLabViewModel::onAudioDocumentPicked,
                onAudioPickerCancelled = voiceLabViewModel::onAudioPickerCancelled,
                onTogglePlayback = voiceLabViewModel::onTogglePlayback,
                onSeekPlayback = voiceLabViewModel::onSeekPlayback,
                onAnalyzeVoiceClicked = voiceLabViewModel::onAnalyzeVoiceClicked,
                onCancelAnalysisClicked = voiceLabViewModel::onCancelAnalysisClicked,
                onClearSelection = voiceLabViewModel::onClearSelection,
                onOpenAnalysisResult = { recordId ->
                    navController.navigate(AnalysisRoutes.resultRoute(recordId)) {
                        launchSingleTop = true
                    }
                },
                onOpenHistory = { navController.navigateToTopLevel(VoiceTrustDestination.HISTORY) }
            )
        }

        composable(route = VoiceTrustDestination.HISTORY.route) {
            HistoryScreen(
                historyResult = appUiState.analysisHistory,
                onOpenVoiceLab = { navController.navigateToTopLevel(VoiceTrustDestination.VOICE_LAB) },
                onOpenReport = { recordId ->
                    navController.navigate(AnalysisRoutes.resultRoute(recordId)) {
                        launchSingleTop = true
                    }
                },
                onDeleteRecord = onDeleteAnalysisRecord,
                onClearAllHistory = onClearAnalysisHistory
            )
        }

        composable(
            route = AnalysisRoutes.RESULT_PATTERN,
            arguments = listOf(
                navArgument(AnalysisRoutes.RECORD_ID_ARG) {
                    type = NavType.StringType
                }
            ),
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION_MS)
                ) + fadeIn(animationSpec = tween(TRANSITION_DURATION_MS))
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION_MS)
                ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS))
            }
        ) { backStackEntry ->
            val recordId = backStackEntry.arguments?.getString(AnalysisRoutes.RECORD_ID_ARG).orEmpty()
            val record by repository.observeAnalysisRecord(recordId)
                .collectAsStateWithLifecycle(initialValue = null)

            AnalysisResultScreen(
                record = record,
                onReturnToVoiceLab = { navController.navigateToTopLevel(VoiceTrustDestination.VOICE_LAB) },
                onOpenHistory = { navController.navigateToTopLevel(VoiceTrustDestination.HISTORY) },
                onDeleteRecord = { id ->
                    onDeleteAnalysisRecord(id)
                    navController.popBackStack()
                }
            )
        }

        composable(route = VoiceTrustDestination.SAFETY.route) {
            SafetyScreen(
                safeWordMetadata = appUiState.familySafeWordMetadata,
                revealedSafeWord = appUiState.safetyPrivacySession.revealedSafeWord,
                safeWordFeedback = appUiState.safetyPrivacySession.safeWordFeedback,
                safeWordError = appUiState.safetyPrivacySession.safeWordError,
                onSaveSafeWord = onSaveFamilySafeWord,
                onRevealSafeWord = onRevealFamilySafeWord,
                onHideSafeWord = onHideFamilySafeWord,
                onDisableSafeWord = onDisableFamilySafeWord,
                onClearSafeWordFeedback = onClearSafetyPrivacyFeedback
            )
        }

        composable(
            route = TopBarDestination.SETTINGS.route,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION_MS)
                ) + fadeIn(animationSpec = tween(TRANSITION_DURATION_MS))
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION_MS)
                ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS))
            }
        ) {
            SettingsScreen(
                currentThemeMode = appUiState.themeMode,
                quickTileAdded = appUiState.quickTileAdded,
                lastMaintenanceEpochMs = appUiState.lastMaintenanceEpochMs,
                notificationPermissionAsked = appUiState.notificationPermissionAsked,
                onSelectThemeMode = onSelectThemeMode,
                onQuickTileAddedChanged = onQuickTileAddedChanged,
                onReplayOnboarding = { navController.navigateToOnboardingReplay() },
                onOpenPrivacyCenter = { navController.navigateToUtility(TopBarDestination.PRIVACY_CENTER) }
            )
        }

        composable(
            route = TopBarDestination.PRIVACY_CENTER.route,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(TRANSITION_DURATION_MS)
                ) + fadeIn(animationSpec = tween(TRANSITION_DURATION_MS))
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(TRANSITION_DURATION_MS)
                ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS))
            }
        ) {
            PrivacyCenterScreen(
                notificationPermissionAsked = appUiState.notificationPermissionAsked,
                phoneStatePermissionAsked = appUiState.phoneStatePermissionAsked,
                callMonitoringStatus = appUiState.callMonitoringStatus,
                historyCount = appUiState.savedHistoryCount,
                safeWordMetadata = appUiState.familySafeWordMetadata,
                dataActionFeedback = appUiState.safetyPrivacySession.dataActionFeedback,
                dataActionError = appUiState.safetyPrivacySession.dataActionError,
                onNotificationPermissionPrompted = onNotificationPermissionPrompted,
                onDeleteAnalysisHistory = onClearAnalysisHistory,
                onDeleteSafeWord = onDisableFamilySafeWord,
                onDeleteAllLocalData = onDeleteAllLocalData,
                onClearDataFeedback = onClearSafetyPrivacyFeedback,
                onReplayOnboarding = { navController.navigateToOnboardingReplay() }
            )
        }
    }
}

fun NavHostController.navigateToTopLevel(destination: VoiceTrustDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

fun NavHostController.navigateToUtility(destination: TopBarDestination) {
    navigate(destination.route) {
        launchSingleTop = true
    }
}

fun NavHostController.navigateToOnboardingReplay() {
    navigate(OnboardingRoutes.REPLAY) {
        launchSingleTop = true
    }
}
