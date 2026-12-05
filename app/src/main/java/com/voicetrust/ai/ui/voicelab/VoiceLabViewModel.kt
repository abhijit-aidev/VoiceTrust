package com.voicetrust.ai.ui.voicelab

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicetrust.ai.ai.AntiSpoofingModelInputSpec
import com.voicetrust.ai.ai.InferenceModelMetadata
import com.voicetrust.ai.ai.VoiceInferenceOutput
import com.voicetrust.ai.data.audio.AudioImportResult
import com.voicetrust.ai.data.audio.AudioPlaybackState
import com.voicetrust.ai.data.audio.AudioPreprocessingResult
import com.voicetrust.ai.data.audio.AudioPreviewPlayer
import com.voicetrust.ai.data.audio.AudioValidationFailure
import com.voicetrust.ai.data.audio.ImportedAudioFile
import com.voicetrust.ai.data.audio.PreprocessedAudioSummary
import com.voicetrust.ai.data.audio.PreprocessingStage
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.repository.VoiceAnalysisExecutionResult
import com.voicetrust.ai.repository.VoiceTrustRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Simple 4-step workflow for Voice Lab: Select -> Preview -> Analyze -> Result.
 */
enum class VoiceLabStep(val stepNumber: Int, val label: String) {
    SELECT(1, "Select"),
    PREVIEW(2, "Preview"),
    ANALYZE(3, "Analyze"),
    RESULT(4, "Result")
}

sealed interface VoiceLabStage {
    data object Idle : VoiceLabStage
    data object Importing : VoiceLabStage
    data class Preprocessing(val stage: PreprocessingStage) : VoiceLabStage
    data object RunningInference : VoiceLabStage
    data class Completed(
        val record: VoiceAnalysisRecord,
        val inferenceOutput: VoiceInferenceOutput,
        val summary: PreprocessedAudioSummary
    ) : VoiceLabStage
    data class ModelAssetRequired(
        val summary: PreprocessedAudioSummary,
        val metadata: InferenceModelMetadata,
        val explanation: String
    ) : VoiceLabStage
    data class Failed(val title: String, val message: String) : VoiceLabStage
}

data class VoiceLabUiState(
    val selectedAudio: ImportedAudioFile? = null,
    val validationFailure: AudioValidationFailure? = null,
    val statusNotice: String? = null,
    val stage: VoiceLabStage = VoiceLabStage.Idle,
    val playback: AudioPlaybackState = AudioPlaybackState(),
    val targetModelSpec: AntiSpoofingModelInputSpec? = null,
    val modelMetadata: InferenceModelMetadata? = null
) {
    val isBusy: Boolean
        get() = stage is VoiceLabStage.Importing ||
            stage is VoiceLabStage.Preprocessing ||
            stage is VoiceLabStage.RunningInference

    val currentStep: VoiceLabStep
        get() = when {
            stage is VoiceLabStage.Completed || stage is VoiceLabStage.ModelAssetRequired ->
                VoiceLabStep.RESULT
            stage is VoiceLabStage.Preprocessing || stage is VoiceLabStage.RunningInference ->
                VoiceLabStep.ANALYZE
            selectedAudio != null ->
                VoiceLabStep.PREVIEW
            else ->
                VoiceLabStep.SELECT
        }
}

