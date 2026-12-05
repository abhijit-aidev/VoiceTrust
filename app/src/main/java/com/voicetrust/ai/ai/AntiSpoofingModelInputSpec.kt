package com.voicetrust.ai.ai

/**
 * Documented waveform normalization policy required by a specific anti-spoofing model.
 * Never assumed — must come directly from the selected model's specification.
 */
enum class WaveformNormalizationMode {
    /**
     * Standard 16-bit PCM scaled to [-1.0, 1.0] without altering dynamic range
     * (used by AASIST / RawNet2 ASVspoof pipelines).
     */
    PCM16_UNIT_RANGE,

    /**
     * Peak-amplitude normalization to [-1.0, 1.0] (only if documented by the model).
     */
    PEAK_NORMALIZE,

    /**
     * Zero-mean, unit-variance normalization per segment with numerical epsilon
     * (used by Wav2Vec2 / XLSR feature extractors).
     */
    ZERO_MEAN_UNIT_VARIANCE
}

/**
 * Documented padding behavior when an audio clip or final segment is shorter than the model window.
 */
enum class SegmentPaddingStrategy {
    /**
     * Repeat waveform cyclically to fill the exact window length (AASIST `pad()` convention).
     */
    REPEAT_PAD,

    /**
     * Append trailing zeros to fill the exact window length (Wav2Vec2 / Whisper convention).
     */
    ZERO_PAD
}

/**
 * Tensor axis layout required by the selected inference runtime.
 */
enum class AudioTensorLayout {
    /** Shape: [1, segmentSampleCount] (mono batch-major) */
    BATCH_SAMPLES,

    /** Shape: [1, channels, segmentSampleCount] (channel-first) */
    BATCH_CHANNELS_SAMPLES
}

/**
 * Explicit, model-documented input contract consumed by AudioPreprocessingEngine.
 * Keeps preprocessing strictly driven by the selected model's documented requirements.
 */
data class AntiSpoofingModelInputSpec(
    val modelId: String,
    val displayName: String,
    val documentationSource: String,
    val requiredSampleRateHz: Int,
    val requiredChannels: Int,
    val normalizationMode: WaveformNormalizationMode,
    val segmentSampleCount: Int,
    val segmentHopSampleCount: Int,
    val paddingStrategy: SegmentPaddingStrategy,
    val tensorLayout: AudioTensorLayout,
    val maxSegments: Int = 30
) {
    init {
        require(requiredSampleRateHz in 8_000..48_000) {
            "requiredSampleRateHz must be between 8000 and 48000 Hz"
        }
        require(requiredChannels in 1..2) {
            "requiredChannels must be 1 (mono) or 2 (stereo)"
        }
        require(segmentSampleCount > 0) {
            "segmentSampleCount must be positive"
        }
        require(segmentHopSampleCount in 1..segmentSampleCount) {
            "segmentHopSampleCount must be between 1 and segmentSampleCount"
        }
        require(maxSegments in 1..120) {
            "maxSegments must be between 1 and 120"
        }
    }

    val expectedSegmentShape: IntArray
        get() = when (tensorLayout) {
            AudioTensorLayout.BATCH_SAMPLES -> intArrayOf(1, segmentSampleCount)
            AudioTensorLayout.BATCH_CHANNELS_SAMPLES ->
                intArrayOf(1, requiredChannels, segmentSampleCount)
        }

    val expectedElementsPerSegment: Int
        get() = expectedSegmentShape.fold(1) { acc, dim -> acc * dim }

    val segmentDurationSeconds: Float
        get() = segmentSampleCount.toFloat() / requiredSampleRateHz.toFloat()

    fun shapeDescription(): String = expectedSegmentShape.joinToString(prefix = "[", postfix = "]")
}

/**
 * Documented open-research anti-spoofing model input specifications.
 * Used as explicit, auditable contracts — never silently guessed inside DSP code.
 */
object DocumentedModelProfiles {
    /**
     * AASIST (Audio Anti-Spoofing using Integrated Spectro-Temporal Graph Attention Networks,
     * Jung et al., ICASSP 2022 / clovaai/aasist).
     * Documented preprocessing: 16 kHz mono float32 in [-1, 1], 64,600 samples (~4.04s),
     * repeat-padded if shorter than 64,600 samples, tensor shape [1, 64600].
     */
    val AASIST_LA_16KHZ = AntiSpoofingModelInputSpec(
        modelId = "aasist-la-16k",
        displayName = "AASIST (ASVspoof LA · 16 kHz)",
        documentationSource = "Jung et al., ICASSP 2022 (clovaai/aasist)",
        requiredSampleRateHz = 16_000,
        requiredChannels = 1,
        normalizationMode = WaveformNormalizationMode.PCM16_UNIT_RANGE,
        segmentSampleCount = 64_600,
        segmentHopSampleCount = 32_300,
        paddingStrategy = SegmentPaddingStrategy.REPEAT_PAD,
        tensorLayout = AudioTensorLayout.BATCH_SAMPLES,
        maxSegments = 30
    )

    /**
     * Wav2Vec2-XLSR Anti-Spoofing reference profile (Tak et al., Odyssey 2022).
     * Documented preprocessing: 16 kHz mono float32, zero-mean/unit-variance normalized,
     * 64,000 samples (4.00s), zero-padded if shorter, tensor shape [1, 64000].
     */
    val WAV2VEC2_XLSR_16KHZ = AntiSpoofingModelInputSpec(
        modelId = "wav2vec2-xlsr-spoof-16k",
        displayName = "Wav2Vec2-XLSR Spoof (16 kHz)",
        documentationSource = "Tak et al., Odyssey 2022 / HuggingFace Wav2Vec2FeatureExtractor",
        requiredSampleRateHz = 16_000,
        requiredChannels = 1,
        normalizationMode = WaveformNormalizationMode.ZERO_MEAN_UNIT_VARIANCE,
        segmentSampleCount = 64_000,
        segmentHopSampleCount = 32_000,
        paddingStrategy = SegmentPaddingStrategy.ZERO_PAD,
        tensorLayout = AudioTensorLayout.BATCH_SAMPLES,
        maxSegments = 30
    )
}
