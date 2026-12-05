package com.voicetrust.ai.repository

import com.voicetrust.ai.ai.AntiSpoofingModelInputSpec
import com.voicetrust.ai.ai.InferenceModelMetadata
import com.voicetrust.ai.ai.ModelAssetMissingException
import com.voicetrust.ai.ai.ModelReadinessState
import com.voicetrust.ai.ai.VoiceInferenceEngine
import com.voicetrust.ai.ai.VoiceInferenceException
import com.voicetrust.ai.ai.VoiceInferenceInput
import com.voicetrust.ai.ai.VoiceInferenceOutput
import com.voicetrust.ai.data.audio.AudioImportProcessor
import com.voicetrust.ai.data.audio.AudioImportResult
import com.voicetrust.ai.data.audio.AudioPreprocessingEngine
import com.voicetrust.ai.data.audio.AudioPreprocessingResult
import com.voicetrust.ai.data.audio.ImportedAudioFile
import com.voicetrust.ai.data.audio.PreprocessedAudioSummary
import com.voicetrust.ai.data.audio.PreparedAudioTensorBatch
import com.voicetrust.ai.data.audio.PreprocessingStage
import com.voicetrust.ai.data.local.AnalysisHistoryStore
import com.voicetrust.ai.data.local.FamilySafeWordMetadata
import com.voicetrust.ai.data.local.FamilySafeWordStore
import com.voicetrust.ai.data.local.LocalConfigurationStore
import com.voicetrust.ai.data.local.SafetyTipsCatalog
import com.voicetrust.ai.data.local.UserPreferences
import com.voicetrust.ai.domain.RiskAssessmentEngine
import com.voicetrust.ai.domain.model.SafetyTip
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.notifications.VoiceTrustNotificationEvent
import com.voicetrust.ai.notifications.VoiceTrustNotificationManager
import com.voicetrust.ai.services.CallMonitoringStatus
import com.voicetrust.ai.services.CallStateMonitor
import com.voicetrust.ai.services.MonitoringServiceState
import com.voicetrust.ai.theme.ThemeMode
import com.voicetrust.ai.utils.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

/**
 * Snapshot of real system-level module readiness without simulated detections.
 */
data class FoundationRuntimeState(
    val isAppInitialized: Boolean = true,
    val inferenceReadiness: ModelReadinessState = ModelReadinessState.NOT_LOADED,
    val monitoringServiceState: MonitoringServiceState = MonitoringServiceState.STOPPED,
    val callMonitoringStatus: CallMonitoringStatus = CallMonitoringStatus.NOT_ENABLED
)

/**
 * Honest outcome of passing validated, model-shaped audio tensors to VoiceInferenceEngine.
 * Temporary raw audio buffers are released before returning to the presentation layer.
 */
sealed interface VoiceAnalysisExecutionResult {
    data class Completed(
        val record: VoiceAnalysisRecord,
        val output: VoiceInferenceOutput,
        val summary: PreprocessedAudioSummary
    ) : VoiceAnalysisExecutionResult

    data class ModelAssetMissing(
        val summary: PreprocessedAudioSummary,
        val metadata: InferenceModelMetadata,
        val reason: String
    ) : VoiceAnalysisExecutionResult

    data class Failed(
        val title: String,
        val message: String,
        val failedRecord: VoiceAnalysisRecord? = null
    ) : VoiceAnalysisExecutionResult
}

interface VoiceTrustRepository {
    val runtimeState: Flow<FoundationRuntimeState>
    val userPreferences: Flow<UserPreferences>
    val analysisHistory: Flow<AppResult<List<VoiceAnalysisRecord>>>
    val familySafeWordMetadata: Flow<FamilySafeWordMetadata>
    val activeModelInputSpec: AntiSpoofingModelInputSpec
    val activeModelMetadata: InferenceModelMetadata
    fun getSafetyTips(): List<SafetyTip>
    fun observeAnalysisRecord(recordId: String): Flow<VoiceAnalysisRecord?>
    fun syncCallStateMonitor(isEnabledByUser: Boolean, hasAskedPermissionBefore: Boolean)
    fun stopCallStateMonitor()
    suspend fun inspectAndValidateAudio(uriString: String): AudioImportResult
    suspend fun preprocessAudioForModel(
        audioFile: ImportedAudioFile,
        onStageChanged: (PreprocessingStage) -> Unit
    ): AudioPreprocessingResult
    suspend fun evaluatePreparedTensors(
        tensorBatch: PreparedAudioTensorBatch
    ): VoiceAnalysisExecutionResult
    suspend fun saveAnalysisRecord(record: VoiceAnalysisRecord): AppResult<Unit>
    suspend fun deleteAnalysisRecord(recordId: String): AppResult<Unit>
    suspend fun clearAnalysisHistory(): AppResult<Unit>
    suspend fun saveFamilySafeWord(phrase: String): AppResult<FamilySafeWordMetadata>
    suspend fun revealFamilySafeWord(): AppResult<String>
    suspend fun disableFamilySafeWord(): AppResult<Unit>
    suspend fun deleteAllLocalData(): AppResult<Unit>
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setNotificationPermissionAsked(asked: Boolean)
    suspend fun setCallStateDetectionEnabled(enabled: Boolean)
    suspend fun setPhoneStatePermissionAsked(asked: Boolean)
    suspend fun setQuickTileAdded(added: Boolean)
}

