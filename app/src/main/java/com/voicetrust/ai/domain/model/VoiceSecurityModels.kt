package com.voicetrust.ai.domain.model

/**
 * Core audio specification used across audio ingestion and inference layers.
 */
data class AudioFormatSpec(
    val sampleRateHz: Int = 16_000,
    val channelCount: Int = 1,
    val encodingBitDepth: Int = 16
)

/**
 * Lifecycle state of an audio verification session.
 */
enum class VoiceAnalysisStatus {
    IDLE,
    PREPARING,
    RECORDING,
    ANALYZING,
    COMPLETED,
    FAILED
}

/**
 * User-facing risk categories populated from real inference output.
 * Never communicated by color alone — always paired with distinct icon + readable text.
 */
enum class RiskAssessmentTier(val readableLabel: String) {
    UNVERIFIED("Unverified"),
    INCONCLUSIVE("Inconclusive"),
    LOW("Low Risk"),
    ELEVATED("Suspicious"),
    HIGH("High Risk")
}

/**
 * Persisted execution status for a stored voice analysis report.
 */
enum class AnalysisOutcomeStatus(val readableLabel: String) {
    COMPLETED("Completed"),
    INCONCLUSIVE("Inconclusive"),
    FAILED("Failed")
}

/**
 * Stored metadata-only record of a voice analysis check for History & Report Details.
 * Privacy guarantee: never stores raw audio recordings, transcripts, or personal file paths.
 */
data class VoiceAnalysisRecord(
    val id: String,
    val sourceLabel: String,
    val analyzedAtEpochMs: Long,
    val durationSeconds: Int,
    val riskTier: RiskAssessmentTier,
    val analysisStatus: AnalysisOutcomeStatus = when (riskTier) {
        RiskAssessmentTier.INCONCLUSIVE -> AnalysisOutcomeStatus.INCONCLUSIVE
        RiskAssessmentTier.UNVERIFIED -> AnalysisOutcomeStatus.FAILED
        else -> AnalysisOutcomeStatus.COMPLETED
    },
    val syntheticScorePercent: Int? = null,
    val modelName: String = "AASIST (ASVspoof 2019 LA)",
    val modelVersion: String = "aasist-la-16k · v1.0",
    val rawSpoofLogit: Float? = null,
    val rawBonaFideLogit: Float? = null,
    val peakLogitMargin: Float? = null,
    val meanLogitMargin: Float? = null,
    val segmentCount: Int = 0,
    val inferenceLatencyMs: Long? = null,
    val explanationSummary: String = "",
    val scoreMeaning: String = "",
    val limitationsText: String = "",
    val recommendedSteps: List<String> = emptyList(),
    val calibrationDisclaimer: String = "",
    val failureReason: String? = null
)

/**
 * Practical anti-scam guidance displayed on Home and Safety screens.
 */
data class SafetyTip(
    val id: String,
    val title: String,
    val body: String
)
