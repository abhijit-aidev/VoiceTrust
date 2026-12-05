package com.voicetrust.ai.notifications

import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDeliveryPolicyTest {

    @Test
    fun evaluate_routesHighRiskToSecurityAlertsWithPrivacySafeLockScreenPreview() {
        val policy = NotificationDeliveryPolicy()
        val decision = policy.evaluate(
            event = VoiceTrustNotificationEvent.AnalysisCompleted(
                recordId = "rec-high-1",
                riskTier = RiskAssessmentTier.HIGH,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED
            ),
            canPostNotifications = true,
            nowEpochMs = 10_000L
        )

        assertTrue(decision is NotificationDecision.Deliver)
        val payload = (decision as NotificationDecision.Deliver).payload
        assertEquals(VoiceTrustNotificationChannels.CHANNEL_SECURITY_ALERTS, payload.channelId)
        assertEquals("analysis_result/rec-high-1", payload.targetRoute)
        assertTrue(payload.title.contains("High Risk", ignoreCase = true))
        assertFalse(payload.publicPreviewText.contains("rec-high-1"))
    }

    @Test
    fun evaluate_suppressesWhenPermissionDeniedOrDuplicateOrUnverified() {
        val policy = NotificationDeliveryPolicy()

        val denied = policy.evaluate(
            event = VoiceTrustNotificationEvent.AnalysisCompleted(
                recordId = "rec-1",
                riskTier = RiskAssessmentTier.ELEVATED,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED
            ),
            canPostNotifications = false,
            nowEpochMs = 1_000L
        )
        assertTrue(denied is NotificationDecision.Suppress)

        val unverified = policy.evaluate(
            event = VoiceTrustNotificationEvent.AnalysisCompleted(
                recordId = "rec-2",
                riskTier = RiskAssessmentTier.UNVERIFIED,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED
            ),
            canPostNotifications = true,
            nowEpochMs = 2_000L
        )
        assertTrue(unverified is NotificationDecision.Suppress)

        val first = policy.evaluate(
            event = VoiceTrustNotificationEvent.AnalysisCompleted(
                recordId = "rec-3",
                riskTier = RiskAssessmentTier.LOW,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED
            ),
            canPostNotifications = true,
            nowEpochMs = 5_000L
        )
        assertTrue(first is NotificationDecision.Deliver)

        val duplicate = policy.evaluate(
            event = VoiceTrustNotificationEvent.AnalysisCompleted(
                recordId = "rec-3",
                riskTier = RiskAssessmentTier.LOW,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED
            ),
            canPostNotifications = true,
            nowEpochMs = 15_000L
        )
        assertTrue(duplicate is NotificationDecision.Suppress)
    }
}
