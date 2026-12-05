package com.voicetrust.ai.data.audio

import com.voicetrust.ai.ai.AntiSpoofingModelInputSpec
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * End-to-end on-device audio preprocessing engine decoupled from Android UI.
 *
 * Stages:
 * 1. Reading audio (validates input metadata & duration guardrails).
 * 2. Decoding audio incrementally via [StreamingAudioDecoder], converting channels and resampling
 *    chunk-by-chunk into a bounded temporary sample buffer (never retaining giant raw multi-channel audio).
 * 3. Preparing audio: model-specified normalization + fixed-window segmentation + documented padding.
 * 4. Validating tensors: verifies shape, sample count, and finite numerical integrity.
 * 5. Guarantees temporary intermediate buffers are zeroed/released on completion, failure, or cancellation.
 */
class DefaultAudioPreprocessingEngine(
    private val streamingDecoder: StreamingAudioDecoder,
    private val dispatchers: DispatcherProvider
) : AudioPreprocessingEngine {

    override suspend fun preprocess(
        audioFile: ImportedAudioFile,
        modelSpec: AntiSpoofingModelInputSpec,
        onStageChanged: (PreprocessingStage) -> Unit
    ): AudioPreprocessingResult = withContext(dispatchers.default) {
        currentCoroutineContext().ensureActive()
        onStageChanged(PreprocessingStage.READING_AUDIO)

        // Pre-validate basic metadata guardrails
        val knownDuration = audioFile.durationMs
        if (knownDuration != null) {
            if (knownDuration > AudioValidationLimits.MAX_DURATION_MS) {
                return@withContext AudioPreprocessingResult.Failed(
                    AudioPreprocessingFailure.ValidationFailed(
                        AudioValidationFailure.RecordingTooLong(
                            durationMs = knownDuration,
                            maxDurationMs = AudioValidationLimits.MAX_DURATION_MS
                        )
                    )
                )
            }
            if (knownDuration in 1L until AudioValidationLimits.MIN_DURATION_MS) {
                return@withContext AudioPreprocessingResult.Failed(
                    AudioPreprocessingFailure.ValidationFailed(
                        AudioValidationFailure.RecordingTooShort(knownDuration)
                    )
                )
            }
        }

        // Compute bounded maximum target sample capacity required for maxSegments
        val maxNeededFrames = modelSpec.segmentSampleCount +
            (modelSpec.maxSegments - 1) * modelSpec.segmentHopSampleCount
        val maxTargetElements = maxNeededFrames * modelSpec.requiredChannels
        val maxSourceDurationMs = min(
            AudioValidationLimits.MAX_DURATION_MS,
            ((maxNeededFrames.toLong() * 1_000L) / modelSpec.requiredSampleRateHz.toLong()) + 2_000L
        )

        val boundedAccumulator = BoundedFloatAccumulator(maxTargetElements)
        var sourceSampleRateHz = audioFile.sampleRateHz ?: modelSpec.requiredSampleRateHz
        var sourceChannels = audioFile.channelCount ?: 1
        var truncatedDuringDecode = false

        try {
            onStageChanged(PreprocessingStage.DECODING_AUDIO)

            streamingDecoder.decodeStreaming(
                audioFile = audioFile,
                maxSourceDurationMs = maxSourceDurationMs,
                onMetadata = { meta ->
                    sourceSampleRateHz = meta.sampleRateHz
                    sourceChannels = meta.channelCount
                },
                onChunk = { interleavedSamples, validLength ->
                    currentCoroutineContext().ensureActive()
                    if (boundedAccumulator.isFull) {
                        truncatedDuringDecode = true
                        return@decodeStreaming
                    }

                    // Stage 4: Channel conversion on the small chunk
                    val channelConverted = AudioDspPipeline.convertChannels(
                        interleavedSamples = interleavedSamples,
                        validLength = validLength,
                        sourceChannels = sourceChannels,
                        targetChannels = modelSpec.requiredChannels
                    )

                    // Stage 5: Resample chunk to exact model sample rate
                    val resampled = AudioDspPipeline.resampleInterleaved(
                        interleaved = channelConverted,
                        channelCount = modelSpec.requiredChannels,
                        sourceRateHz = sourceSampleRateHz,
                        targetRateHz = modelSpec.requiredSampleRateHz
                    )
                    channelConverted.fill(0f)

                    val overflowed = boundedAccumulator.append(resampled)
                    if (overflowed) truncatedDuringDecode = true
                    resampled.fill(0f)
                }
            )

            currentCoroutineContext().ensureActive()

            val targetSamples = boundedAccumulator.toFloatArray()
            if (targetSamples.isEmpty()) {
                return@withContext AudioPreprocessingResult.Failed(
                    AudioPreprocessingFailure.InvalidSignal(
                        "No decodable audio samples were extracted from this file."
                    )
                )
            }

            val totalTargetFrames = targetSamples.size / modelSpec.requiredChannels
            val processedDurationMs = (totalTargetFrames.toLong() * 1_000L) /
                modelSpec.requiredSampleRateHz.toLong()

            if (processedDurationMs < AudioValidationLimits.MIN_DURATION_MS) {
                targetSamples.fill(0f)
                return@withContext AudioPreprocessingResult.Failed(
                    AudioPreprocessingFailure.ValidationFailed(
                        AudioValidationFailure.RecordingTooShort(processedDurationMs)
                    )
                )
            }

            // Stage 6 & 7: Model-documented normalization + segmentation
            onStageChanged(PreprocessingStage.PREPARING_AUDIO)
            currentCoroutineContext().ensureActive()

            val (segments, truncatedBySegmentCap) = AudioDspPipeline.segmentWaveform(
                samples = targetSamples,
                spec = modelSpec
            )
            // Release intermediate flat waveform buffer immediately now that segments exist
            targetSamples.fill(0f)

            // Stage 8: Strict tensor shape & numerical validation
            onStageChanged(PreprocessingStage.VALIDATING_TENSORS)
            currentCoroutineContext().ensureActive()

            val validationError = AudioDspPipeline.validateSegments(segments, modelSpec)
            if (validationError != null) {
                segments.forEach { it.release() }
                return@withContext AudioPreprocessingResult.Failed(
                    AudioPreprocessingFailure.TensorValidationFailed(validationError)
                )
            }

            onStageChanged(PreprocessingStage.READY_FOR_ANALYSIS)

            val summary = PreprocessedAudioSummary(
                sourceDisplayName = audioFile.displayName,
                sourceFormat = audioFile.format,
                sourceSampleRateHz = sourceSampleRateHz,
                sourceChannels = sourceChannels,
                targetModelId = modelSpec.modelId,
                targetModelName = modelSpec.displayName,
                targetSampleRateHz = modelSpec.requiredSampleRateHz,
                targetChannels = modelSpec.requiredChannels,
                normalizationLabel = modelSpec.normalizationMode.name,
                segmentCount = segments.size,
                tensorShapeDescription = modelSpec.shapeDescription(),
                samplesPerSegment = modelSpec.segmentSampleCount,
                totalProcessedDurationMs = processedDurationMs,
                wasTruncatedBySegmentCap = truncatedDuringDecode || truncatedBySegmentCap,
                temporaryBuffersReleased = false
            )

            AudioPreprocessingResult.Ready(
                PreparedAudioTensorBatch(
                    importedFile = audioFile.copy(
                        durationMs = audioFile.durationMs ?: processedDurationMs,
                        sampleRateHz = sourceSampleRateHz,
                        channelCount = sourceChannels
                    ),
                    modelSpec = modelSpec,
                    segments = segments,
                    summary = summary
                )
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            AudioPreprocessingResult.Failed(
                AudioPreprocessingFailure.DecodeFailed(
                    error.message ?: "Failed to decode or preprocess the selected audio file."
                )
            )
        } finally {
            // Stage 10: Always clear temporary working accumulator on exit, error, or cancellation
            boundedAccumulator.clearAndZero()
        }
    }
}

/**
 * Bounded growable float buffer that never exceeds [maxCapacity] elements and zeros memory on cleanup.
 */
private class BoundedFloatAccumulator(
    private val maxCapacity: Int
) {
    private var buffer = FloatArray(min(maxCapacity, 32_768))
    private var size: Int = 0

    val isFull: Boolean get() = size >= maxCapacity

    fun append(chunk: FloatArray): Boolean {
        if (chunk.isEmpty()) return false
        val remaining = maxCapacity - size
        if (remaining <= 0) return true

        val toCopy = min(chunk.size, remaining)
        ensureCapacity(size + toCopy)
        chunk.copyInto(buffer, destinationOffset = size, startIndex = 0, endIndex = toCopy)
        size += toCopy
        return toCopy < chunk.size
    }

    fun toFloatArray(): FloatArray = buffer.copyOf(size)

    fun clearAndZero() {
        buffer.fill(0f)
        size = 0
    }

    private fun ensureCapacity(required: Int) {
        if (required <= buffer.size) return
        val nextCap = min(maxCapacity, maxOf(required, buffer.size * 2))
        val next = FloatArray(nextCap)
        buffer.copyInto(next, destinationOffset = 0, startIndex = 0, endIndex = size)
        buffer.fill(0f)
        buffer = next
    }
}
