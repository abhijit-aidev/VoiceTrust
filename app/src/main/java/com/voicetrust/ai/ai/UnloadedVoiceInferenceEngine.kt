package com.voicetrust.ai.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fallback stub engine kept for preview/testing scenarios when no ONNX session factory is bound.
 * Never returns fabricated risk tiers or synthetic probabilities.
 */
class UnloadedVoiceInferenceEngine(
    override val inputSpec: AntiSpoofingModelInputSpec = DocumentedModelProfiles.AASIST_LA_16KHZ,
    override val modelMetadata: InferenceModelMetadata = OnnxAasistVoiceInferenceEngine.AASIST_DEFAULT_METADATA
) : VoiceInferenceEngine {

    private val _readinessState = MutableStateFlow(ModelReadinessState.ASSET_MISSING)
    override val readinessState: StateFlow<ModelReadinessState> = _readinessState.asStateFlow()

    override suspend fun initialize() {
        _readinessState.value = ModelReadinessState.ASSET_MISSING
    }

    override suspend fun evaluate(input: VoiceInferenceInput): VoiceInferenceOutput {
        throw ModelAssetMissingException(
            assetPath = modelMetadata.assetPath,
            message = "Audio tensors (${input.tensorBatch.summary.segmentCount}x ${input.tensorBatch.summary.tensorShapeDescription}) passed validation for ${inputSpec.displayName}, but '${modelMetadata.assetPath}' is not bundled yet."
        )
    }

    override fun release() {
        _readinessState.value = ModelReadinessState.ASSET_MISSING
    }
}
