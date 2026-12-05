package com.voicetrust.ai

import android.content.Context
import com.voicetrust.ai.ai.AndroidOrtSessionFactory
import com.voicetrust.ai.ai.OnnxAasistVoiceInferenceEngine
import com.voicetrust.ai.ai.VoiceInferenceEngine
import com.voicetrust.ai.data.audio.AndroidAudioImportProcessor
import com.voicetrust.ai.data.audio.AndroidAudioPreviewPlayer
import com.voicetrust.ai.data.audio.AndroidMediaCodecStreamingDecoder
import com.voicetrust.ai.data.audio.AudioImportProcessor
import com.voicetrust.ai.data.audio.AudioPreprocessingEngine
import com.voicetrust.ai.data.audio.AudioPreviewPlayer
import com.voicetrust.ai.data.audio.DefaultAudioPreprocessingEngine
import com.voicetrust.ai.data.audio.StreamingAudioDecoder
import com.voicetrust.ai.data.local.AnalysisHistoryStore
import com.voicetrust.ai.data.local.DataStoreConfigurationStore
import com.voicetrust.ai.data.local.DataStoreFamilySafeWordStore
import com.voicetrust.ai.data.local.FamilySafeWordStore
import com.voicetrust.ai.data.local.LocalConfigurationStore
import com.voicetrust.ai.data.local.RoomAnalysisHistoryStore
import com.voicetrust.ai.data.local.db.VoiceTrustDatabase
import com.voicetrust.ai.data.security.AndroidKeystoreSafeWordCipher
import com.voicetrust.ai.notifications.AndroidVoiceTrustNotificationManager
import com.voicetrust.ai.notifications.VoiceTrustNotificationManager
import com.voicetrust.ai.repository.DefaultVoiceTrustRepository
import com.voicetrust.ai.repository.VoiceTrustRepository
import com.voicetrust.ai.services.AndroidCallStateMonitor
import com.voicetrust.ai.services.CallStateMonitor
import com.voicetrust.ai.services.QuickTileHelper
import com.voicetrust.ai.utils.DefaultDispatcherProvider
import com.voicetrust.ai.utils.DispatcherProvider

/**
 * Lightweight app-level dependency container wired in VoiceTrustApplication.
 */
interface AppContainer {
    val dispatchers: DispatcherProvider
    val configurationStore: LocalConfigurationStore
    val database: VoiceTrustDatabase
    val analysisHistoryStore: AnalysisHistoryStore
    val familySafeWordStore: FamilySafeWordStore
    val callStateMonitor: CallStateMonitor
    val notificationManager: VoiceTrustNotificationManager
    val audioImportProcessor: AudioImportProcessor
    val streamingAudioDecoder: StreamingAudioDecoder
    val audioPreprocessingEngine: AudioPreprocessingEngine
    val voiceInferenceEngine: VoiceInferenceEngine
    val voiceTrustRepository: VoiceTrustRepository
    fun createAudioPreviewPlayer(): AudioPreviewPlayer
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext
    override val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
    override val configurationStore: LocalConfigurationStore =
        DataStoreConfigurationStore(appContext)
    override val database: VoiceTrustDatabase =
        VoiceTrustDatabase.create(appContext)
    override val analysisHistoryStore: AnalysisHistoryStore =
        RoomAnalysisHistoryStore(database.analysisReportDao())
    override val familySafeWordStore: FamilySafeWordStore =
        DataStoreFamilySafeWordStore(
            context = appContext,
            cipher = AndroidKeystoreSafeWordCipher()
        )
    override val callStateMonitor: CallStateMonitor =
        AndroidCallStateMonitor(appContext)
    override val notificationManager: VoiceTrustNotificationManager =
        AndroidVoiceTrustNotificationManager(appContext)
    override val audioImportProcessor: AudioImportProcessor =
        AndroidAudioImportProcessor(appContext, dispatchers)
    override val streamingAudioDecoder: StreamingAudioDecoder =
        AndroidMediaCodecStreamingDecoder(appContext, dispatchers)
    override val audioPreprocessingEngine: AudioPreprocessingEngine =
        DefaultAudioPreprocessingEngine(streamingAudioDecoder, dispatchers)
    override val voiceInferenceEngine: VoiceInferenceEngine =
        OnnxAasistVoiceInferenceEngine(
            sessionFactory = AndroidOrtSessionFactory(appContext),
            dispatchers = dispatchers
        )
    override val voiceTrustRepository: VoiceTrustRepository =
        DefaultVoiceTrustRepository(
            configurationStore = configurationStore,
            analysisHistoryStore = analysisHistoryStore,
            familySafeWordStore = familySafeWordStore,
            callStateMonitor = callStateMonitor,
            audioImportProcessor = audioImportProcessor,
            audioPreprocessingEngine = audioPreprocessingEngine,
            voiceInferenceEngine = voiceInferenceEngine,
            notificationManager = notificationManager,
            onRequestTileRefresh = { QuickTileHelper.requestTileRefresh(appContext) }
        )

    override fun createAudioPreviewPlayer(): AudioPreviewPlayer =
        AndroidAudioPreviewPlayer(appContext)
}
