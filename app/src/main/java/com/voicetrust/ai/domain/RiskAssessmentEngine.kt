package com.voicetrust.ai.domain

import com.voicetrust.ai.ai.SegmentInferenceOutput
import com.voicetrust.ai.ai.VoiceInferenceOutput
import com.voicetrust.ai.data.audio.PreprocessedAudioSummary
import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Result of classifying raw AASIST logits into a transparent user-facing risk category.
 */
data class RiskClassificationOutcome(
    val riskTier: RiskAssessmentTier,
    val analysisStatus: AnalysisOutcomeStatus,
    val isInconclusive: Boolean,
    val inconclusiveReason: String? = null
)

/**
 * Converts real AASIST ONNX inference output into an explainable, non-alarming user assessment.
 *
 * Threshold transparency (based on clovaai/aasist ASVspoof 2019 LA documentation):
 * - Official AASIST evaluation reports EER ~0.83% and min t-DCF ~0.0275 using a posteriori
 *   oracle thresholds on ASVspoof 2019 LA — raw binary logits [spoof, bona_fide] are NOT
 *   calibrated real-world probabilities of fraud.
 * - The logit-margin bands below are explicit, conservative operational guardrails designed
 *   to surface an Inconclusive state whenever signal separation is weak or segments conflict,
 *   rather than forcing a Low/High classification. They are NOT presented as scientifically
 *   validated calibration cutoffs.
 */
object RiskAssessmentEngine {

    /**
     * Operational logit-margin bands (spoofLogit - bonaFideLogit):
     * - |margin| < 0.75: ambiguity zone (~32%–68% uncalibrated softmax) -> Inconclusive
     * - margin >= 2.25: strong synthetic-speech signal dominance -> High Risk
     * - 0.75 <= margin < 2.25: moderate synthetic-speech signal -> Suspicious
     * - margin <= -0.75: bona-fide speech signal dominance -> Low Risk
     */
    const val AMBIGUITY_MARGIN_THRESHOLD = 0.75f
    const val HIGH_RISK_MARGIN_THRESHOLD = 2.25f
    const val MIN_CLASSIFIABLE_DURATION_MS = 1_000L
    const val MODEL_VERSION_TAG = "aasist-la-16k · v1.0"

    const val MODEL_SCORE_DISCLAIMER =
        "This score reflects how strongly the AASIST acoustic model responded to synthetic-speech patterns from its ASVspoof 2019 LA training set. It is an uncalibrated model output — not a percentage probability of fraud."

    const val STANDARD_LIMITATIONS =
        "AASIST was trained on the ASVspoof 2019 LA research dataset using raw 16 kHz audio. Newer voice-cloning systems, heavy phone or VoIP compression, background noise, music, or very short clips can shift scores in either direction. No detector can guarantee that a voice is genuine or prove fraud."

    fun classifySegments(
        segmentOutputs: List<SegmentInferenceOutput>,
        totalProcessedDurationMs: Long? = null
    ): RiskClassificationOutcome {
        if (segmentOutputs.isEmpty()) {
            return RiskClassificationOutcome(
                riskTier = RiskAssessmentTier.INCONCLUSIVE,
                analysisStatus = AnalysisOutcomeStatus.INCONCLUSIVE,
                isInconclusive = true,
                inconclusiveReason = "No analyzable audio segments were produced."
            )
        }

        if (totalProcessedDurationMs != null && totalProcessedDurationMs < MIN_CLASSIFIABLE_DURATION_MS) {
            return RiskClassificationOutcome(
                riskTier = RiskAssessmentTier.INCONCLUSIVE,
                analysisStatus = AnalysisOutcomeStatus.INCONCLUSIVE,
                isInconclusive = true,
                inconclusiveReason = "This clip is shorter than 1 second, leaving too little speech context for a dependable classification."
            )
        }

        val peakSegment = segmentOutputs.maxBy { it.logitMargin }
        val minMargin = segmentOutputs.minOf { it.logitMargin }
        val maxMargin = peakSegment.logitMargin

        // Check for low-confidence ambiguity near the 0.0 decision boundary
        if (abs(maxMargin) < AMBIGUITY_MARGIN_THRESHOLD) {
            return RiskClassificationOutcome(
                riskTier = RiskAssessmentTier.INCONCLUSIVE,
                analysisStatus = AnalysisOutcomeStatus.INCONCLUSIVE,
                isInconclusive = true,
                inconclusiveReason = "The model's synthetic and human speech logits were too close together (peak margin ${formatSigned(maxMargin)}) to assign a clear risk category."
            )
        }

        // Check for strong conflicting segments without clear high-risk dominance
        if (
            segmentOutputs.size > 1 &&
            minMargin <= -1.5f &&
            maxMargin in AMBIGUITY_MARGIN_THRESHOLD..<HIGH_RISK_MARGIN_THRESHOLD
        ) {
            return RiskClassificationOutcome(
                riskTier = RiskAssessmentTier.INCONCLUSIVE,
                analysisStatus = AnalysisOutcomeStatus.INCONCLUSIVE,
                isInconclusive = true,
                inconclusiveReason = "Different 4-second segments of this recording produced conflicting model signals (range ${formatSigned(minMargin)} to ${formatSigned(maxMargin)})."
            )
        }

        return when {
            maxMargin >= HIGH_RISK_MARGIN_THRESHOLD -> RiskClassificationOutcome(
                riskTier = RiskAssessmentTier.HIGH,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED,
                isInconclusive = false
            )
            maxMargin >= AMBIGUITY_MARGIN_THRESHOLD -> RiskClassificationOutcome(
                riskTier = RiskAssessmentTier.ELEVATED,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED,
                isInconclusive = false
            )
            else -> RiskClassificationOutcome(
                riskTier = RiskAssessmentTier.LOW,
                analysisStatus = AnalysisOutcomeStatus.COMPLETED,
                isInconclusive = false
            )
        }
    }

