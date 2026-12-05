package com.voicetrust.ai.notifications

import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier

/**
 * Supported, verifiable application events eligible for Android notifications.
 * Privacy guarantee: never carries raw audio content, transcripts, or personal filenames.
 */
sealed interface VoiceTrustNotificationEvent {
    val dedupKey: String

    data class AnalysisCompleted(
        val recordId: String,
        val riskTier: RiskAssessmentTier,
        val analysisStatus: AnalysisOutcomeStatus
    ) : VoiceTrustNotificationEvent {
        override val dedupKey: String = "analysis:$recordId:${riskTier.name}:${analysisStatus.name}"
    }

    data class BackgroundTaskCompleted(
        val taskRunId: String,
        val summary: String
    ) : VoiceTrustNotificationEvent {
        override val dedupKey: String = "bg_task:$taskRunId"
    }

    data class ProtectionFeatureChanged(
        val featureName: String,
        val enabled: Boolean
    ) : VoiceTrustNotificationEvent {
        override val dedupKey: String = "feature:${featureName.lowercase()}:$enabled"
    }
}

enum class NotificationDispatchStatus {
    POSTED,
    SUPPRESSED_PERMISSION_DENIED,
    SUPPRESSED_DUPLICATE,
    SUPPRESSED_UNVERIFIED_EVENT
}

/**
 * Privacy-safe rendered notification payload ready for Android NotificationCompat or testing.
 */
data class PreparedNotificationPayload(
    val notificationId: Int,
    val channelId: String,
    val title: String,
    val body: String,
    val riskCategoryLabel: String?,
    val targetRoute: String,
    val dedupKey: String,
    val isHighPriority: Boolean
)

data class NotificationDispatchResult(
    val status: NotificationDispatchStatus,
    val payload: PreparedNotificationPayload? = null
)

/**
 * Pure, testable policy engine governing privacy-safe wording, channel routing,
 * deduplication, permission checks, and refusal to notify for fabricated/unverified events.
 */
