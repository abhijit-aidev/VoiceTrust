package com.voicetrust.ai.ai

import com.voicetrust.ai.data.audio.AudioTensorSegment
import com.voicetrust.ai.domain.RiskAssessmentEngine
import kotlin.math.exp
import kotlin.math.max

/**
 * Pure, deterministic interpreter for official clovaai/aasist [1, 2] binary logit outputs.
 *
 * Output index convention verified against clovaai/aasist `main.py`:
 * - Index 0: spoof (synthetic / manipulated speech) raw logit
 * - Index 1: bona fide (human speech) raw logit
 *
 * Raw logits and softmax ratios are explicitly marked as UNCALIBRATED model scores —
 * never presented as a calibrated real-world probability of fraud.
 */
object AasistOutputInterpreter {

    private const val AGGREGATION_METHOD = "Peak spoof logit margin across analyzed segments"

    fun interpretBatch(
        segments: List<AudioTensorSegment>,
        rawLogitsPerSegment: List<FloatArray>,
        modelMetadata: InferenceModelMetadata,
        inferenceLatencyMs: Long
    ): VoiceInferenceOutput {
        if (segments.isEmpty() || rawLogitsPerSegment.isEmpty()) {
            throw InferenceExecutionException("Model returned no output logits for the analyzed audio.")
        }
        if (segments.size != rawLogitsPerSegment.size) {
            throw InferenceExecutionException(
                "Output count (${rawLogitsPerSegment.size}) did not match preprocessed segment count (${segments.size})."
            )
        }

        val segmentOutputs = segments.mapIndexed { idx, segment ->
            val logits = rawLogitsPerSegment[idx]
            if (logits.size != 2) {
                throw InferenceExecutionException(
                    "Unexpected AASIST output shape at segment $idx: expected 2 logits [spoof, bona_fide], got ${logits.size}."
                )
            }
            val spoofLogit = logits[0]
            val bonaFideLogit = logits[1]
            if (!spoofLogit.isFinite() || !bonaFideLogit.isFinite()) {
                throw InferenceExecutionException(
                    "Model produced non-finite logits (NaN/Infinity) at segment $idx."
                )
            }

            val margin = spoofLogit - bonaFideLogit
            val uncalibratedSpoofRatio = stableBinarySoftmaxFirst(spoofLogit, bonaFideLogit)

            SegmentInferenceOutput(
                segmentIndex = segment.segmentIndex,
                startTimeMs = segment.startTimeMs,
                endTimeMs = segment.endTimeMs,
                spoofLogit = spoofLogit,
                bonaFideLogit = bonaFideLogit,
                logitMargin = margin,
                uncalibratedSpoofScore = uncalibratedSpoofRatio
            )
        }

        val peakSegment = segmentOutputs.maxBy { it.logitMargin }
        val meanMargin = segmentOutputs.map { it.logitMargin.toDouble() }.average().toFloat()
        val classification = RiskAssessmentEngine.classifySegments(segmentOutputs)
        val riskTier = classification.riskTier

        return VoiceInferenceOutput(
            modelMetadata = modelMetadata,
            segmentOutputs = segmentOutputs,
            rawSpoofLogit = peakSegment.spoofLogit,
            rawBonaFideLogit = peakSegment.bonaFideLogit,
            peakLogitMargin = peakSegment.logitMargin,
            meanLogitMargin = meanMargin,
            uncalibratedSpoofScore = peakSegment.uncalibratedSpoofScore,
            riskTier = riskTier,
            aggregationMethod = AGGREGATION_METHOD,
            inferenceLatencyMs = inferenceLatencyMs.coerceAtLeast(0L),
            isCalibratedProbability = false,
            calibrationDisclaimer = VoiceInferenceOutput.DEFAULT_CALIBRATION_DISCLAIMER
        )
    }

    /**
     * Numerically stable 2-class softmax returning exp(a) / (exp(a) + exp(b)).
     */
    internal fun stableBinarySoftmaxFirst(a: Float, b: Float): Float {
        val m = max(a, b)
        val ea = exp((a - m).toDouble())
        val eb = exp((b - m).toDouble())
        val denom = ea + eb
        if (denom <= 0.0 || !denom.isFinite()) return 0.5f
        return (ea / denom).toFloat().coerceIn(0f, 1f)
    }
}
