export interface ArchitecturePackageSpec {
  id: string;
  packagePath: string;
  layer: 'Presentation' | 'Domain' | 'Data & Platform' | 'Core';
  responsibility: string;
  files: string[];
  contractPreview: string;
}

export const ANDROID_PACKAGES: ArchitecturePackageSpec[] = [
  {
    id: 'theme',
    packagePath: 'com.voicetrust.ai.theme',
    layer: 'Presentation',
    responsibility:
      'Dual-theme DARK SIGNAL — VOICE SECURITY color schemes (Dark + crafted Light), Space Grotesk / Inter / JetBrains Mono typography via Google Fonts, shapes, and CompositionLocal tokens.',
    files: ['Color.kt', 'Tokens.kt', 'Type.kt', 'Theme.kt'],
    contractPreview: `@Composable
fun VoiceTrustTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    tokens: DarkSignalTokens = DarkSignalTokens(),
    content: @Composable () -> Unit
)`,
  },
  {
    id: 'components',
    packagePath: 'com.voicetrust.ai.components',
    layer: 'Presentation',
    responsibility:
      'Reusable DARK SIGNAL Compose UI kit: buttons, cards, dialogs, input fields, step progress indicator, accessible status/risk labels, 5 usability state views, and SignalCore / VoicePulse / ThreatMeter / ProtectionRing.',
    files: [
      'SignalButton.kt',
      'SignalSurface.kt',
      'SignalHeader.kt',
      'SignalNavigationBar.kt',
      'SignalSectionHeader.kt',
      'SignalStatusComponents.kt',
      'SignalInputField.kt',
      'SignalDialog.kt',
      'SignalStateViews.kt',
      'SignalStepProgress.kt',
      'SignalInAppAlertBanner.kt',
      'SignalIdentityElements.kt',
    ],
    contractPreview: `@Composable
fun SignalStepProgressBar(
    currentStep: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier
)`,
  },
  {
    id: 'navigation',
    packagePath: 'com.voicetrust.ai.navigation',
    layer: 'Presentation',
    responsibility:
      'Single Navigation Compose graph combining first-run/replay Onboarding, persistent bottom navigation (Home, Voice Lab, History, Safety), and top-bar utilities (Settings, Privacy Center).',
    files: ['VoiceTrustDestination.kt', 'VoiceTrustNavHost.kt'],
    contractPreview: `object OnboardingRoutes {
    const val FIRST_RUN = "onboarding"
    const val REPLAY = "onboarding_replay"
}`,
  },
  {
    id: 'ui',
    packagePath: 'com.voicetrust.ai.ui',
    layer: 'Presentation',
    responsibility:
      'App-level ViewModel with Lifecycle sync and deep-links, Home Dashboard, VoiceLab, AnalysisResultScreen, HistoryScreen, SafetyScreen (6 scam scenarios, 5-step checklist, Family Safe Word), PrivacyCenterScreen (6 sections + data deletion), Onboarding, and Settings.',
    files: [
      'app/VoiceTrustAppViewModel.kt',
      'app/VoiceTrustAppRoot.kt',
      'home/HomeViewModel.kt',
      'home/HomeDashboardScreen.kt',
      'voicelab/VoiceLabViewModel.kt',
      'voicelab/VoiceLabScreen.kt',
      'result/AnalysisResultScreen.kt',
      'history/HistoryScreen.kt',
      'safety/SafetyScreen.kt',
      'privacy/PrivacyCenterScreen.kt',
      'onboarding/OnboardingScreen.kt',
      'screens/VoiceTrustScreens.kt',
    ],
    contractPreview: `@Composable
fun SafetyScreen(
    safeWordMetadata: FamilySafeWordMetadata,
    revealedSafeWord: String?,
    onSaveSafeWord: (String) -> Unit,
    onRevealSafeWord: () -> Unit,
    onDisableSafeWord: () -> Unit
)`,
  },
  {
    id: 'domain',
    packagePath: 'com.voicetrust.ai.domain',
    layer: 'Domain',
    responsibility:
      'Platform-independent voice security value models (VoiceAnalysisRecord, AnalysisOutcomeStatus, RiskAssessmentTier) and RiskAssessmentEngine mapping real AASIST logits into Low Risk, Suspicious, High Risk, or Inconclusive without fabricated claims.',
    files: [
      'model/VoiceSecurityModels.kt',
      'RiskAssessmentEngine.kt',
      'usecase/UseCase.kt',
    ],
    contractPreview: `object RiskAssessmentEngine {
    const val AMBIGUITY_MARGIN_THRESHOLD = 0.75f
    const val HIGH_RISK_MARGIN_THRESHOLD = 2.25f
    fun classifySegments(segments: List<SegmentInferenceOutput>): RiskClassificationResult
}`,
  },
  {
    id: 'repository',
    packagePath: 'com.voicetrust.ai.repository',
    layer: 'Data & Platform',
    responsibility:
      'Single source of truth combining DataStore UserPreferences, Android Keystore FamilySafeWordStore, live CallStateMonitor flows, Room AnalysisHistory, SAF AudioImportProcessor, AudioPreprocessingEngine, OnnxAasistVoiceInferenceEngine, and deleteAllLocalData().',
    files: ['VoiceTrustRepository.kt'],
    contractPreview: `interface VoiceTrustRepository {
    val familySafeWordMetadata: Flow<FamilySafeWordMetadata>
    suspend fun deleteAllLocalData(): AppResult<Unit>
    suspend fun evaluatePreparedTensors(tensorBatch: PreparedAudioTensorBatch): VoiceAnalysisExecutionResult
}`,
  },
  {
    id: 'data',
    packagePath: 'com.voicetrust.ai.data',
    layer: 'Data & Platform',
    responsibility:
      'AudioPreprocessingEngine (MediaCodec decode, resampling, normalization, segmentation, buffer zeroing), SAF AudioImportProcessor, Room DB, DataStore preferences, Android Keystore AES-256-GCM FamilySafeWordCrypto & FamilySafeWordStore, and SafetyGuidanceCatalog.',
    files: [
      'audio/AudioCaptureContract.kt',
      'audio/AudioImportModels.kt',
      'audio/AndroidAudioImportProcessor.kt',
      'audio/AndroidAudioPreviewPlayer.kt',
      'audio/AudioPreprocessingModels.kt',
      'audio/AudioDspPipeline.kt',
      'audio/AndroidMediaCodecStreamingDecoder.kt',
      'audio/DefaultAudioPreprocessingEngine.kt',
      'local/LocalConfigurationStore.kt',
      'local/AnalysisHistoryStore.kt',
      'local/FamilySafeWordStore.kt',
      'local/SafetyGuidanceCatalog.kt',
      'local/SafetyTipsCatalog.kt',
      'local/db/AnalysisReportEntity.kt',
      'local/db/AnalysisReportDao.kt',
      'local/db/VoiceTrustDatabase.kt',
      'security/FamilySafeWordCrypto.kt',
    ],
    contractPreview: `interface AudioPreprocessingEngine {
    suspend fun preprocess(
        audioFile: ImportedAudioFile,
        modelSpec: AntiSpoofingModelInputSpec,
        onStageChanged: (PreprocessingStage) -> Unit
    ): AudioPreprocessingResult
}`,
  },
  {
    id: 'ai',
    packagePath: 'com.voicetrust.ai.ai',
    layer: 'Data & Platform',
    responsibility:
      'Phase 09 AI Voice-Clone Detection Engine: ONNX Runtime Mobile AASIST integration (OnnxAasistVoiceInferenceEngine with lazy Mutex session caching off main thread), AasistOutputInterpreter (raw logits + uncalibrated disclaimer), and AntiSpoofingModelInputSpec.',
    files: [
      'AntiSpoofingModelInputSpec.kt',
      'VoiceInferenceEngine.kt',
      'AasistOutputInterpreter.kt',
      'OnnxAasistVoiceInferenceEngine.kt',
      'UnloadedVoiceInferenceEngine.kt',
    ],
    contractPreview: `class OnnxAasistVoiceInferenceEngine(
    sessionFactory: OnnxSessionFactory,
    dispatchers: DispatcherProvider
) : VoiceInferenceEngine`,
  },
  {
    id: 'services',
    packagePath: 'com.voicetrust.ai.services',
    layer: 'Data & Platform',
    responsibility:
      'AndroidCallStateMonitor (API 31+ TelephonyCallback / API 26–30 PhoneStateListener), VoiceTrustQuickTileService (API 34+ PendingIntent collapse), QuickTileHelper (API 33+ user-confirmed Add prompt), and battery-safe WorkManager maintenance.',
    files: [
      'AudioMonitoringServiceContract.kt',
      'AndroidCallStateMonitor.kt',
      'VoiceTrustQuickTileService.kt',
      'QuickTileHelper.kt',
      'VoiceTrustMaintenanceWorker.kt',
    ],
    contractPreview: `class VoiceTrustQuickTileService : TileService() {
    override fun onStartListening()
    override fun onClick() // PendingIntent API 34+ -> Voice Lab
    override fun onTileAdded() / onTileRemoved()
}`,
  },
  {
    id: 'notifications',
    packagePath: 'com.voicetrust.ai.notifications',
    layer: 'Data & Platform',
    responsibility:
      'Phase 11 Security Alerts & Notifications: 3 Android notification channels, privacy-safe VISIBILITY_PRIVATE previews, duplicate-event suppression, Android 13+ permission denial handling, and PendingIntent deep-linking to AnalysisResultScreen.',
    files: [
      'VoiceTrustNotificationChannels.kt',
      'NotificationDeliveryPolicy.kt',
      'AndroidVoiceTrustNotificationManager.kt',
    ],
    contractPreview: `class NotificationDeliveryPolicy {
    fun evaluate(event: VoiceTrustNotificationEvent, canPostNotifications: Boolean): NotificationDecision
}`,
  },
  {
    id: 'utils',
    packagePath: 'com.voicetrust.ai.utils',
    layer: 'Core',
    responsibility:
      'Android version-aware PermissionHelper (API 33+ POST_NOTIFICATIONS, READ_PHONE_STATE, FEATURE_TELEPHONY hardware check, Settings intents), DispatcherProvider, and AppResult.',
    files: ['DispatcherProvider.kt', 'AppResult.kt', 'PermissionHelper.kt'],
    contractPreview: `object PermissionHelper {
    fun hasTelephonyHardware(context: Context): Boolean
    fun hasPhoneStatePermission(context: Context): Boolean
    fun openAppDetailsSettings(context: Context)
}`,
  },
];