class NotificationDeliveryPolicy(
    private val duplicateWindowMs: Long = 30_000L,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val recentEvents = LinkedHashMap<String, Long>()

    @Synchronized
    fun evaluate(
        event: VoiceTrustNotificationEvent,
        notificationsPermitted: Boolean
    ): NotificationDispatchResult {
        // Never send notifications for fabricated or unverified analysis events
        if (
            event is VoiceTrustNotificationEvent.AnalysisCompleted &&
            event.riskTier == RiskAssessmentTier.UNVERIFIED &&
            event.analysisStatus != AnalysisOutcomeStatus.FAILED
        ) {
            return NotificationDispatchResult(NotificationDispatchStatus.SUPPRESSED_UNVERIFIED_EVENT)
        }

        val now = clockMs()
        pruneExpired(now)

        val previousTimestamp = recentEvents[event.dedupKey]
        if (previousTimestamp != null && (now - previousTimestamp) < duplicateWindowMs) {
            return NotificationDispatchResult(NotificationDispatchStatus.SUPPRESSED_DUPLICATE)
        }

        val payload = buildPrivacySafePayload(event)

        if (!notificationsPermitted) {
            return NotificationDispatchResult(
                status = NotificationDispatchStatus.SUPPRESSED_PERMISSION_DENIED,
                payload = payload
            )
        }

        recentEvents[event.dedupKey] = now
        return NotificationDispatchResult(
            status = NotificationDispatchStatus.POSTED,
            payload = payload
        )
    }

    @Synchronized
    fun clearHistory() {
        recentEvents.clear()
    }

    private fun pruneExpired(nowMs: Long) {
        val iterator = recentEvents.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if ((nowMs - entry.value) >= duplicateWindowMs) {
                iterator.remove()
            }
        }
    }

    private fun buildPrivacySafePayload(
        event: VoiceTrustNotificationEvent
    ): PreparedNotificationPayload = when (event) {
        is VoiceTrustNotificationEvent.AnalysisCompleted -> {
            val route = "analysis_result/${event.recordId}"
            when {
                event.analysisStatus == AnalysisOutcomeStatus.FAILED -> PreparedNotificationPayload(
                    notificationId = event.recordId.hashCode(),
                    channelId = VoiceTrustNotificationChannels.CHANNEL_ANALYSIS_UPDATES,
                    title = "VoiceTrust AI · Analysis Could Not Finish",
                    body = "Your recent audio check stopped before scoring. Open the report to review details or try again.",
                    riskCategoryLabel = null,
                    targetRoute = route,
                    dedupKey = event.dedupKey,
                    isHighPriority = false
                )
                event.riskTier == RiskAssessmentTier.HIGH -> PreparedNotificationPayload(
                    notificationId = event.recordId.hashCode(),
                    channelId = VoiceTrustNotificationChannels.CHANNEL_SECURITY_ALERTS,
                    title = "VoiceTrust AI · High Risk Result Ready",
                    body = "Synthetic speech indicators were detected. Tap to review the report and verify the caller directly.",
                    riskCategoryLabel = "High Risk",
                    targetRoute = route,
                    dedupKey = event.dedupKey,
                    isHighPriority = true
                )
                event.riskTier == RiskAssessmentTier.ELEVATED -> PreparedNotificationPayload(
                    notificationId = event.recordId.hashCode(),
                    channelId = VoiceTrustNotificationChannels.CHANNEL_SECURITY_ALERTS,
                    title = "VoiceTrust AI · Suspicious Result Ready",
                    body = "Independent verification is recommended before acting. Tap to view the full report.",
                    riskCategoryLabel = "Suspicious",
                    targetRoute = route,
                    dedupKey = event.dedupKey,
                    isHighPriority = true
                )
                event.riskTier == RiskAssessmentTier.INCONCLUSIVE -> PreparedNotificationPayload(
                    notificationId = event.recordId.hashCode(),
                    channelId = VoiceTrustNotificationChannels.CHANNEL_ANALYSIS_UPDATES,
                    title = "VoiceTrust AI · Inconclusive Analysis",
                    body = "The model could not confidently classify this audio. Tap to review guidance and next steps.",
                    riskCategoryLabel = "Inconclusive",
                    targetRoute = route,
                    dedupKey = event.dedupKey,
                    isHighPriority = false
                )
                else -> PreparedNotificationPayload(
                    notificationId = event.recordId.hashCode(),
                    channelId = VoiceTrustNotificationChannels.CHANNEL_ANALYSIS_UPDATES,
                    title = "VoiceTrust AI · Low Risk Result Ready",
                    body = "Analysis completed with Low Risk signals. Tap to view details and standard safety reminders.",
                    riskCategoryLabel = "Low Risk",
                    targetRoute = route,
                    dedupKey = event.dedupKey,
                    isHighPriority = false
                )
            }
        }

        is VoiceTrustNotificationEvent.BackgroundTaskCompleted -> PreparedNotificationPayload(
            notificationId = 4100 + (event.taskRunId.hashCode() and 0xFF),
            channelId = VoiceTrustNotificationChannels.CHANNEL_PROTECTION_STATUS,
            title = "VoiceTrust AI · Upkeep Check Completed",
            body = event.summary,
            riskCategoryLabel = null,
            targetRoute = "settings",
            dedupKey = event.dedupKey,
            isHighPriority = false
        )

        is VoiceTrustNotificationEvent.ProtectionFeatureChanged -> PreparedNotificationPayload(
            notificationId = 4200 + (event.featureName.hashCode() and 0xFF),
            channelId = VoiceTrustNotificationChannels.CHANNEL_PROTECTION_STATUS,
            title = "VoiceTrust AI · Protection Setting Updated",
            body = if (event.enabled) {
                "${event.featureName} is now enabled while the app is open. Tap to review status."
            } else {
                "${event.featureName} was turned off. You can still scan recordings manually in Voice Lab."
            },
            riskCategoryLabel = null,
            targetRoute = "home",
            dedupKey = event.dedupKey,
            isHighPriority = false
        )
    }
}
