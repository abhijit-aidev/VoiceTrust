package com.voicetrust.ai.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Onboarding routes integrated into the single VoiceTrustNavHost graph.
 */
object OnboardingRoutes {
    const val FIRST_RUN = "onboarding"
    const val REPLAY = "onboarding_replay"

    fun isOnboardingRoute(route: String?): Boolean {
        return route == FIRST_RUN || route == REPLAY
    }
}

/**
 * Full-screen Analysis Result route opened from Voice Lab completion, History taps, or notifications.
 */
object AnalysisRoutes {
    const val ARG_RECORD_ID = "recordId"
    const val RESULT_PATTERN = "analysis_result/{$ARG_RECORD_ID}"

    fun resultRoute(recordId: String): String = "analysis_result/$recordId"

    fun isResultRoute(route: String?): Boolean = route?.startsWith("analysis_result/") == true
}

/**
 * Primary destinations rendered in the persistent bottom navigation bar.
 */
enum class VoiceTrustDestination(
    val route: String,
    val label: String,
    val title: String,
    val purpose: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = "home",
        label = "Home",
        title = "Voice Security Overview",
        purpose = "Check live shield readiness and jump directly into voice verification.",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    VOICE_LAB(
        route = "voice_lab",
        label = "Voice Lab",
        title = "Voice Verification Lab",
        purpose = "Inspect audio samples and review calibrated synthetic-speech risk signals.",
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq
    ),
    HISTORY(
        route = "history",
        label = "History",
        title = "Verification History",
        purpose = "Review past voice checks, risk tiers, and local audit entries.",
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History
    ),
    SAFETY(
        route = "safety",
        label = "Safety",
        title = "Voice Scam Defense",
        purpose = "Practical verification playbooks and risk classification guidance.",
        selectedIcon = Icons.Rounded.HealthAndSafety,
        unselectedIcon = Icons.Outlined.HealthAndSafety
    );

    companion object {
        val startDestination: VoiceTrustDestination = HOME

        fun fromRoute(route: String?): VoiceTrustDestination? {
            return entries.firstOrNull { it.route == route }
        }
    }
}

/**
 * Secondary utility destinations opened from the Top App Bar with back navigation.
 */
enum class TopBarDestination(
    val route: String,
    val title: String,
    val purpose: String
) {
    SETTINGS(
        route = "settings",
        title = "Settings",
        purpose = "Configure appearance theme, replay onboarding, and manage app preferences."
    ),
    PRIVACY_CENTER(
        route = "privacy_center",
        title = "Privacy Center",
        purpose = "Manage permissions, review local processing facts, and revisit onboarding privacy explanations."
    );

    companion object {
        fun fromRoute(route: String?): TopBarDestination? {
            return entries.firstOrNull { it.route == route }
        }
    }
}
