package com.voicetrust.ai.ai

import com.voicetrust.ai.data.audio.AudioTensorSegment
import com.voicetrust.ai.data.audio.ImportedAudioFile
import com.voicetrust.ai.data.audio.PreprocessedAudioSummary
import com.voicetrust.ai.data.audio.PreparedAudioTensorBatch
import com.voicetrust.ai.data.audio.SupportedAudioFormat
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class OnnxAasistVoiceInferenceEngineTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun evaluate_cachesSessionAcrossMultipleAnalysesWithoutReinitializing() = runBlocking {
        val createCount = AtomicInteger(0)
        val closeCount = AtomicInteger(0)
        val sessionRunner = object : OnnxSessionRunner {
            override fun runSingleSegment(inputValues: FloatArray, inputShape: LongArray): FloatArray {
                assertEquals(64_600, inputValues.size)
                assertTrue(inputShape.contentEquals(longArrayOf(1L, 64_600L)))
                return floatArrayOf(-2.4f, 3.1f) // bona fide dominant
            }

            override fun close() {
                closeCount.incrementAndGet()
            }
        }
        val factory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner {
                createCount.incrementAndGet()
                return sessionRunner
            }
        }

        val engine = OnnxAasistVoiceInferenceEngine(factory, testDispatchers)
        assertEquals(ModelReadinessState.NOT_LOADED, engine.readinessState.value)

        val firstBatch = createValidBatch(segmentCount = 1)
        val firstOutput = engine.evaluate(VoiceInferenceInput(firstBatch))
        assertEquals(ModelReadinessState.READY, engine.readinessState.value)
        assertEquals(RiskAssessmentTier.LOW, firstOutput.riskTier)
        assertFalse(firstOutput.isCalibratedProbability)

        val secondBatch = createValidBatch(segmentCount = 1)
        val secondOutput = engine.evaluate(VoiceInferenceInput(secondBatch))
        assertEquals(RiskAssessmentTier.LOW, secondOutput.riskTier)

        // Session must be created exactly once across consecutive evaluations
        assertEquals(1, createCount.get())

        engine.release()
        assertEquals(1, closeCount.get())
        assertEquals(ModelReadinessState.NOT_LOADED, engine.readinessState.value)
    }

    @Test
    fun evaluate_aggregatesMultiSegmentLogitsAndMarksUncalibratedOutput() = runBlocking {
        var callIndex = 0
        val scriptedLogits = listOf(
            floatArrayOf(-1.8f, 2.2f), // segment 0: margin -4.0 (low)
            floatArrayOf(3.4f, -0.6f), // segment 1: margin +4.0 (high synthetic indicator)
            floatArrayOf(0.5f, -0.2f)  // segment 2: margin +0.7 (elevated)
        )
        val factory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner =
                object : OnnxSessionRunner {
                    override fun runSingleSegment(inputValues: FloatArray, inputShape: LongArray): FloatArray {
                        return scriptedLogits[callIndex++]
                    }

                    override fun close() = Unit
                }
        }

        val engine = OnnxAasistVoiceInferenceEngine(factory, testDispatchers)
        val batch = createValidBatch(segmentCount = 3)

        val output = engine.evaluate(VoiceInferenceInput(batch))

        assertEquals(3, output.segmentOutputs.size)
        assertEquals(RiskAssessmentTier.HIGH, output.riskTier)
        assertEquals(3.4f, output.rawSpoofLogit, 0.0001f)
        assertEquals(-0.6f, output.rawBonaFideLogit, 0.0001f)
        assertEquals(4.0f, output.peakLogitMargin, 0.0001f)
        assertEquals((-4.0f + 4.0f + 0.7f) / 3f, output.meanLogitMargin, 0.001f)
        assertTrue(output.uncalibratedSpoofScore > 0.95f)
        assertFalse(output.isCalibratedProbability)
        assertTrue(output.calibrationDisclaimer.contains("not a calibrated probability", ignoreCase = true))
    }

    @Test
    fun evaluate_reportsInconclusiveForAmbiguousMarginAndElevatedForSuspiciousMargin() = runBlocking {
        val ambiguousFactory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner =
                object : OnnxSessionRunner {
                    override fun runSingleSegment(inputValues: FloatArray, inputShape: LongArray): FloatArray {
                        return floatArrayOf(0.8f, 0.2f) // margin +0.6 -> INCONCLUSIVE (< 0.75)
                    }

                    override fun close() = Unit
                }
        }

        val ambiguousEngine = OnnxAasistVoiceInferenceEngine(ambiguousFactory, testDispatchers)
        val ambiguousOutput = ambiguousEngine.evaluate(VoiceInferenceInput(createValidBatch(segmentCount = 1)))

        assertEquals(RiskAssessmentTier.INCONCLUSIVE, ambiguousOutput.riskTier)
        assertEquals(0.6f, ambiguousOutput.peakLogitMargin, 0.0001f)
        assertFalse(ambiguousOutput.isCalibratedProbability)

        val suspiciousFactory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner =
                object : OnnxSessionRunner {
                    override fun runSingleSegment(inputValues: FloatArray, inputShape: LongArray): FloatArray {
                        return floatArrayOf(1.4f, 0.2f) // margin +1.2 -> ELEVATED (Suspicious)
                    }

                    override fun close() = Unit
                }
        }

        val suspiciousEngine = OnnxAasistVoiceInferenceEngine(suspiciousFactory, testDispatchers)
        val suspiciousOutput = suspiciousEngine.evaluate(VoiceInferenceInput(createValidBatch(segmentCount = 1)))

        assertEquals(RiskAssessmentTier.ELEVATED, suspiciousOutput.riskTier)
        assertEquals(1.2f, suspiciousOutput.peakLogitMargin, 0.0001f)
    }

    @Test
    fun evaluate_missingModelAssetSetsAssetMissingStateAndNeverFabricatesResult() = runBlocking {
        val factory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner {
                throw ModelAssetMissingException(assetPath)
            }
        }

        val engine = OnnxAasistVoiceInferenceEngine(factory, testDispatchers)

        try {
            engine.evaluate(VoiceInferenceInput(createValidBatch(segmentCount = 1)))
            fail("Expected ModelAssetMissingException")
        } catch (expected: ModelAssetMissingException) {
            assertEquals(OnnxAasistVoiceInferenceEngine.DEFAULT_ASSET_PATH, expected.assetPath)
            assertEquals(ModelReadinessState.ASSET_MISSING, engine.readinessState.value)
        }
    }

    @Test
    fun evaluate_unsupportedDeviceSetsUnsupportedDeviceState() = runBlocking {
        val factory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner {
                throw UnsupportedInferenceDeviceException("Unsupported ABI")
            }
        }

        val engine = OnnxAasistVoiceInferenceEngine(factory, testDispatchers)

        try {
            engine.evaluate(VoiceInferenceInput(createValidBatch(segmentCount = 1)))
            fail("Expected UnsupportedInferenceDeviceException")
        } catch (_: UnsupportedInferenceDeviceException) {
            assertEquals(ModelReadinessState.UNSUPPORTED_DEVICE, engine.readinessState.value)
        }
    }

    @Test
    fun evaluate_initializationFailureSetsInitFailedState() = runBlocking {
        val factory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner {
                throw ModelInitializationException("Corrupted ONNX graph")
            }
        }

        val engine = OnnxAasistVoiceInferenceEngine(factory, testDispatchers)

        try {
            engine.evaluate(VoiceInferenceInput(createValidBatch(segmentCount = 1)))
            fail("Expected ModelInitializationException")
        } catch (_: ModelInitializationException) {
            assertEquals(ModelReadinessState.INITIALIZATION_FAILED, engine.readinessState.value)
        }
    }

    @Test
    fun evaluate_rejectsMalformedOrNonFiniteModelLogits() = runBlocking {
        val malformedOutputs = listOf(
            floatArrayOf(0.5f),
            floatArrayOf(Float.NaN, 1.0f),
            floatArrayOf(1.0f, Float.POSITIVE_INFINITY)
        )

        for (badOutput in malformedOutputs) {
            val factory = object : OnnxSessionFactory {
                override fun createSession(assetPath: String): OnnxSessionRunner =
                    object : OnnxSessionRunner {
                        override fun runSingleSegment(
                            inputValues: FloatArray,
                            inputShape: LongArray
                        ): FloatArray = badOutput

                        override fun close() = Unit
                    }
            }
            val engine = OnnxAasistVoiceInferenceEngine(factory, testDispatchers)

            try {
                engine.evaluate(VoiceInferenceInput(createValidBatch(segmentCount = 1)))
                fail("Expected InferenceExecutionException for malformed output")
            } catch (_: InferenceExecutionException) {
                // Expected
            }
        }
    }

    @Test
    fun evaluate_rejectsAlreadyReleasedTensorBuffers() = runBlocking {
        val factory = object : OnnxSessionFactory {
            override fun createSession(assetPath: String): OnnxSessionRunner =
                object : OnnxSessionRunner {
                    override fun runSingleSegment(inputValues: FloatArray, inputShape: LongArray): FloatArray =
                        floatArrayOf(0f, 1f)

                    override fun close() = Unit
                }
        }

        val engine = OnnxAasistVoiceInferenceEngine(factory, testDispatchers)
        val batch = createValidBatch(segmentCount = 1)
        batch.release()

        try {
            engine.evaluate(VoiceInferenceInput(batch))
            fail("Expected InferenceExecutionException for released buffer")
        } catch (expected: InferenceExecutionException) {
            assertTrue(expected.message.contains("released", ignoreCase = true))
        }
    }

    private fun createValidBatch(segmentCount: Int): PreparedAudioTensorBatch {
        val spec = DocumentedModelProfiles.AASIST_LA_16KHZ
        val segments = (0 until segmentCount).map { idx ->
            AudioTensorSegment(
                segmentIndex = idx,
                startTimeMs = idx * 4_037L,
                endTimeMs = (idx + 1) * 4_037L,
                shape = spec.expectedSegmentShape.copyOf(),
                values = FloatArray(spec.segmentSampleCount) { sampleIdx ->
                    if (sampleIdx % 2 == 0) 0.12f else -0.12f
                },
                wasPadded = false
            )
        }
        val imported = ImportedAudioFile(
            uriString = "content://test/sample.wav",
            displayName = "sample.wav",
            mimeType = "audio/wav",
            format = SupportedAudioFormat.WAV,
            durationMs = segmentCount * 4_037L,
            sizeBytes = 128_000L,
            hasMissingMetadata = false
        )
        val summary = PreprocessedAudioSummary(
            sourceDisplayName = imported.displayName,
            sourceFormat = SupportedAudioFormat.WAV,
            sourceSampleRateHz = 16_000,
            sourceChannels = 1,
            targetModelId = spec.modelId,
            targetModelName = spec.displayName,
            targetSampleRateHz = spec.requiredSampleRateHz,
            targetChannels = spec.requiredChannels,
            normalizationLabel = "Raw float32 [-1.0, 1.0]",
            segmentCount = segmentCount,
            tensorShapeDescription = "[1, 64600]",
            samplesPerSegment = spec.segmentSampleCount,
            totalProcessedDurationMs = segmentCount * 4_037L,
            wasTruncatedBySegmentCap = false
        )
        return PreparedAudioTensorBatch(
            importedFile = imported,
            modelSpec = spec,
            segments = segments,
            summary = summary
        )
    }
}
