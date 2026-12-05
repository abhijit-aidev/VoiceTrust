package com.voicetrust.ai.data.audio

import com.voicetrust.ai.ai.AntiSpoofingModelInputSpec

/**
 * User-visible preprocessing progress stages surfaced safely to UI without leaking DSP internals.
 */
enum class PreprocessingStage(val userLabel: String, val detailLabel: String) {
    READING_AUDIO(
        userLabel = "Reading audio",
        detailLabel = "Validating selected file readability, container format, and guardrails."
    ),
    DECODING_AUDIO(
        userLabel = "Decoding audio",
        detailLabel = "Streaming compressed audio into bounded on-device PCM frames."
    ),
    PREPARING_AUDIO(
        userLabel = "Preparing audio",
        detailLabel = "Converting channels, resampling, normalizing, and segmenting for the model."
    ),
    VALIDATING_TENSORS(
        userLabel = "Validating tensors",
        detailLabel = "Checking tensor dimensions, sample counts, and numerical integrity."
    ),
    READY_FOR_ANALYSIS(
        userLabel = "Ready for analysis",
        detailLabel = "Temporary tensors verified and ready for the voice inference engine."
    )
}

/**
 * One validated float32 input tensor segment prepared for inference.
 * Holds temporary in-memory buffers that are explicitly zeroed when released.
 */
class AudioTensorSegment(
    val segmentIndex: Int,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val shape: IntArray,
    val values: FloatArray,
    val wasPadded: Boolean
) {
    val elementCount: Int get() = values.size

    fun release() {
        values.fill(0f)
    }
}

/**
 * Lightweight, immutable metadata summary that survives after temporary tensor buffers are released.
 * Ensures UI can report exact verified preprocessing facts without retaining raw audio samples.
 */
data class PreprocessedAudioSummary(
    val sourceDisplayName: String,
    val sourceFormat: SupportedAudioFormat,
    val sourceSampleRateHz: Int,
    val sourceChannels: Int,
    val targetModelId: String,
    val targetModelName: String,
    val targetSampleRateHz: Int,
    val targetChannels: Int,
    val normalizationLabel: String,
    val segmentCount: Int,
    val tensorShapeDescription: String,
    val samplesPerSegment: Int,
    val totalProcessedDurationMs: Long,
    val wasTruncatedBySegmentCap: Boolean,
    val temporaryBuffersReleased: Boolean = false
)

/**
 * Complete validated tensor batch handed to VoiceInferenceEngine.
 * Always call release() in a finally block after inference completes, fails, or is cancelled.
 */
class PreparedAudioTensorBatch(
    val importedFile: ImportedAudioFile,
    val modelSpec: AntiSpoofingModelInputSpec,
    val segments: List<AudioTensorSegment>,
    val summary: PreprocessedAudioSummary
) {
    @Volatile
    private var released: Boolean = false

    val isReleased: Boolean get() = released

    fun release() {
        if (released) return
        released = true
        segments.forEach { it.release() }
    }

    fun summaryAfterRelease(): PreprocessedAudioSummary =
        summary.copy(temporaryBuffersReleased = true)
}

/**
 * Explicit preprocessing failure reasons — never masked with synthetic or random fallback buffers.
 */
sealed interface AudioPreprocessingFailure {
    val title: String
    val message: String

    data class ValidationFailed(val failure: AudioValidationFailure) : AudioPreprocessingFailure {
        override val title: String = failure.title
        override val message: String = failure.message
    }

    data class DecodeFailed(override val message: String) : AudioPreprocessingFailure {
        override val title: String = "Audio Decoding Failed"
    }

    data class InvalidSignal(override val message: String) : AudioPreprocessingFailure {
        override val title: String = "Invalid Audio Signal"
    }

    data class TensorValidationFailed(override val message: String) : AudioPreprocessingFailure {
        override val title: String = "Tensor Validation Failed"
    }
}

sealed interface AudioPreprocessingResult {
    data class Ready(val tensorBatch: PreparedAudioTensorBatch) : AudioPreprocessingResult
    data class Failed(val failure: AudioPreprocessingFailure) : AudioPreprocessingResult
}

/**
 * Stream-oriented decoded PCM chunk emitted incrementally by an audio decoder.
 */
data class DecodedAudioMetadata(
    val sampleRateHz: Int,
    val channelCount: Int,
    val estimatedDurationMs: Long?
)

interface StreamingAudioDecoder {
    /**
     * Streams decoded 16-bit interleaved PCM chunks (normalized to [-1f, 1f]) to [onChunk]
     * without holding the full compressed or uncompressed file in memory.
     * Implementations must honor Coroutine cancellation via ensureActive().
     */
    suspend fun decodeStreaming(
        audioFile: ImportedAudioFile,
        maxSourceDurationMs: Long,
        onMetadata: (DecodedAudioMetadata) -> Unit,
        onChunk: suspend (interleavedSamples: FloatArray, validLength: Int) -> Unit
    )
}

interface AudioPreprocessingEngine {
    suspend fun preprocess(
        audioFile: ImportedAudioFile,
        modelSpec: AntiSpoofingModelInputSpec,
        onStageChanged: (PreprocessingStage) -> Unit = {}
    ): AudioPreprocessingResult
}
