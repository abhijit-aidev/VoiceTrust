package com.voicetrust.ai.ai

import com.voicetrust.ai.data.audio.PreparedAudioTensorBatch
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import kotlinx.coroutines.flow.StateFlow

enum class ModelReadinessState {
    NOT_LOADED,
    LOADING,
    READY,
    ASSET_MISSING,
    UNSUPPORTED_DEVICE,
    INITIALIZATION_FAILED
}

/**
 * Auditable provenance and deployment metadata for the active anti-spoofing model.
 */
data class InferenceModelMetadata(
    val modelId: String,
    val modelName: String,
    val sourceRepository: String,
    val license: String,
    val runtimeName: String,
    val assetPath: String,
    val trainingDataset: String,
    val knownLimitations: String
)

/**
 * Raw neural network output for a single preprocessed audio segment.
 */
data class SegmentInferenceOutput(
    val segmentIndex: Int,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val spoofLogit: Float,
    val bonaFideLogit: Float,
    val logitMargin: Float,
    val uncalibratedSpoofScore: Float
)

/**
 * Complete, transparent inference result containing raw model logits, per-segment outputs,
 * and an explicit calibration disclaimer (raw model outputs are NOT calibrated fraud probabilities).
 */
data class VoiceInferenceOutput(
    val modelMetadata: InferenceModelMetadata,
    val segmentOutputs: List<SegmentInferenceOutput>,
    val rawSpoofLogit: Float,
    val rawBonaFideLogit: Float,
    val peakLogitMargin: Float,
    val meanLogitMargin: Float,
    val uncalibratedSpoofScore: Float,
    val riskTier: RiskAssessmentTier,
    val aggregationMethod: String,
    val inferenceLatencyMs: Long,
    val isCalibratedProbability: Boolean = false,
    val calibrationDisclaimer: String = DEFAULT_CALIBRATION_DISCLAIMER
) {
    companion object {
        const val DEFAULT_CALIBRATION_DISCLAIMER =
            "Raw acoustic model output from ASVspoof 2019 LA training — not a calibrated probability of fraud. Always verify urgent requests using a trusted callback number."
    }
}

/**
 * Model-ready inference input containing validated float32 tensors shaped to [VoiceInferenceEngine.inputSpec].
 */
data class VoiceInferenceInput(
    val tensorBatch: PreparedAudioTensorBatch
)

/**
 * Structured inference exceptions separating missing assets, unsupported hardware,
 * initialization errors, and runtime execution errors.
 */
sealed class VoiceInferenceException(
    val userTitle: String,
    override val message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

class ModelAssetMissingException(
    val assetPath: String,
    message: String = "Pretrained model asset '$assetPath' is not bundled in this build yet."
) : VoiceInferenceException(
    userTitle = "AI Model Asset Not Bundled",
    message = message
)

class UnsupportedInferenceDeviceException(
    message: String = "This device architecture does not support the bundled ONNX Runtime Mobile binary.",
    cause: Throwable? = null
) : VoiceInferenceException(
    userTitle = "Device Runtime Unsupported",
    message = message,
    cause = cause
)

class ModelInitializationException(
    message: String = "The anti-spoofing model failed to initialize safely.",
    cause: Throwable? = null
) : VoiceInferenceException(
    userTitle = "Model Initialization Failed",
    message = message,
    cause = cause
)

class InferenceExecutionException(
    message: String = "Audio inference failed while executing the anti-spoofing model.",
    cause: Throwable? = null
) : VoiceInferenceException(
    userTitle = "Inference Execution Failed",
    message = message,
    cause = cause
)

/**
 * Inference contract decoupling UI and domain layers from specific on-device ML runtimes.
 */
interface VoiceInferenceEngine {
    val readinessState: StateFlow<ModelReadinessState>
    val inputSpec: AntiSpoofingModelInputSpec
    val modelMetadata: InferenceModelMetadata
    suspend fun initialize()
    suspend fun evaluate(input: VoiceInferenceInput): VoiceInferenceOutput
    fun release()
}
