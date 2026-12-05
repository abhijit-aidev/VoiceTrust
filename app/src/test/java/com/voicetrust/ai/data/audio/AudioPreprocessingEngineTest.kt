package com.voicetrust.ai.data.audio

import com.voicetrust.ai.ai.DocumentedModelProfiles
import com.voicetrust.ai.ai.SegmentPaddingStrategy
import com.voicetrust.ai.ai.WaveformNormalizationMode
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class AudioPreprocessingEngineTest {

    private fun testAudioFile(
        durationMs: Long? = 4_000L,
        sampleRateHz: Int? = 48_000,
        channels: Int? = 2
    ): ImportedAudioFile = ImportedAudioFile(
        uriString = "content://com.voicetrust.ai.test/sample.wav",
        displayName = "sample.wav",
        format = SupportedAudioFormat.WAV,
        mimeType = "audio/wav",
        durationMs = durationMs,
        sizeBytes = 128_000L,
        sampleRateHz = sampleRateHz,
        channelCount = channels,
        hasMissingMetadata = false
    )

    private fun testDispatchers(dispatcher: CoroutineDispatcher): DispatcherProvider =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }

    @Test
    fun pcm16LeBytesToFloat_decodesExpectedSignedRange() {
        // 0, +16384 (+0.5f), -32768 (-1.0f), +32767 (~+1.0f)
        val raw = byteArrayOf(
            0x00, 0x00,
            0x00, 0x40,
            0x00, 0x80.toByte(),
            0xFF.toByte(), 0x7F
        )
        val decoded = AudioDspPipeline.pcm16LeBytesToFloat(raw)
        assertEquals(4, decoded.size)
        assertEquals(0.0f, decoded[0], 1e-4f)
        assertEquals(0.5f, decoded[1], 1e-4f)
        assertEquals(-1.0f, decoded[2], 1e-4f)
        assertTrue(decoded[3] in 0.999f..1.0f)
    }

    @Test
    fun convertChannels_downmixesStereoToMonoAccurately() {
        val stereo = floatArrayOf(0.8f, 0.2f, -0.6f, 0.6f, 0.4f, 0.4f)
        val mono = AudioDspPipeline.convertChannels(
            interleavedSamples = stereo,
            sourceChannels = 2,
            targetChannels = 1
        )
        assertEquals(3, mono.size)
        assertEquals(0.5f, mono[0], 1e-5f)
        assertEquals(0.0f, mono[1], 1e-5f)
        assertEquals(0.4f, mono[2], 1e-5f)
    }

    @Test
    fun resampleMono_downsamples48kHzTo16kHzWithExactSampleCount() {
        val sourceRate = 48_000
        val targetRate = 16_000
        val durationSec = 1
        val input = FloatArray(sourceRate * durationSec) { i ->
            (0.6 * sin(2.0 * PI * 440.0 * i / sourceRate)).toFloat()
        }

        val resampled = AudioDspPipeline.resampleMono(input, sourceRate, targetRate)
        assertEquals(targetRate * durationSec, resampled.size)
        assertTrue(resampled.all { it.isFinite() && it in -1.0f..1.0f })
    }

    @Test
    fun resampleMono_upsamples8kHzTo16kHzWithExactSampleCount() {
        val input = FloatArray(8_000) { i ->
            (0.5 * sin(2.0 * PI * 300.0 * i / 8_000.0)).toFloat()
        }
        val resampled = AudioDspPipeline.resampleMono(input, 8_000, 16_000)
        assertEquals(16_000, resampled.size)
        assertTrue(resampled.all { it.isFinite() })
    }

    @Test
    fun normalization_zeroMeanUnitVarianceHandlesSignalAndFlatSilenceSafely() {
        val signal = floatArrayOf(-0.4f, -0.2f, 0.2f, 0.4f)
        val normalized = AudioDspPipeline.applyNormalization(
            signal,
            WaveformNormalizationMode.ZERO_MEAN_UNIT_VARIANCE
        )
        val mean = normalized.average()
        val variance = normalized.map { (it - mean) * (it - mean) }.average()
        assertEquals(0.0, mean, 1e-4)
        assertEquals(1.0, sqrt(variance), 1e-3)

        // Flat silence must never produce NaN or Infinity
        val silence = FloatArray(100) { 0f }
        val normalizedSilence = AudioDspPipeline.applyNormalization(
            silence,
            WaveformNormalizationMode.ZERO_MEAN_UNIT_VARIANCE
        )
        assertTrue(normalizedSilence.all { it.isFinite() && abs(it) < 1e-5f })
    }

    @Test
    fun segmentWaveform_matchesAasistAndWav2Vec2DocumentedSpecs() {
        // Short 2-second clip at 16kHz (32,000 samples) -> AASIST repeat-pads to [1, 64600]
        val shortClip = FloatArray(32_000) { i -> ((i % 100) / 100f) - 0.5f }
        val aasistSpec = DocumentedModelProfiles.AASIST_LA_16KHZ
        val (aasistSegments, aasistTruncated) = AudioDspPipeline.segmentWaveform(shortClip, aasistSpec)

        assertFalse(aasistTruncated)
        assertEquals(1, aasistSegments.size)
        assertTrue(aasistSegments[0].wasPadded)
        assertArrayEquals(intArrayOf(1, 64_600), aasistSegments[0].shape)
        assertEquals(64_600, aasistSegments[0].values.size)
        assertEquals(shortClip[0], aasistSegments[0].values[32_000], 1e-5f) // Verified repeat pad
        assertNull(AudioDspPipeline.validateSegments(aasistSegments, aasistSpec))

        // Long 8-second clip at 16kHz (128,000 samples) -> Wav2Vec2-XLSR [1, 64000] with 32,000 hop => 3 segments
        val longClip = FloatArray(128_000) { i -> (0.5 * sin(2.0 * PI * 440.0 * i / 16_000.0)).toFloat() }
        val xlsrSpec = DocumentedModelProfiles.WAV2VEC2_XLSR_16KHZ
        val (xlsrSegments, xlsrTruncated) = AudioDspPipeline.segmentWaveform(longClip, xlsrSpec)

        assertFalse(xlsrTruncated)
        assertEquals(3, xlsrSegments.size)
        xlsrSegments.forEach { seg ->
            assertArrayEquals(intArrayOf(1, 64_000), seg.shape)
            assertEquals(64_000, seg.values.size)
        }
        assertNull(AudioDspPipeline.validateSegments(xlsrSegments, xlsrSpec))
    }

    @Test
    fun padSegment_zeroPadAppendsZerosOnly() {
        val padded = AudioDspPipeline.padSegment(
            source = floatArrayOf(0.25f, -0.5f),
            targetLength = 5,
            strategy = SegmentPaddingStrategy.ZERO_PAD
        )
        assertArrayEquals(floatArrayOf(0.25f, -0.5f, 0f, 0f, 0f), padded, 1e-6f)
    }

    @Test
    fun validateSegments_rejectsNanAndMismatchedDimensions() {
        val spec = DocumentedModelProfiles.AASIST_LA_16KHZ
        val badValues = FloatArray(spec.segmentSampleCount) { 0f }
        badValues[10] = Float.NaN

        val nanSegment = AudioTensorSegment(
            segmentIndex = 0,
            startTimeMs = 0L,
            endTimeMs = 4_037L,
            shape = intArrayOf(1, spec.segmentSampleCount),
            values = badValues,
            wasPadded = false
        )
        val nanError = AudioDspPipeline.validateSegments(listOf(nanSegment), spec)
        assertNotNull(nanError)
        assertTrue(nanError!!.contains("NaN"))

        val badShapeSegment = AudioTensorSegment(
            segmentIndex = 0,
            startTimeMs = 0L,
            endTimeMs = 4_037L,
            shape = intArrayOf(1, 16_000),
            values = FloatArray(16_000),
            wasPadded = false
        )
        assertNotNull(AudioDspPipeline.validateSegments(listOf(badShapeSegment), spec))
    }

    @Test
    fun preprocess_fullStreamingPipelinePreparesValidatedTensorsAndReleasesBuffers() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakeDecoder = object : StreamingAudioDecoder {
            override suspend fun decodeStreaming(
                audioFile: ImportedAudioFile,
                maxSourceDurationMs: Long,
                onMetadata: (DecodedAudioMetadata) -> Unit,
                onChunk: suspend (FloatArray, Int) -> Unit
            ) {
                // 2 seconds of stereo 48kHz audio emitted in 4 chunks
                val sourceRate = 48_000
                val channels = 2
                onMetadata(DecodedAudioMetadata(sourceRate, channels, 2_000L))
                val framesPerChunk = 24_000
                repeat(4) { chunkIdx ->
                    val chunk = FloatArray(framesPerChunk * channels) { i ->
                        val frame = chunkIdx * framesPerChunk + (i / channels)
                        (0.4 * sin(2.0 * PI * 440.0 * frame / sourceRate)).toFloat()
                    }
                    onChunk(chunk, chunk.size)
                }
            }
        }

        val engine = DefaultAudioPreprocessingEngine(fakeDecoder, testDispatchers(dispatcher))
        val observedStages = mutableListOf<PreprocessingStage>()

        val result = engine.preprocess(
            audioFile = testAudioFile(durationMs = 2_000L, sampleRateHz = 48_000, channels = 2),
            modelSpec = DocumentedModelProfiles.AASIST_LA_16KHZ,
            onStageChanged = { observedStages.add(it) }
        )

        assertTrue(result is AudioPreprocessingResult.Ready)
        val batch = (result as AudioPreprocessingResult.Ready).tensorBatch
        assertEquals(DocumentedModelProfiles.AASIST_LA_16KHZ.modelId, batch.summary.targetModelId)
        assertEquals(48_000, batch.summary.sourceSampleRateHz)
        assertEquals(16_000, batch.summary.targetSampleRateHz)
        assertEquals(2, batch.summary.sourceChannels)
        assertEquals(1, batch.summary.targetChannels)
        assertEquals("[1, 64600]", batch.summary.tensorShapeDescription)
        assertEquals(1, batch.segments.size)
        assertTrue(observedStages.contains(PreprocessingStage.READING_AUDIO))
        assertTrue(observedStages.contains(PreprocessingStage.PREPARING_AUDIO))
        assertTrue(observedStages.contains(PreprocessingStage.READY_FOR_ANALYSIS))

        // Verify deterministic buffer zeroing on release
        assertFalse(batch.isReleased)
        batch.release()
        assertTrue(batch.isReleased)
        assertTrue(batch.segments[0].values.all { it == 0f })
    }

    @Test
    fun preprocess_rejectsEmptyOrCorruptedStreamWithoutFabricatingData() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val emptyDecoder = object : StreamingAudioDecoder {
            override suspend fun decodeStreaming(
                audioFile: ImportedAudioFile,
                maxSourceDurationMs: Long,
                onMetadata: (DecodedAudioMetadata) -> Unit,
                onChunk: suspend (FloatArray, Int) -> Unit
            ) {
                onMetadata(DecodedAudioMetadata(16_000, 1, 0L))
                // Emits zero samples
            }
        }

        val engine = DefaultAudioPreprocessingEngine(emptyDecoder, testDispatchers(dispatcher))
        val result = engine.preprocess(
            audioFile = testAudioFile(durationMs = null),
            modelSpec = DocumentedModelProfiles.AASIST_LA_16KHZ
        )
        assertTrue(result is AudioPreprocessingResult.Failed)
    }

    @Test
    fun preprocess_honorsCoroutineCancellationSafely() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var cancelledCaught = false

        val slowDecoder = object : StreamingAudioDecoder {
            override suspend fun decodeStreaming(
                audioFile: ImportedAudioFile,
                maxSourceDurationMs: Long,
                onMetadata: (DecodedAudioMetadata) -> Unit,
                onChunk: suspend (FloatArray, Int) -> Unit
            ) {
                onMetadata(DecodedAudioMetadata(16_000, 1, 5_000L))
                repeat(20) {
                    delay(50)
                    onChunk(FloatArray(4_000) { 0.1f }, 4_000)
                }
            }
        }

        val engine = DefaultAudioPreprocessingEngine(slowDecoder, testDispatchers(dispatcher))
        val job = launch(dispatcher) {
            try {
                engine.preprocess(
                    audioFile = testAudioFile(durationMs = 5_000L, sampleRateHz = 16_000, channels = 1),
                    modelSpec = DocumentedModelProfiles.AASIST_LA_16KHZ
                )
            } catch (cancel: CancellationException) {
                cancelledCaught = true
                throw cancel
            }
        }

        testScheduler.advanceTimeBy(120)
        job.cancel("User cancelled audio preparation")
        testScheduler.advanceUntilIdle()

        assertTrue(cancelledCaught)
    }
}
