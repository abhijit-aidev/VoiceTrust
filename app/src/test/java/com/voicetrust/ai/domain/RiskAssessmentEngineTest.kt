package com.voicetrust.ai.domain

import com.voicetrust.ai.ai.AasistOutputInterpreter
import com.voicetrust.ai.ai.InferenceModelMetadata
import com.voicetrust.ai.ai.SegmentInferenceOutput
import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskAssessmentEngineTest {

    private fun segment(index: Int, spoof: Float, bonaFide: Float): SegmentInferenceOutput {
        val margin = spoof - bonaFide
        val score = AasistOutputInterpreter.stableBinarySoftmaxFirst(spoof, bonaFide)
        return SegmentInferenceOutput(
            segmentIndex = index,
            startTimeMs = index * 4037L,
            endTimeMs = (index + 1) * 4037L,
            spoofLogit = spoof,
            bonaFideLogit = bonaFide,
            logitMargin = margin,
            uncalibratedSpoofScore = score
        )
    }

    @Test
    fun classifySegments_mapsLowSuspiciousHighAndInconclusiveCorrectly() {
        val low = RiskAssessmentEngine.classifySegments(
            listOf(segment(0, -2.5f, 1.5f)),
            analyzedDurationMs = 4_000L
        )
        assertEquals(RiskAssessmentTier.LOW, low.riskTier)
        assertEquals(AnalysisOutcomeStatus.COMPLETED, low.analysisStatus)

        val suspicious = RiskAssessmentEngine.classifySegments(
            listOf(segment(0, 1.6f, 0.2f)),
            analyzedDurationMs = 4_000L
        )
        assertEquals(RiskAssessmentTier.ELEVATED, suspicious.riskTier)
        assertEquals(AnalysisOutcomeStatus.COMPLETED, suspicious.analysisStatus)

        val high = RiskAssessmentEngine.classifySegments(
            listOf(segment(0, 3.4f, -0.8f)),
            analyzedDurationMs = 4_000L
        )
        assertEquals(RiskAssessmentTier.HIGH, high.riskTier)
        assertEquals(AnalysisOutcomeStatus.COMPLETED, high.analysisStatus)

        val ambiguous = RiskAssessmentEngine.classifySegments(
            listOf(segment(0, 0.25f, -0.2f)),
            analyzedDurationMs = 4_000L
        )
        assertEquals(RiskAssessmentTier.INCONCLUSIVE, ambiguous.riskTier)
        assertEquals(AnalysisOutcomeStatus.INCONCLUSIVE, ambiguous.analysisStatus)
        assertNotNull(ambiguous.inconclusiveReason)
    }

    @Test
    fun classifySegments_marksVeryShortClipsOrConflictingSegmentsInconclusive() {
        val shortClip = RiskAssessmentEngine.classifySegments(
            listOf(segment(0, 3.5f, -1.0f)),
            analyzedDurationMs = 600L
        )
        assertEquals(RiskAssessmentTier.INCONCLUSIVE, shortClip.riskTier)

        val conflicting = RiskAssessmentEngine.classifySegments(
            listOf(
                segment(0, -3.2f, 1.2f), // margin -4.4
                segment(1, 1.2f, -0.1f)  // margin +1.3 (spread 5.7, mean -1.55)
            ),
            analyzedDurationMs = 8_000L
        )
        assertEquals(RiskAssessmentTier.INCONCLUSIVE, conflicting.riskTier)
        assertEquals(AnalysisOutcomeStatus.INCONCLUSIVE, conflicting.analysisStatus)
    }

    @Test
    fun buildExplainableRecord_preservesSafetyDisclaimersAndAvoidsInventedAcousticClaims() {
        val output = AasistOutputInterpreter.interpret(
            segments = listOf(
                com.voicetrust.ai.data.audio.AudioTensorSegment(
                    segmentIndex = 0,
                    startTimeMs = 0L,
                    endTimeMs = 4037L,
                    shape = longArrayOf(1L, 64_600L),
                    values = FloatArray(0),
                    wasPadded = false
                )
            ),
            rawLogitsPerSegment = listOf(floatArrayOf(-2.4f, 1.8f)),
            modelMetadata = InferenceModelMetadata(
                modelId = "aasist-la-16k",
                modelName = "AASIST (ASVspoof 2019 LA)",
                sourceRepository = "github.com/clovaai/aasist",
                license = "MIT",
                runtimeName = "ONNX Runtime Mobile",
                assetPath = "models/aasist.onnx",
                trainingDataset = "ASVspoof 2019 LA",
                knownLimitations = "Lab benchmark only."
            ),
            inferenceLatencyMs = 54L
        )

        val record = RiskAssessmentEngine.buildExplainableRecord(
            id = "rec-1",
            sourceLabel = "/storage/emulated/0/Recordings/callback_clip.wav",
            analyzedAtEpochMs = 1_700_000_000_000L,
            durationMs = 4_037L,
            output = output
        )

        assertEquals("callback_clip.wav", record.sourceLabel)
        assertEquals(RiskAssessmentTier.LOW, record.riskTier)
        assertTrue(record.explanationSummary.contains("does not prove authenticity", ignoreCase = true))
        assertTrue(record.scoreMeaning.contains("not a percentage probability of fraud", ignoreCase = true))
        assertFalse(record.explanationSummary.contains("breathing", ignoreCase = true))
        assertFalse(record.explanationSummary.contains("pitch", ignoreCase = true))
    }

    @Test
    fun buildFailedRecord_storesMetadataWithoutFabricatedScore() {
        val failed = RiskAssessmentEngine.buildFailedRecord(
            id = "fail-1",
            sourceLabel = "bad_file.m4a",
            analyzedAtEpochMs = 1_700_000_000_000L,
            durationMs = 0L,
            modelName = "AASIST",
            modelVersion = "aasist-la-16k · v1.0",
            failureReason = "Corrupted AAC frame"
        )

        assertEquals(AnalysisOutcomeStatus.FAILED, failed.analysisStatus)
        assertEquals(RiskAssessmentTier.UNVERIFIED, failed.riskTier)
        assertNull(failed.syntheticScorePercent)
        assertEquals("Corrupted AAC frame", failed.failureReason)
    }
}