    /**
     * Converts verified inference output + preprocessing metadata into a privacy-safe,
     * explainable VoiceAnalysisRecord ready for both AnalysisResultScreen and History storage.
     */
    fun buildExplainableRecord(
        id: String,
        sourceDisplayName: String,
        analyzedAtEpochMs: Long,
        output: VoiceInferenceOutput,
        summary: PreprocessedAudioSummary
    ): VoiceAnalysisRecord {
        val classification = classifySegments(
            segmentOutputs = output.segmentOutputs,
            totalProcessedDurationMs = summary.totalProcessedDurationMs
        )
        val safeLabel = sanitizePrivacySafeLabel(sourceDisplayName)
        val scorePercent = (output.uncalibratedSpoofScore * 100f).roundToInt().coerceIn(0, 100)
        val segmentNote = if (output.segmentOutputs.size == 1) {
            "1 analyzed segment (${summary.samplesPerSegment} samples at ${summary.targetSampleRateHz / 1000} kHz mono)"
        } else {
            "${output.segmentOutputs.size} overlapping 4-second segments (peak margin ${formatSigned(output.peakLogitMargin)}, mean ${formatSigned(output.meanLogitMargin)})"
        }

        val explanation = when (classification.riskTier) {
            RiskAssessmentTier.HIGH ->
                "Across $segmentNote, the AASIST model scored the synthetic-speech output notably higher than the natural-speech output (raw logits ${formatPair(output.rawSpoofLogit, output.rawBonaFideLogit)}). This indicates patterns associated with synthetic or spoofed speech, though it does not prove fraud."
            RiskAssessmentTier.ELEVATED ->
                "Across $segmentNote, the AASIST model leaned moderately toward its synthetic-speech output (raw logits ${formatPair(output.rawSpoofLogit, output.rawBonaFideLogit)}). Further independent verification is recommended before trusting the message."
            RiskAssessmentTier.LOW ->
                "Across $segmentNote, the AASIST model scored the natural-speech output higher than the synthetic-speech output (raw logits ${formatPair(output.rawSpoofLogit, output.rawBonaFideLogit)}). Low Risk does not prove that a voice is authentic."
            RiskAssessmentTier.INCONCLUSIVE ->
                classification.inconclusiveReason
                    ?: "The model could not confidently separate synthetic and natural speech signals across $segmentNote. Treat this recording as unverified."
            RiskAssessmentTier.UNVERIFIED ->
                "No classification could be produced for this clip."
        }

        return VoiceAnalysisRecord(
            id = id,
            sourceLabel = safeLabel,
            analyzedAtEpochMs = analyzedAtEpochMs,
            durationSeconds = (summary.totalProcessedDurationMs / 1_000L).toInt().coerceAtLeast(1),
            riskTier = classification.riskTier,
            analysisStatus = classification.analysisStatus,
            syntheticScorePercent = scorePercent,
            modelName = output.modelMetadata.modelName,
            modelVersion = MODEL_VERSION_TAG,
            rawSpoofLogit = output.rawSpoofLogit,
            rawBonaFideLogit = output.rawBonaFideLogit,
            peakLogitMargin = output.peakLogitMargin,
            meanLogitMargin = output.meanLogitMargin,
            segmentCount = output.segmentOutputs.size,
            inferenceLatencyMs = output.inferenceLatencyMs,
            explanationSummary = explanation,
            scoreMeaning = MODEL_SCORE_DISCLAIMER,
            limitationsText = buildLimitationsText(summary),
            recommendedSteps = recommendedStepsFor(classification.riskTier),
            calibrationDisclaimer = output.calibrationDisclaimer,
            failureReason = null
        )
    }