class VoiceLabViewModel(
    private val repository: VoiceTrustRepository,
    private val audioPreviewPlayer: AudioPreviewPlayer
) : ViewModel() {

    private data class InternalLabState(
        val selectedAudio: ImportedAudioFile? = null,
        val validationFailure: AudioValidationFailure? = null,
        val statusNotice: String? = null,
        val stage: VoiceLabStage = VoiceLabStage.Idle
    )

    private val internalState = MutableStateFlow(InternalLabState())
    private var activeAnalysisJob: Job? = null

    val uiState: StateFlow<VoiceLabUiState> = combine(
        internalState,
        audioPreviewPlayer.playbackState
    ) { internal, playback ->
        VoiceLabUiState(
            selectedAudio = internal.selectedAudio,
            validationFailure = internal.validationFailure,
            statusNotice = internal.statusNotice,
            stage = internal.stage,
            playback = playback,
            targetModelSpec = repository.activeModelInputSpec,
            modelMetadata = repository.activeModelMetadata
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = VoiceLabUiState(
            targetModelSpec = repository.activeModelInputSpec,
            modelMetadata = repository.activeModelMetadata
        )
    )

    fun onAudioDocumentPicked(uriString: String?) {
        if (uriString.isNullOrBlank()) {
            onAudioPickerCancelled()
            return
        }
        if (uiState.value.isBusy) return

        audioPreviewPlayer.stop()
        internalState.update {
            it.copy(
                validationFailure = null,
                statusNotice = null,
                stage = VoiceLabStage.Importing
            )
        }

        viewModelScope.launch {
            when (val result = repository.inspectAndValidateAudio(uriString)) {
                is AudioImportResult.Valid -> {
                    audioPreviewPlayer.load(
                        uriString = result.audioFile.uriString,
                        fallbackDurationMs = result.audioFile.durationMs
                    )
                    internalState.value = InternalLabState(
                        selectedAudio = result.audioFile,
                        validationFailure = null,
                        statusNotice = null,
                        stage = VoiceLabStage.Idle
                    )
                }
                is AudioImportResult.Invalid -> {
                    audioPreviewPlayer.stop()
                    internalState.value = InternalLabState(
                        selectedAudio = null,
                        validationFailure = result.failure,
                        statusNotice = null,
                        stage = VoiceLabStage.Idle
                    )
                }
            }
        }
    }

    fun onAudioPickerCancelled() {
        internalState.update { current ->
            current.copy(
                statusNotice = if (current.selectedAudio == null) {
                    "Audio selection cancelled. Tap Choose Audio whenever you are ready."
                } else {
                    "Selection cancelled. Your current audio clip remains loaded."
                }
            )
        }
    }

    fun onTogglePlayback() {
        if (uiState.value.isBusy || uiState.value.selectedAudio == null) return
        audioPreviewPlayer.togglePlayPause()
    }

    fun onSeekPlayback(positionMs: Long) {
        if (uiState.value.isBusy || uiState.value.selectedAudio == null) return
        audioPreviewPlayer.seekTo(positionMs)
    }

    fun onClearSelection() {
        if (uiState.value.isBusy) return
        audioPreviewPlayer.stop()
        internalState.value = InternalLabState()
    }

    fun onCancelAnalysisClicked() {
        val job = activeAnalysisJob ?: return
        if (!job.isActive) return
        job.cancel(CancellationException("Cancelled by user"))
        activeAnalysisJob = null
        internalState.update {
            it.copy(
                stage = VoiceLabStage.Idle,
                statusNotice = "Signal Scan cancelled. Temporary audio buffers were cleared."
            )
        }
    }

    fun onAnalyzeVoiceClicked() {
        val currentState = uiState.value
        val audioFile = currentState.selectedAudio ?: return
        if (currentState.isBusy) return

        audioPreviewPlayer.stop()
        internalState.update {
            it.copy(
                validationFailure = null,
                statusNotice = null,
                stage = VoiceLabStage.Preprocessing(PreprocessingStage.READING_AUDIO)
            )
        }

        activeAnalysisJob = viewModelScope.launch {
            try {
                val prepResult = repository.preprocessAudioForModel(
                    audioFile = audioFile,
                    onStageChanged = { progressStage ->
                        internalState.update { current ->
                            current.copy(stage = VoiceLabStage.Preprocessing(progressStage))
                        }
                    }
                )

                when (prepResult) {
                    is AudioPreprocessingResult.Failed -> {
                        internalState.update {
                            it.copy(
                                stage = VoiceLabStage.Failed(
                                    title = prepResult.failure.title,
                                    message = prepResult.failure.message
                                )
                            )
                        }
                    }
                    is AudioPreprocessingResult.Ready -> {
                        val tensorBatch = prepResult.tensorBatch
                        internalState.update {
                            it.copy(
                                selectedAudio = tensorBatch.importedFile,
                                stage = VoiceLabStage.RunningInference
                            )
                        }
                        when (val outcome = repository.evaluatePreparedTensors(tensorBatch)) {
                            is VoiceAnalysisExecutionResult.Completed -> {
                                internalState.update {
                                    it.copy(
                                        stage = VoiceLabStage.Completed(
                                            record = outcome.record,
                                            inferenceOutput = outcome.output,
                                            summary = outcome.summary
                                        )
                                    )
                                }
                            }
                            is VoiceAnalysisExecutionResult.ModelAssetMissing -> {
                                internalState.update {
                                    it.copy(
                                        stage = VoiceLabStage.ModelAssetRequired(
                                            summary = outcome.summary,
                                            metadata = outcome.metadata,
                                            explanation = outcome.reason
                                        )
                                    )
                                }
                            }
                            is VoiceAnalysisExecutionResult.Failed -> {
                                internalState.update {
                                    it.copy(
                                        stage = VoiceLabStage.Failed(
                                            title = outcome.title,
                                            message = outcome.message
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (cancel: CancellationException) {
                internalState.update {
                    it.copy(
                        stage = VoiceLabStage.Idle,
                        statusNotice = "Signal Scan cancelled. Temporary audio buffers were cleared."
                    )
                }
                throw cancel
            } finally {
                activeAnalysisJob = null
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeAnalysisJob?.cancel()
        audioPreviewPlayer.release()
    }

    companion object {
        fun provideFactory(
            repository: VoiceTrustRepository,
            audioPreviewPlayerFactory: () -> AudioPreviewPlayer
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(VoiceLabViewModel::class.java)) {
                    return VoiceLabViewModel(repository, audioPreviewPlayerFactory()) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
