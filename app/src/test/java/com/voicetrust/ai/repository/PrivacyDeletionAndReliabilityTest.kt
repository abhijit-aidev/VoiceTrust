package com.voicetrust.ai.repository

import com.voicetrust.ai.ai.AntiSpoofingModelInputSpec
import com.voicetrust.ai.ai.DocumentedModelProfiles
import com.voicetrust.ai.ai.InferenceExecutionException
import com.voicetrust.ai.ai.OnnxAasistVoiceInferenceEngine
import com.voicetrust.ai.ai.OnnxSessionFactory
import com.voicetrust.ai.ai.OnnxSessionRunner
import com.voicetrust.ai.ai.VoiceInferenceInput
import com.voicetrust.ai.data.audio.AudioImportProcessor
import com.voicetrust.ai.data.audio.AudioImportResult
import com.voicetrust.ai.data.audio.AudioPreprocessingEngine
import com.voicetrust.ai.data.audio.AudioPreprocessingResult
import com.voicetrust.ai.data.audio.ImportedAudioFile
import com.voicetrust.ai.data.audio.PreprocessedAudioSummary
import com.voicetrust.ai.data.audio.PreparedAudioTensorBatch
import com.voicetrust.ai.data.audio.PreparedTensorSegment
import com.voicetrust.ai.data.audio.PreprocessingStage
import com.voicetrust.ai.data.audio.SupportedAudioFormat
import com.voicetrust.ai.data.local.AnalysisHistoryStore
import com.voicetrust.ai.data.local.FamilySafeWordMetadata
import com.voicetrust.ai.data.local.FamilySafeWordStore
import com.voicetrust.ai.data.local.LocalConfigurationStore
import com.voicetrust.ai.data.local.UserPreferences
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.services.CallMonitoringStatus
import com.voicetrust.ai.services.CallStateMonitor
import com.voicetrust.ai.services.MonitoringServiceState
import com.voicetrust.ai.theme.ThemeMode
import com.voicetrust.ai.utils.AppResult
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrivacyDeletionAndReliabilityTest {

    private fun testDispatchers(): DispatcherProvider {
        val d = UnconfinedTestDispatcher()
        return object : DispatcherProvider {
            override val main: CoroutineDispatcher = d
            override val io: CoroutineDispatcher = d
            override val default: CoroutineDispatcher = d
        }
    }

    @Test
    fun deleteAllLocalData_erasesHistorySafeWordAndStopsCallMonitor() = runTest {
        var historyCleared = false
        var safeWordErased = false
        var prefsCleared = false
        var monitorStopped = false

        val repo = DefaultVoiceTrustRepository(
            configurationStore = fakeConfigStore(onClear = {
                prefsCleared = true
                AppResult.Success(Unit)
            }),
            analysisHistoryStore = fakeHistoryStore(onClear = {
                historyCleared = true
                AppResult.Success(Unit)
            }),
            familySafeWordStore = fakeSafeWordStore(onErase = {
                safeWordErased = true
                AppResult.Success(Unit)
            }),
            callStateMonitor = fakeCallMonitor(onStop = { monitorStopped = true }),
            audioImportProcessor = unusedImportProcessor(),
            audioPreprocessingEngine = unusedPreprocessingEngine(),
            voiceInferenceEngine = OnnxAasistVoiceInferenceEngine(
                sessionFactory = object : OnnxSessionFactory {
                    override fun createSession(assetPath: String): OnnxSessionRunner =
                        throw UnsupportedOperationException()
                },
                dispatchers = testDispatchers()
            )
        )

        val result = repo.deleteAllLocalData()
        assertTrue(result is AppResult.Success)
        assertTrue(historyCleared)
        assertTrue(safeWordErased)
        assertTrue(prefsCleared)
        assertTrue(monitorStopped)
    }

    @Test
    fun deleteAllLocalData_surfacesStorageErrorsWithoutCrashing() = runTest {
        val repo = DefaultVoiceTrustRepository(
            configurationStore = fakeConfigStore(onClear = { AppResult.Success(Unit) }),
            analysisHistoryStore = fakeHistoryStore(onClear = {
                AppResult.Error("Disk full while clearing history.")
            }),
            familySafeWordStore = fakeSafeWordStore(onErase = { AppResult.Success(Unit) }),
            callStateMonitor = fakeCallMonitor(onStop = {}),
            audioImportProcessor = unusedImportProcessor(),
            audioPreprocessingEngine = unusedPreprocessingEngine(),
            voiceInferenceEngine = OnnxAasistVoiceInferenceEngine(
                sessionFactory = object : OnnxSessionFactory {
                    override fun createSession(assetPath: String): OnnxSessionRunner =
                        throw UnsupportedOperationException()
                },
                dispatchers = testDispatchers()
            )
        )

        val result = repo.deleteAllLocalData()
        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).message.contains("Disk full"))
    }

    @Test
    fun inferenceEngine_rejectsAlreadyReleasedBuffersSafely() = runTest {
        val engine = OnnxAasistVoiceInferenceEngine(
            sessionFactory = object : OnnxSessionFactory {
                override fun createSession(assetPath: String): OnnxSessionRunner =
                    throw UnsupportedOperationException()
            },
            dispatchers = testDispatchers()
        )

        val spec = DocumentedModelProfiles.AASIST_LA_16KHZ
        val values = FloatArray(spec.fixedInputSamples)
        val batch = PreparedAudioTensorBatch(
            importedFile = ImportedAudioFile(
                uriString = "content://test/clip.wav",
                displayName = "clip.wav",
                format = SupportedAudioFormat.WAV,
                mimeType = "audio/wav",
                sizeBytes = 1024L,
                durationMs = 4037L,
                sampleRateHz = 16_000,
                channelCount = 1
            ),
            modelSpec = spec,
            segments = listOf(
                PreparedTensorSegment(
                    segmentIndex = 0,
                    startTimeMs = 0L,
                    endTimeMs = 4037L,
                    shape = spec.expectedSegmentShape,
                    values = values,
                    wasPadded = false
                )
            ),
            summary = PreprocessedAudioSummary(
                modelId = spec.modelId,
                modelDisplayName = spec.displayName,
                sourceSampleRateHz = 16_000,
                sourceChannelCount = 1,
                targetSampleRateHz = 16_000,
                targetChannelCount = 1,
                totalProcessedDurationMs = 4037L,
                segmentCount = 1,
                tensorShapeLabel = "[1, 64600]",
                normalizationSummary = spec.normalization.description,
                buffersReleased = false
            )
        )
        batch.release()

        var caught: Throwable? = null
        try {
            engine.evaluate(VoiceInferenceInput(batch))
        } catch (e: InferenceExecutionException) {
            caught = e
        }
        assertTrue(caught is InferenceExecutionException)
    }

    private fun fakeConfigStore(onClear: () -> AppResult<Unit>) = object : LocalConfigurationStore {
        override val userPreferences: Flow<UserPreferences> = flowOf(UserPreferences())
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setNotificationPermissionAsked(asked: Boolean) {}
        override suspend fun setCallStateDetectionEnabled(enabled: Boolean) {}
        override suspend fun setPhoneStatePermissionAsked(asked: Boolean) {}
        override suspend fun setQuickTileAdded(added: Boolean) {}
        override suspend fun setLastMaintenanceEpochMs(epochMs: Long) {}
        override suspend fun clearAllPreferences(): AppResult<Unit> = onClear()
    }

    private fun fakeHistoryStore(onClear: () -> AppResult<Unit>) = object : AnalysisHistoryStore {
        override val records: Flow<AppResult<List<VoiceAnalysisRecord>>> =
            flowOf(AppResult.Success(emptyList()))
        override fun observeRecordById(recordId: String): Flow<VoiceAnalysisRecord?> = flowOf(null)
        override suspend fun saveRecord(record: VoiceAnalysisRecord): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun deleteRecord(recordId: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun clearAll(): AppResult<Unit> = onClear()
    }

    private fun fakeSafeWordStore(onErase: () -> AppResult<Unit>) = object : FamilySafeWordStore {
        override val metadata: Flow<FamilySafeWordMetadata> = flowOf(FamilySafeWordMetadata())
        override suspend fun savePhrase(rawPhrase: String, nowEpochMs: Long) =
            AppResult.Success(FamilySafeWordMetadata(isEnabled = true, characterLength = rawPhrase.length))
        override suspend fun revealPhrase() = AppResult.Error("Not set")
        override suspend fun disableAndErase(): AppResult<Unit> = onErase()
    }

    private fun fakeCallMonitor(onStop: () -> Unit) = object : CallStateMonitor {
        override val serviceState: StateFlow<MonitoringServiceState> =
            MutableStateFlow(MonitoringServiceState.STOPPED)
        override val callMonitoringStatus: StateFlow<CallMonitoringStatus> =
            MutableStateFlow(CallMonitoringStatus.NOT_ENABLED)
        override fun syncState(isEnabledByUser: Boolean, hasAskedPermissionBefore: Boolean) {}
        override fun stop() = onStop()
    }

    private fun unusedImportProcessor() = object : AudioImportProcessor {
        override suspend fun inspectAndValidate(uriString: String): AudioImportResult =
            throw UnsupportedOperationException()
    }

    private fun unusedPreprocessingEngine() = object : AudioPreprocessingEngine {
        override suspend fun preprocess(
            audioFile: ImportedAudioFile,
            modelSpec: AntiSpoofingModelInputSpec,
            onStageChanged: (PreprocessingStage) -> Unit
        ): AudioPreprocessingResult = throw UnsupportedOperationException()
    }
}