    /**
     * Records a failed analysis attempt transparently in History without storing raw audio.
     */
    fun buildFailedRecord(
        id: String,
        sourceDisplayName: String,
        analyzedAtEpochMs: Long,
        durationSeconds: Int,
        modelName: String,
        failureTitle: String,
        failureMessage: String
    ): VoiceAnalysisRecord {
        return VoiceAnalysisRecord(
            id = id,
            sourceLabel = sanitizePrivacySafeLabel(sourceDisplayName),
            analyzedAtEpochMs = analyzedAtEpochMs,
            durationSeconds = durationSeconds.coerceAtLeast(0),
            riskTier = RiskAssessmentTier.UNVERIFIED,
            analysisStatus = AnalysisOutcomeStatus.FAILED,
            syntheticScorePercent = null,
            modelName = modelName,
            modelVersion = MODEL_VERSION_TAG,
            explanationSummary = "$failureTitle: $failureMessage",
            scoreMeaning = "No model score was generated because analysis did not complete.",
            limitationsText = "Unfinished or failed checks provide no information about whether a voice is real or synthetic.",
            recommendedSteps = recommendedStepsFor(RiskAssessmentTier.INCONCLUSIVE),
            calibrationDisclaimer = MODEL_SCORE_DISCLAIMER,
            failureReason = failureMessage
        )
    }

    fun recommendedStepsFor(tier: RiskAssessmentTier): List<String> = when (tier) {
        RiskAssessmentTier.HIGH -> listOf(
            "Do not send money, share one-time passcodes, or reveal account details based on this recording.",
            "End contact and call the person or organization back using a known, independently saved phone number.",
            "Confirm urgent requests through a second trusted channel or an agreed family safe word."
        )
        RiskAssessmentTier.ELEVATED -> listOf(
            "Pause before acting on any urgent financial, credential, or personal-data request.",
            "Verify the speaker's identity using a trusted callback number you already have — not one given in the message.",
            "If possible, re-check a clearer recording without heavy compression or background noise."
        )
        RiskAssessmentTier.LOW -> listOf(
            "Remember that Low Risk does not prove authenticity — human scammers and newer AI tools can still bypass acoustic checks.",
            "Always confirm unusual payments, wire transfers, or password requests through a known contact method.",
            "Stay cautious whenever a caller creates urgency or asks you to keep a request secret."
        )
        RiskAssessmentTier.INCONCLUSIVE,
        RiskAssessmentTier.UNVERIFIED -> listOf(
            "Treat this audio as unverified and rely on direct independent verification instead of the score.",
            "Call back using a trusted number you already know before taking any action.",
            "If you want to retry, import a clearer spoken clip of at least 2–4 seconds with minimal background noise."
        )
    }

    /**
     * Strips directory paths and trims excessively long names so stored history labels stay
     * concise and privacy-safe.
     */
    fun sanitizePrivacySafeLabel(rawName: String?): String {
        val base = rawName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.trim()
            .orEmpty()
        if (base.isBlank()) return "Voice Check Clip"
        return if (base.length > 64) "${base.take(61)}..." else base
    }

    private fun buildLimitationsText(summary: PreprocessedAudioSummary): String {
        val resamplingNote = if (summary.sourceSampleRateHz != summary.targetSampleRateHz) {
            " This clip was resampled from ${summary.sourceSampleRateHz} Hz to ${summary.targetSampleRateHz} Hz mono for the model."
        } else {
            ""
        }
        val truncationNote = if (summary.wasTruncatedBySegmentCap) {
            " Only the first ${summary.segmentCount} overlapping segments were evaluated due to the on-device segment limit."
        } else {
            ""
        }
        return "$STANDARD_LIMITATIONS$resamplingNote$truncationNote"
    }

    private fun formatSigned(value: Float): String =
        String.format(Locale.US, "%+.2f", value)

    private fun formatPair(spoof: Float, bonaFide: Float): String =
        String.format(Locale.US, "[spoof %.2f, human %.2f]", spoof, bonaFide)
}