export const GRADLE_DEPENDENCIES = [
  { artifact: 'Android Gradle Plugin', version: '8.7.3', scope: 'Build System' },
  { artifact: 'Kotlin / Compose Compiler', version: '2.0.21', scope: 'Language' },
  { artifact: 'KSP (Kotlin Symbol Processing)', version: '2.0.21-1.0.28', scope: 'Codegen' },
  { artifact: 'Jetpack Compose BOM', version: '2024.12.01', scope: 'UI Toolkit' },
  { artifact: 'Compose UI Google Fonts', version: 'Managed via BOM', scope: 'Typography' },
  { artifact: 'AndroidX Room (Runtime / KTX / Compiler)', version: '2.6.1', scope: 'History Database' },
  { artifact: 'AndroidX DataStore Preferences', version: '1.1.1', scope: 'Preferences' },
  { artifact: 'AndroidX WorkManager KTX', version: '2.10.0', scope: 'Deferrable Background Work' },
  { artifact: 'Navigation Compose', version: '2.8.5', scope: 'Navigation' },
  { artifact: 'Lifecycle ViewModel & Compose', version: '2.8.7', scope: 'MVVM State' },
  { artifact: 'ONNX Runtime Mobile (Android)', version: '1.22.0', scope: 'On-Device AI Inference' },
  { artifact: 'Kotlinx Coroutines Android', version: '1.9.0', scope: 'Concurrency' },
];