class DefaultVoiceTrustRepository(
    private val configurationStore: LocalConfigurationStore,
    private val analysisHistoryStore: AnalysisHistoryStore,
    private val familySafeWordStore: FamilySafeWordStore? = null,
    private val callStateMonitor: CallStateMonitor,
    private val audioImportProcessor: AudioImportProcessor,
    private val audioPreprocessingEngine: AudioPreprocessingEngine,
    private val voiceInferenceEngine: VoiceInferenceEngine,
    private val notificationManager: VoiceTrustNotificationManager? = null,
    private val onRequestTileRefresh: () -> Unit = {}
) : VoiceTrustRepository {
    override val runtimeState: Flow<FoundationRuntimeState> = combine(
        voiceInferenceEngine.readinessState,
        callStateMonitor.serviceState,
        callStateMonitor.callMonitoringStatus
    ) { inferenceState, serviceState, callStatus ->
        FoundationRuntimeState(
            isAppInitialized = true,
            inferenceReadiness = inferenceState,
            monitoringServiceState = serviceState,
            callMonitoringStatus = callStatus
        )
    }

    override val userPreferences: Flow<UserPreferences> = configurationStore.userPreferences
    override val analysisHistory: Flow<AppResult<List<VoiceAnalysisRecord>>> =
        analysisHistoryStore.records
    override val familySafeWordMetadata: Flow<FamilySafeWordMetadata> =
        familySafeWordStore?.metadata ?: flowOf(FamilySafeWordMetadata())
    override val activeModelInputSpec: AntiSpoofingModelInputSpec
        get() = voiceInferenceEngine.inputSpec
    override val activeModelMetadata: InferenceModelMetadata
        get() = voiceInferenceEngine.modelMetadata

    override fun getSafetyTips(): List<SafetyTip> = SafetyTipsCatalog.tips

    override fun observeAnalysisRecord(recordId: String): Flow<VoiceAnalysisRecord?> =
        analysisHistoryStore.observeRecordById(recordId)

    override fun syncCallStateMonitor(isEnabledByUser: Boolean, hasAskedPermissionBefore: Boolean) {
        callStateMonitor.syncState(
            isEnabledByUser = isEnabledByUser,
            hasAskedPermissionBefore = hasAskedPermissionBefore
        )
    }

    override fun stopCallStateMonitor() {
        callStateMonitor.stop()
    }

    override suspend fun inspectAndValidateAudio(uriString: String): AudioImportResult {
        return audioImportProcessor.inspectAndValidate(uriString)
    }

    override suspend fun preprocessAudioForModel(
        audioFile: ImportedAudioFile,
        onStageChanged: (PreprocessingStage) -> Unit
    ): AudioPreprocessingResult {
        return audioPreprocessingEngine.preprocess(
            audioFile = audioFile,
            modelSpec = voiceInferenceEngine.inputSpec,
            onStageChanged = onStageChanged
        )
    }

    override suspend fun evaluatePreparedTensors(
        tensorBatch: PreparedAudioTensorBatch
    ): VoiceAnalysisExecutionResult {
        return try {
            val inferenceOutput = voiceInferenceEngine.evaluate(
                VoiceInferenceInput(tensorBatch = tensorBatch)
            )
            val releasedSummary = tensorBatch.summaryAfterRelease()
            val record = RiskAssessmentEngine.buildExplainableRecord(
                id = UUID.randomUUID().toString(),
                sourceDisplayName = tensorBatch.importedFile.displayName,
                analyzedAtEpochMs = System.currentTimeMillis(),
                output = inferenceOutput,
                summary = releasedSummary
            )
            // Persist history metadata safely without breaking the user's result screen if disk is full
            analysisHistoryStore.saveRecord(record)
            notificationManager?.notifyEvent(
                VoiceTrustNotificationEvent.AnalysisCompleted(
                    recordId = record.id,
                    riskTier = record.riskTier,
                    analysisStatus = record.analysisStatus
                )
            )
            VoiceAnalysisExecutionResult.Completed(
                record = record,
                output = inferenceOutput,
                summary = releasedSummary
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (missing: ModelAssetMissingException) {
            // Do NOT send notifications or fabricate history entries when the model asset is absent
            VoiceAnalysisExecutionResult.ModelAssetMissing(
                summary = tensorBatch.summaryAfterRelease(),
                metadata = voiceInferenceEngine.modelMetadata,
                reason = missing.message
            )
        } catch (inferenceError: VoiceInferenceException) {
            val failedRecord = RiskAssessmentEngine.buildFailedRecord(
                id = UUID.randomUUID().toString(),
                sourceDisplayName = tensorBatch.importedFile.displayName,
                analyzedAtEpochMs = System.currentTimeMillis(),
                durationSeconds = (tensorBatch.summary.totalProcessedDurationMs / 1_000L).toInt(),
                modelName = voiceInferenceEngine.modelMetadata.modelName,
                failureTitle = inferenceError.userTitle,
                failureMessage = inferenceError.message
            )
            analysisHistoryStore.saveRecord(failedRecord)
            notificationManager?.notifyEvent(
                VoiceTrustNotificationEvent.AnalysisCompleted(
                    recordId = failedRecord.id,
                    riskTier = failedRecord.riskTier,
                    analysisStatus = failedRecord.analysisStatus
                )
            )
            VoiceAnalysisExecutionResult.Failed(
                title = inferenceError.userTitle,
                message = inferenceError.message,
                failedRecord = failedRecord
            )
        } catch (error: Exception) {
            val message = error.message
                ?: "Voice analysis failed unexpectedly. Choose another clip or retry."
            val failedRecord = RiskAssessmentEngine.buildFailedRecord(
                id = UUID.randomUUID().toString(),
                sourceDisplayName = tensorBatch.importedFile.displayName,
                analyzedAtEpochMs = System.currentTimeMillis(),
                durationSeconds = (tensorBatch.summary.totalProcessedDurationMs / 1_000L).toInt(),
                modelName = voiceInferenceEngine.modelMetadata.modelName,
                failureTitle = "Analysis Failed",
                failureMessage = message
            )
            analysisHistoryStore.saveRecord(failedRecord)
            VoiceAnalysisExecutionResult.Failed(
                title = "Analysis Failed",
                message = message,
                failedRecord = failedRecord
            )
        } finally {
            // Stage 10: Always release and zero temporary float tensor buffers
            tensorBatch.release()
        }
    }

    override suspend fun saveAnalysisRecord(record: VoiceAnalysisRecord): AppResult<Unit> {
        return analysisHistoryStore.saveRecord(record)
    }

    override suspend fun deleteAnalysisRecord(recordId: String): AppResult<Unit> {
        return analysisHistoryStore.deleteRecord(recordId)
    }

    override suspend fun clearAnalysisHistory(): AppResult<Unit> {
        return analysisHistoryStore.clearAll()
    }

    override suspend fun saveFamilySafeWord(phrase: String): AppResult<FamilySafeWordMetadata> {
        val store = familySafeWordStore
            ?: return AppResult.Error("Family Safe Word storage is unavailable in this environment.")
        return store.savePhrase(phrase)
    }

    override suspend fun revealFamilySafeWord(): AppResult<String> {
        val store = familySafeWordStore
            ?: return AppResult.Error("Family Safe Word storage is unavailable in this environment.")
        return store.revealPhrase()
    }

    override suspend fun disableFamilySafeWord(): AppResult<Unit> {
        val store = familySafeWordStore ?: return AppResult.Success(Unit)
        return store.disableAndErase()
    }

    override suspend fun deleteAllLocalData(): AppResult<Unit> {
        val failures = mutableListOf<String>()

        val historyResult = analysisHistoryStore.clearAll()
        if (historyResult is AppResult.Error) {
            failures += historyResult.message
        }

        if (familySafeWordStore != null) {
            val safeWordResult = familySafeWordStore.disableAndErase()
            if (safeWordResult is AppResult.Error) {
                failures += safeWordResult.message
            }
        }

        callStateMonitor.stop()
        val prefsResult = configurationStore.clearAllPreferences()
        if (prefsResult is AppResult.Error) {
            failures += prefsResult.message
        }

        onRequestTileRefresh()

        return if (failures.isEmpty()) {
            AppResult.Success(Unit)
        } else {
            AppResult.Error(failures.joinToString(" "))
        }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        configurationStore.setOnboardingCompleted(completed)
        onRequestTileRefresh()
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        configurationStore.setThemeMode(mode)
    }

    override suspend fun setNotificationPermissionAsked(asked: Boolean) {
        configurationStore.setNotificationPermissionAsked(asked)
    }

    override suspend fun setCallStateDetectionEnabled(enabled: Boolean) {
        configurationStore.setCallStateDetectionEnabled(enabled)
        notificationManager?.notifyEvent(
            VoiceTrustNotificationEvent.ProtectionFeatureChanged(
                featureName = "Call-State Detection",
                enabled = enabled
            )
        )
        onRequestTileRefresh()
    }

    override suspend fun setPhoneStatePermissionAsked(asked: Boolean) {
        configurationStore.setPhoneStatePermissionAsked(asked)
        onRequestTileRefresh()
    }

    override suspend fun setQuickTileAdded(added: Boolean) {
        configurationStore.setQuickTileAdded(added)
        onRequestTileRefresh()
    }
}
