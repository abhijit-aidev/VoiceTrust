import React, { useEffect, useRef, useState } from 'react';
import {
  Bell,
  BellOff,
  Check,
  ChevronRight,
  Copy,
  FileAudio,
  LayoutGrid,
  Moon,
  RefreshCw,
  RotateCcw,
  Shield,
  Sun,
} from 'lucide-react';
import { ANDROID_PACKAGES } from './architecture/packages';
import { EnvironmentReportModal } from './components/EnvironmentReportModal';
import { InAppBannerState, MobileShellPreview } from './components/MobileShellPreview';
import { VoiceLabQaTrigger } from './components/VoiceLabPreview';
import { DOCUMENTED_MODEL_PROFILES } from './data/audioPreprocessingEngine';
import {
  AASIST_MODEL_METADATA,
  interpretAasistLogits,
  MODEL_RESEARCH_COMPARISON,
} from './data/voiceInferenceEngine';
import {
  addHistoryRecord,
  clearAllHistoryRecords,
  deleteHistoryRecord,
  loadHistoryRecords,
} from './data/historyStore';
import {
  DeliveredNotificationItem,
  NotificationDeliveryController,
  VoiceTrustNotificationEvent,
} from './data/notificationManager';
import {
  buildExplainableRecord,
  buildFailedRecord,
} from './data/riskAssessmentEngine';
import { executeDeleteAllLocalData } from './data/privacyCenterData';
import {
  FamilySafeWordController,
  FamilySafeWordMetadata,
} from './data/safetyData';
import { VoiceLabQaScenario } from './data/voiceLabData';
import {
  ProtectionRing,
  SignalCore,
  ThreatMeter,
  VoicePulse,
  VoicePulseMode,
} from './components/SignalIdentityElements';
import {
  SignalAlertDialog,
  SignalButton,
  SignalCard,
  SignalKeyValueRow,
  SignalRiskLabel,
  SignalSectionHeader,
  SignalStateView,
  SignalTextField,
  UsabilityStateKind,
} from './components/SignalPrimitives';
import {
  ActivityViewOverride,
  CALL_MONITORING_COPY,
  CallMonitoringStatusKey,
  deriveQuickTilePresentation,
  PhoneStatePermissionState,
  QuickTileAvailabilityKey,
  VoiceAnalysisRecord,
} from './data/homeData';
import {
  AppRouteKey,
  BOTTOM_NAV_DESTINATIONS,
  BottomNavRouteKey,
  NotificationPermissionState,
  TOP_BAR_DESTINATIONS,
} from './navigation/destinations';
import {
  BRAND_IDENTITY,
  CORE_BRAND_COLORS,
  DARK_SIGNAL_TYPOGRAPHY,
  RiskTier,
  SURFACE_PAIRS,
  ThemeMode,
} from './theme/tokens';

type WorkspaceSection = 'shell' | 'identity' | 'components' | 'packages';

interface StoredPreferences {
  onboardingCompleted: boolean;
  themeMode: ThemeMode;
  notificationPermission: NotificationPermissionState;
  callStateDetectionEnabled: boolean;
  phoneStatePermission: PhoneStatePermissionState;
  quickTileAvailability: QuickTileAvailabilityKey;
  lastMaintenanceEpochMs: number | null;
}

const PREFS_STORAGE_KEY = 'voicetrust_phase06_prefs';

function loadStoredPreferences(): StoredPreferences {
  try {
    const raw = window.localStorage.getItem(PREFS_STORAGE_KEY);
    if (!raw) {
      return {
        onboardingCompleted: true,
        themeMode: 'dark',
        notificationPermission: 'not_requested',
        callStateDetectionEnabled: false,
        phoneStatePermission: 'not_requested',
        quickTileAvailability: 'available_not_added',
        lastMaintenanceEpochMs: null,
      };
    }
    const parsed = JSON.parse(raw) as Partial<StoredPreferences>;
    return {
      onboardingCompleted:
        typeof parsed.onboardingCompleted === 'boolean' ? parsed.onboardingCompleted : true,
      themeMode: parsed.themeMode === 'light' ? 'light' : 'dark',
      notificationPermission:
        parsed.notificationPermission === 'granted' || parsed.notificationPermission === 'denied'
          ? parsed.notificationPermission
          : 'not_requested',
      callStateDetectionEnabled: Boolean(parsed.callStateDetectionEnabled),
      phoneStatePermission:
        parsed.phoneStatePermission === 'granted' || parsed.phoneStatePermission === 'denied'
          ? parsed.phoneStatePermission
          : 'not_requested',
      quickTileAvailability:
        parsed.quickTileAvailability === 'added' ||
        parsed.quickTileAvailability === 'unavailable_device'
          ? parsed.quickTileAvailability
          : 'available_not_added',
      lastMaintenanceEpochMs:
        typeof parsed.lastMaintenanceEpochMs === 'number' ? parsed.lastMaintenanceEpochMs : null,
    };
  } catch {
    return {
      onboardingCompleted: true,
      themeMode: 'dark',
      notificationPermission: 'not_requested',
      callStateDetectionEnabled: false,
      phoneStatePermission: 'not_requested',
      quickTileAvailability: 'available_not_added',
      lastMaintenanceEpochMs: null,
    };
  }
}

const NAV_ITEMS: { id: WorkspaceSection; label: string }[] = [
  { id: 'shell', label: 'Voice Lab & App' },
  { id: 'identity', label: 'Identity' },
  { id: 'components', label: 'Components' },
  { id: 'packages', label: 'Packages' },
];

export default function App() {
  const [initialPrefs] = useState<StoredPreferences>(() => loadStoredPreferences());
  const [onboardingCompleted, setOnboardingCompleted] = useState<boolean>(
    initialPrefs.onboardingCompleted,
  );
  const [themeMode, setThemeMode] = useState<ThemeMode>(initialPrefs.themeMode);
  const [notificationPermission, setNotificationPermission] =
    useState<NotificationPermissionState>(initialPrefs.notificationPermission);
  const [callStateDetectionEnabled, setCallStateDetectionEnabled] = useState<boolean>(
    initialPrefs.callStateDetectionEnabled,
  );
  const [phoneStatePermission, setPhoneStatePermission] = useState<PhoneStatePermissionState>(
    initialPrefs.phoneStatePermission,
  );
  const [quickTileAvailability, setQuickTileAvailability] = useState<QuickTileAvailabilityKey>(
    initialPrefs.quickTileAvailability,
  );
  const [lastMaintenanceEpochMs, setLastMaintenanceEpochMs] = useState<number | null>(
    initialPrefs.lastMaintenanceEpochMs,
  );

  const [analysisRecords, setAnalysisRecords] = useState<VoiceAnalysisRecord[]>(() =>
    loadHistoryRecords(),
  );
  const [selectedResultRecordId, setSelectedResultRecordId] = useState<string | null>(null);
  const notificationControllerRef = useRef<NotificationDeliveryController>(
    new NotificationDeliveryController(),
  );
  const [deliveredNotifications, setDeliveredNotifications] = useState<DeliveredNotificationItem[]>(
    [],
  );
  const [lastNotificationNotice, setLastNotificationNotice] = useState<string | null>(null);
  const [inAppBanner, setInAppBanner] = useState<InAppBannerState | null>(null);

  const safeWordControllerRef = useRef<FamilySafeWordController>(new FamilySafeWordController());
  const [safeWordMetadata, setSafeWordMetadata] = useState<FamilySafeWordMetadata>(() =>
    safeWordControllerRef.current.getMetadata(),
  );
  const [revealedSafeWord, setRevealedSafeWord] = useState<string | null>(null);
  const [safeWordFeedback, setSafeWordFeedback] = useState<string | null>(null);
  const [safeWordError, setSafeWordError] = useState<string | null>(null);
  const [dataActionFeedback, setDataActionFeedback] = useState<string | null>(null);
  const [dataActionError, setDataActionError] = useState<string | null>(null);

  const [callMonitoringStatus, setCallMonitoringStatus] = useState<CallMonitoringStatusKey>(() => {
    if (initialPrefs.callStateDetectionEnabled && initialPrefs.phoneStatePermission === 'granted') {
      return 'no_call_detected';
    }
    if (initialPrefs.phoneStatePermission === 'denied') {
      return 'permission_denied';
    }
    return 'not_enabled';
  });
  const [activityViewOverride, setActivityViewOverride] =
    useState<ActivityViewOverride>('actual');

  const [activeSection, setActiveSection] = useState<WorkspaceSection>('shell');
  const [activeRoute, setActiveRoute] = useState<AppRouteKey>(
    initialPrefs.onboardingCompleted ? 'voice_lab' : 'onboarding',
  );
  const [lastBottomRoute, setLastBottomRoute] = useState<BottomNavRouteKey>('voice_lab');
  const [returnRouteFromReplay, setReturnRouteFromReplay] =
    useState<AppRouteKey>('privacy_center');
  const [selectedModelProfile, setSelectedModelProfile] = useState<'aasist' | 'wav2vec2_xlsr'>(
    'aasist',
  );
  const [qaVoiceLabTrigger, setQaVoiceLabTrigger] = useState<VoiceLabQaTrigger | null>(null);

  // Interactive Identity controls
  const [pulseMode, setPulseMode] = useState<VoicePulseMode>('listening');
  const [meterTier, setMeterTier] = useState<RiskTier>('HIGH');
  const [coreHighRisk, setCoreHighRisk] = useState(false);

  // Interactive Component controls
  const [previewStateKind, setPreviewStateKind] = useState<UsabilityStateKind>('loading');
  const [sampleFieldValue, setSampleFieldValue] = useState('');
  const [showFieldError, setShowFieldError] = useState(false);
  const [dialogMode, setDialogMode] = useState<'none' | 'neutral' | 'danger'>('none');

  // Architecture & Utility states
  const [selectedPackageId, setSelectedPackageId] = useState<string>(ANDROID_PACKAGES[0].id);
  const [copiedHex, setCopiedHex] = useState<string | null>(null);
  const [isReportOpen, setIsReportOpen] = useState(false);

  useEffect(() => {
    const root = document.documentElement;
    if (themeMode === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
  }, [themeMode]);

  useEffect(() => {
    try {
      const payload: StoredPreferences = {
        onboardingCompleted,
        themeMode,
        notificationPermission,
        callStateDetectionEnabled,
        phoneStatePermission,
        quickTileAvailability,
        lastMaintenanceEpochMs,
      };
      window.localStorage.setItem(PREFS_STORAGE_KEY, JSON.stringify(payload));
    } catch {
      // Ignore storage restrictions
    }
  }, [
    onboardingCompleted,
    themeMode,
    notificationPermission,
    callStateDetectionEnabled,
    phoneStatePermission,
    quickTileAvailability,
    lastMaintenanceEpochMs,
  ]);

  const dispatchNotificationEvent = (
    event: VoiceTrustNotificationEvent,
    overridePermission?: NotificationPermissionState,
  ) => {
    const effectivePermission = overridePermission ?? notificationPermission;
    const outcome = notificationControllerRef.current.evaluate({
      event,
      permission: effectivePermission,
    });
    if (outcome.status === 'delivered') {
      setDeliveredNotifications((prev) => [outcome.notification, ...prev].slice(0, 5));
      setLastNotificationNotice(
        `Delivered via ${outcome.notification.channelId} · Lock screen: "${outcome.notification.lockScreenPreview}"`,
      );
    } else if (outcome.reason === 'permission_denied') {
      setLastNotificationNotice(
        'Android notification suppressed (POST_NOTIFICATIONS not granted). Calm in-app alert remains active.',
      );
    } else if (outcome.reason === 'duplicate_event') {
      setLastNotificationNotice(
        'Duplicate alert suppressed within 30s deduplication window.',
      );
    } else {
      setLastNotificationNotice('Suppressed unverified event (zero fabricated alerts).');
    }
  };

  const handleOpenAnalysisResult = (recordId: string) => {
    setSelectedResultRecordId(recordId);
    setInAppBanner(null);
    setActiveRoute('analysis_result');
  };

  const handleRecordSaved = (record: VoiceAnalysisRecord, openImmediately = false) => {
    setAnalysisRecords((prev) => addHistoryRecord(prev, record));
    setActivityViewOverride('actual');
    dispatchNotificationEvent({
      kind: 'analysis_completed',
      recordId: record.id,
      riskTier: record.riskTier,
      analysisStatus: record.analysisStatus,
    });

    if (record.analysisStatus === 'FAILED') {
      setInAppBanner({
        title: 'Analysis Interrupted',
        message: 'An audio check could not complete. Open to view details.',
        severity: 'warning',
        actionLabel: 'Open Details',
        targetRoute: 'analysis_result',
        targetRecordId: record.id,
      });
    } else if (record.riskTier === 'HIGH') {
      setInAppBanner({
        title: 'High Risk Result Available',
        message:
          'Signals associated with synthetic speech were detected. Verify independently before acting.',
        severity: 'high_risk',
        actionLabel: 'Open Result',
        targetRoute: 'analysis_result',
        targetRecordId: record.id,
      });
    } else if (record.riskTier === 'ELEVATED') {
      setInAppBanner({
        title: 'Suspicious Voice Check',
        message: 'Further verification is recommended for your recent audio check.',
        severity: 'warning',
        actionLabel: 'Open Result',
        targetRoute: 'analysis_result',
        targetRecordId: record.id,
      });
    } else if (record.riskTier === 'INCONCLUSIVE') {
      setInAppBanner({
        title: 'Inconclusive Check',
        message: 'The model could not confidently classify this audio clip.',
        severity: 'info',
        actionLabel: 'Open Result',
        targetRoute: 'analysis_result',
        targetRecordId: record.id,
      });
    } else {
      setInAppBanner({
        title: 'Analysis Complete · Low Risk',
        message: 'No strong synthetic signal detected. Low Risk does not prove authenticity.',
        severity: 'safe',
        actionLabel: 'View Result',
        targetRoute: 'analysis_result',
        targetRecordId: record.id,
      });
    }

    if (openImmediately) {
      handleOpenAnalysisResult(record.id);
    }
  };

  const handleDeleteAnalysisRecord = (recordId: string) => {
    setAnalysisRecords((prev) => deleteHistoryRecord(prev, recordId));
    if (selectedResultRecordId === recordId) {
      setSelectedResultRecordId(null);
    }
  };

  const handleClearAnalysisHistory = () => {
    setAnalysisRecords(clearAllHistoryRecords());
    setSelectedResultRecordId(null);
    setDataActionFeedback('All saved analysis history entries were permanently deleted.');
    setDataActionError(null);
  };

  const handleSaveSafeWord = (phrase: string): boolean => {
    const result = safeWordControllerRef.current.savePhrase(phrase);
    if (result.ok) {
      setSafeWordMetadata(result.data);
      setRevealedSafeWord(null);
      setSafeWordFeedback('Family Safe Word saved and masked by default.');
      setSafeWordError(null);
      return true;
    }
    setSafeWordError(result.error);
    setSafeWordFeedback(null);
    return false;
  };

  const handleRevealSafeWord = () => {
    const result = safeWordControllerRef.current.revealPhrase();
    if (result.ok) {
      setRevealedSafeWord(result.data);
      setSafeWordError(null);
    } else {
      setRevealedSafeWord(null);
      setSafeWordError(result.error);
    }
  };

  const handleHideSafeWord = () => {
    setRevealedSafeWord(null);
  };

  const handleDisableSafeWord = () => {
    const result = safeWordControllerRef.current.disableAndErase();
    if (result.ok) {
      setSafeWordMetadata(result.data);
      setRevealedSafeWord(null);
      setSafeWordFeedback('Family Safe Word was permanently erased.');
      setSafeWordError(null);
      setDataActionFeedback('Family Safe Word was erased from local storage.');
      setDataActionError(null);
    } else {
      setSafeWordError(result.error);
      setDataActionError(result.error);
      setDataActionFeedback(null);
    }
  };

  const handleDeleteAllLocalData = () => {
    const outcome = executeDeleteAllLocalData({
      clearHistory: () => {
        setAnalysisRecords(clearAllHistoryRecords());
        setSelectedResultRecordId(null);
      },
      eraseSafeWord: () => {
        const res = safeWordControllerRef.current.disableAndErase();
        if (res.ok) {
          setSafeWordMetadata(res.data);
          setRevealedSafeWord(null);
        }
        return res;
      },
      resetOptionalPreferences: () => {
        setCallStateDetectionEnabled(false);
        setCallMonitoringStatus('not_enabled');
        setLastMaintenanceEpochMs(null);
        setDeliveredNotifications([]);
        setInAppBanner(null);
      },
    });
    if (outcome.ok) {
      setDataActionFeedback(outcome.message);
      setDataActionError(null);
      setSafeWordFeedback(null);
      setSafeWordError(null);
    } else {
      setDataActionError(outcome.message);
      setDataActionFeedback(null);
    }
  };

  const handleClearSafetyPrivacyFeedback = () => {
    setSafeWordFeedback(null);
    setSafeWordError(null);
    setDataActionFeedback(null);
    setDataActionError(null);
  };

  const handleTapDeliveredNotification = (item: DeliveredNotificationItem) => {
    setOnboardingCompleted(true);
    setDeliveredNotifications((prev) => prev.filter((n) => n.id !== item.id));
    if (item.targetRoute === 'analysis_result' && item.targetRecordId) {
      handleOpenAnalysisResult(item.targetRecordId);
    } else if (item.targetRoute === 'settings') {
      handleNavigateTopBar('settings');
    } else {
      handleNavigateBottom('home');
    }
  };

  const handleActionInAppBanner = () => {
    if (!inAppBanner) return;
    const target = inAppBanner;
    setInAppBanner(null);
    if (target.targetRoute === 'analysis_result' && target.targetRecordId) {
      handleOpenAnalysisResult(target.targetRecordId);
    } else if (target.targetRoute === 'settings') {
      handleNavigateTopBar('settings');
    } else {
      handleNavigateBottom('home');
    }
  };

  const handleRunQaResultScenario = (
    scenario: 'low' | 'suspicious' | 'high' | 'inconclusive' | 'failed',
  ) => {
    setOnboardingCompleted(true);
    const now = Date.now();
    if (scenario === 'failed') {
      const failed = buildFailedRecord({
        id: `qa-failed-${now}`,
        sourceLabel: 'corrupted_voicemail_clip.m4a',
        analyzedAtEpochMs: now,
        durationMs: 4200,
        modelName: AASIST_MODEL_METADATA.modelName,
        modelVersion: `${AASIST_MODEL_METADATA.modelId} · v1.0`,
        failureReason: 'Decoder stopped unexpectedly while reading malformed AAC frames.',
      });
      handleRecordSaved(failed, true);
      return;
    }

    const scenarioSpec: Record<
      'low' | 'suspicious' | 'high' | 'inconclusive',
      { filename: string; logits: [number, number][]; durationMs: number }
    > = {
      low: {
        filename: 'family_callback_note.wav',
        logits: [
          [-2.6, 1.4],
          [-2.1, 1.1],
        ],
        durationMs: 7400,
      },
      suspicious: {
        filename: 'bank_alert_voicemail.m4a',
        logits: [
          [1.6, 0.2],
          [0.9, -0.3],
        ],
        durationMs: 6800,
      },
      high: {
        filename: 'urgent_wire_request.mp3',
        logits: [
          [3.6, -1.2],
          [2.9, -0.8],
        ],
        durationMs: 8200,
      },
      inconclusive: {
        filename: 'noisy_street_clip.wav',
        logits: [[0.35, -0.1]],
        durationMs: 3600,
      },
    };

    const chosen = scenarioSpec[scenario];
    const output = interpretAasistLogits({
      segments: chosen.logits.map((_, idx) => ({
        segmentIndex: idx,
        startTimeMs: idx * 4037,
        endTimeMs: (idx + 1) * 4037,
        shape: [1, 64600],
        values: new Float32Array(0),
        wasPadded: false,
        release: () => {},
      })),
      rawLogitsPerSegment: chosen.logits,
      modelMetadata: AASIST_MODEL_METADATA,
      inferenceLatencyMs: 68,
    });

    const record = buildExplainableRecord({
      id: `qa-${scenario}-${now}`,
      sourceLabel: chosen.filename,
      analyzedAtEpochMs: now,
      durationMs: chosen.durationMs,
      output,
    });
    handleRecordSaved(record, true);
  };

  const handleEnableCallStateDetection = () => {
    setCallStateDetectionEnabled(true);
    const granted = phoneStatePermission === 'granted';
    setCallMonitoringStatus(granted ? 'no_call_detected' : 'permission_denied');
    if (granted) {
      dispatchNotificationEvent({
        kind: 'protection_feature_changed',
        featureName: 'Call-State Detection',
        isEnabled: true,
        detail:
          'Active while VoiceTrust AI is open. Standard Android apps cannot capture live cellular call audio.',
      });
    }
  };

  const handleDisableCallStateDetection = () => {
    setCallStateDetectionEnabled(false);
    setCallMonitoringStatus('not_enabled');
    dispatchNotificationEvent({
      kind: 'protection_feature_changed',
      featureName: 'Call-State Detection',
      isEnabled: false,
      detail: 'Call-state detection is off. Use Voice Lab anytime to inspect saved recordings.',
    });
  };

  const handlePhoneStatePermissionResult = (granted: boolean) => {
    setPhoneStatePermission(granted ? 'granted' : 'denied');
    setCallStateDetectionEnabled(granted);
    setCallMonitoringStatus(granted ? 'no_call_detected' : 'permission_denied');
  };

  const handleRetryCallMonitoring = () => {
    if (callStateDetectionEnabled && phoneStatePermission === 'granted') {
      setCallMonitoringStatus('no_call_detected');
    } else if (phoneStatePermission === 'denied') {
      setCallMonitoringStatus('permission_denied');
    } else {
      setCallMonitoringStatus('not_enabled');
    }
  };

  const handleCompleteOnboarding = () => {
    setOnboardingCompleted(true);
    setLastBottomRoute('home');
    setActiveRoute('home');
  };

  const handleReplayOnboarding = () => {
    setReturnRouteFromReplay(activeRoute);
    setActiveRoute('onboarding_replay');
  };

  const handleExitOnboardingReplay = () => {
    setActiveRoute(returnRouteFromReplay);
  };

  const handleResetFirstRun = () => {
    setOnboardingCompleted(false);
    setNotificationPermission('not_requested');
    setCallStateDetectionEnabled(false);
    setPhoneStatePermission('not_requested');
    setCallMonitoringStatus('not_enabled');
    setActiveRoute('onboarding');
    setActiveSection('shell');
  };

  const handleNavigateBottom = (route: BottomNavRouteKey) => {
    setLastBottomRoute(route);
    setActiveRoute(route);
  };

  const handleNavigateTopBar = (route: 'settings' | 'privacy_center') => {
    setActiveRoute(route);
  };

  const handleNavigateBack = () => {
    setActiveRoute(lastBottomRoute);
  };

  const handleCopyHex = (hex: string) => {
    if (navigator.clipboard) {
      navigator.clipboard.writeText(hex).catch(() => {});
    }
    setCopiedHex(hex);
    window.setTimeout(() => {
      setCopiedHex((prev) => (prev === hex ? null : prev));
    }, 1500);
  };

  const selectedPackage =
    ANDROID_PACKAGES.find((pkg) => pkg.id === selectedPackageId) ?? ANDROID_PACKAGES[0];

  const selectedResultRecord =
    analysisRecords.find((r) => r.id === selectedResultRecordId) ?? null;

  const activeRouteTitle =
    activeRoute === 'onboarding'
      ? 'First-Run Onboarding'
      : activeRoute === 'onboarding_replay'
        ? 'Onboarding Replay'
        : activeRoute === 'analysis_result'
          ? 'Analysis Result'
          : (BOTTOM_NAV_DESTINATIONS.find((d) => d.route === activeRoute)?.title ??
            TOP_BAR_DESTINATIONS.find((d) => d.route === activeRoute)?.title ??
            'Voice Security Overview');

  const meterScoreMap: Record<RiskTier, number | null> = {
    UNVERIFIED: null,
    INCONCLUSIVE: 52,
    LOW: 12,
    ELEVATED: 68,
    HIGH: 91,
  };

  const callStatusMeta = CALL_MONITORING_COPY[callMonitoringStatus];
  const quickTilePresentation = deriveQuickTilePresentation({
    onboardingCompleted,
    callStateDetectionEnabled,
    phoneStatePermission,
    callMonitoringStatus,
  });

  const handleTapQuickTile = () => {
    if (quickTileAvailability === 'unavailable_device') return;
    if (quickTilePresentation.targetRoute === 'onboarding') {
      setActiveRoute('onboarding');
    } else {
      handleNavigateBottom('voice_lab');
    }
  };

  const handleRunMaintenanceCheck = () => {
    setLastMaintenanceEpochMs(Date.now());
    dispatchNotificationEvent({
      kind: 'background_task_completed',
      taskName: 'Scheduled Upkeep',
      summary: 'Local protection state and Quick Settings tile sync completed.',
    });
  };

  const triggerVoiceLabQa = (scenario: VoiceLabQaScenario) => {
    setOnboardingCompleted(true);
    handleNavigateBottom('voice_lab');
    setQaVoiceLabTrigger({ scenario, nonce: Date.now() + Math.random() });
  };

  return (
    <div className="min-h-screen flex flex-col bg-[var(--ds-canvas)] text-[var(--ds-text-primary)]">
      {/* Strict 3-Zone Top Bar Contract */}
      <header className="sticky top-0 z-30 border-b border-[var(--ds-border)] bg-[var(--ds-canvas)]/95 backdrop-blur-md">
        <div className="max-w-7xl mx-auto px-6 lg:px-8 h-16 flex items-center justify-between gap-8">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setActiveSection('shell');
            }}
            className="font-display text-lg font-bold tracking-tight text-[var(--ds-text-primary)] whitespace-nowrap shrink-0"
          >
            VoiceTrust AI
          </a>

          <nav aria-label="Workspace Sections" className="hidden md:flex items-center gap-7">
            {NAV_ITEMS.map((item) => {
              const isActive = activeSection === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveSection(item.id)}
                  className={`relative min-h-[44px] px-1 text-sm font-medium whitespace-nowrap shrink-0 transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)] rounded ${
                    isActive
                      ? 'text-[var(--ds-text-primary)]'
                      : 'text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)]'
                  }`}
                >
                  {item.label}
                  {isActive && (
                    <span className="absolute left-0 right-0 bottom-0 h-0.5 bg-[#6425A5]" />
                  )}
                </button>
              );
            })}
          </nav>

          <div className="shrink-0">
            <SignalButton
              variant="secondary"
              onClick={() => setIsReportOpen(true)}
              className="min-h-[40px] px-4 py-2 text-xs"
            >
              Build Status
            </SignalButton>
          </div>
        </div>

        {/* Mobile section navigation */}
        <div className="md:hidden border-t border-[var(--ds-border)] px-4 flex items-center justify-between">
          {NAV_ITEMS.map((item) => {
            const isActive = activeSection === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setActiveSection(item.id)}
                className={`relative flex-1 min-h-[44px] text-xs font-medium whitespace-nowrap transition-colors ${
                  isActive ? 'text-[var(--ds-text-primary)]' : 'text-[var(--ds-text-muted)]'
                }`}
              >
                {item.label}
                {isActive && (
                  <span className="absolute left-3 right-3 bottom-0 h-0.5 bg-[#6425A5]" />
                )}
              </button>
            );
          })}
        </div>
      </header>

      <main
        id="top"
        className="flex-1 max-w-7xl w-full mx-auto px-6 lg:px-8 py-8 lg:py-10 space-y-8"
      >
        {/* Workspace Theme Toolbar */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-6 border-b border-[var(--ds-border)]">
          <div className="space-y-1">
            <p className="font-mono text-xs text-[var(--ds-purple-soft-text)]">
              Phases 13–15 · Human Firewall, Privacy &amp; Release Readiness · {BRAND_IDENTITY.systemName}
            </p>
            <p className="text-sm text-[var(--ds-text-secondary)]">
              {BRAND_IDENTITY.tagline} · Family Safety · Android Keystore · Privacy Center · v1.0.0
            </p>
          </div>

          <div
            role="group"
            aria-label="Preview Theme Mode"
            className="inline-flex items-center p-1 bg-[var(--ds-surface)] border border-[var(--ds-border)] rounded-xl shrink-0"
          >
            <button
              type="button"
              onClick={() => setThemeMode('dark')}
              className={`inline-flex items-center gap-2 min-h-[40px] px-3.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors ${
                themeMode === 'dark'
                  ? 'bg-[#6425A5] text-[#F5F0E8]'
                  : 'text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)]'
              }`}
            >
              <Moon className="w-3.5 h-3.5" aria-hidden="true" />
              Dark Theme
            </button>
            <button
              type="button"
              onClick={() => setThemeMode('light')}
              className={`inline-flex items-center gap-2 min-h-[40px] px-3.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors ${
                themeMode === 'light'
                  ? 'bg-[#6425A5] text-[#F5F0E8]'
                  : 'text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)]'
              }`}
            >
              <Sun className="w-3.5 h-3.5" aria-hidden="true" />
              Light Theme
            </button>
          </div>
        </div>

        {activeSection === 'shell' && (
          <section className="grid grid-cols-1 lg:grid-cols-[400px_1fr] gap-10 items-stretch">
            <MobileShellPreview
              activeRoute={activeRoute}
              lastBottomRoute={lastBottomRoute}
              themeMode={themeMode}
              notificationPermission={notificationPermission}
              phoneStatePermission={phoneStatePermission}
              callMonitoringStatus={callMonitoringStatus}
              quickTileAvailability={quickTileAvailability}
              lastMaintenanceEpochMs={lastMaintenanceEpochMs}
              activityViewOverride={activityViewOverride}
              analysisRecords={analysisRecords}
              selectedResultRecord={selectedResultRecord}
              inAppBanner={inAppBanner}
              onDismissInAppBanner={() => setInAppBanner(null)}
              onActionInAppBanner={handleActionInAppBanner}
              onOpenAnalysisResult={handleOpenAnalysisResult}
              onRecordSaved={(record) => handleRecordSaved(record, false)}
              onDeleteAnalysisRecord={handleDeleteAnalysisRecord}
              onClearAnalysisHistory={handleClearAnalysisHistory}
              onRetryActivity={() => setActivityViewOverride('actual')}
              onUpdateNotificationPermission={setNotificationPermission}
              onEnableCallStateDetection={handleEnableCallStateDetection}
              onDisableCallStateDetection={handleDisableCallStateDetection}
              onPhoneStatePermissionResult={handlePhoneStatePermissionResult}
              onRetryCallMonitoring={handleRetryCallMonitoring}
              onUpdateQuickTileAvailability={setQuickTileAvailability}
              onCompleteOnboarding={handleCompleteOnboarding}
              onReplayOnboarding={handleReplayOnboarding}
              onExitOnboardingReplay={handleExitOnboardingReplay}
              onNavigateBottom={handleNavigateBottom}
              onNavigateTopBar={handleNavigateTopBar}
              onNavigateBack={handleNavigateBack}
              onChangeTheme={setThemeMode}
              selectedModelSpec={DOCUMENTED_MODEL_PROFILES[selectedModelProfile]}
              qaVoiceLabTrigger={qaVoiceLabTrigger}
              safeWordMetadata={safeWordMetadata}
              revealedSafeWord={revealedSafeWord}
              safeWordFeedback={safeWordFeedback}
              safeWordError={safeWordError}
              dataActionFeedback={dataActionFeedback}
              dataActionError={dataActionError}
              onSaveSafeWord={handleSaveSafeWord}
              onRevealSafeWord={handleRevealSafeWord}
              onHideSafeWord={handleHideSafeWord}
              onDisableSafeWord={handleDisableSafeWord}
              onDeleteAllLocalData={handleDeleteAllLocalData}
              onClearSafetyPrivacyFeedback={handleClearSafetyPrivacyFeedback}
            />

            <div className="flex flex-col justify-between gap-6">
              <div className="space-y-3">
                <h1 className="text-3xl sm:text-4xl font-bold tracking-tight text-[var(--ds-text-primary)] max-w-2xl">
                  Human Firewall, Privacy Center &amp; Release Readiness
                </h1>
                <p className="text-base leading-relaxed text-[var(--ds-text-secondary)] max-w-2xl">
                  Combines on-device{' '}
                  <span className="font-medium text-[var(--ds-text-primary)]">
                    AASIST (clovaai/aasist · MIT)
                  </span>{' '}
                  anti-spoofing inference with practical scam education, a 5-step Emergency Action
                  Checklist, Android Keystore-protected Family Safe Word, and full local data
                  deletion controls.
                </p>
              </div>

              {/* Phase 10–12 Risk Results, Alerts & History QA Verifier */}
              <SignalCard className="space-y-4">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <SignalSectionHeader
                    title="Risk Result, Alert & History Verifier (QA Fixtures)"
                    supportingText="Run deterministic AASIST logit fixtures through the real RiskAssessmentEngine, NotificationDeliveryController, and persistent History store. Voice Lab itself remains 100% honest when aasist.onnx is absent."
                  />
                </div>
                <div className="flex flex-wrap gap-2">
                  <SignalButton
                    variant="ghost"
                    onClick={() => handleRunQaResultScenario('low')}
                    className="min-h-[38px] px-3 text-xs"
                  >
                    Low Risk Result
                  </SignalButton>
                  <SignalButton
                    variant="secondary"
                    onClick={() => handleRunQaResultScenario('suspicious')}
                    className="min-h-[38px] px-3 text-xs"
                  >
                    Suspicious Result
                  </SignalButton>
                  <SignalButton
                    variant="danger"
                    onClick={() => handleRunQaResultScenario('high')}
                    className="min-h-[38px] px-3 text-xs"
                  >
                    High Risk Result
                  </SignalButton>
                  <SignalButton
                    variant="ghost"
                    onClick={() => handleRunQaResultScenario('inconclusive')}
                    className="min-h-[38px] px-3 text-xs"
                  >
                    Inconclusive Result
                  </SignalButton>
                  <SignalButton
                    variant="ghost"
                    onClick={() => handleRunQaResultScenario('failed')}
                    className="min-h-[38px] px-3 text-xs"
                  >
                    Failed Analysis
                  </SignalButton>
                  <SignalButton
                    variant="ghost"
                    onClick={() => {
                      setOnboardingCompleted(true);
                      handleNavigateBottom('history');
                    }}
                    className="min-h-[38px] px-3 text-xs"
                  >
                    Open History ({analysisRecords.length})
                  </SignalButton>
                </div>

                {/* Android Notification Shade Preview */}
                <div className="pt-3 border-t border-[var(--ds-border)] space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      {notificationPermission === 'granted' ? (
                        <Bell className="w-4 h-4 text-[var(--ds-safe)]" aria-hidden="true" />
                      ) : (
                        <BellOff className="w-4 h-4 text-[var(--ds-warning)]" aria-hidden="true" />
                      )}
                      <p className="text-xs font-semibold text-[var(--ds-text-primary)]">
                        Android Notification Shade Preview
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() =>
                          setNotificationPermission((prev) =>
                            prev === 'granted' ? 'denied' : 'granted',
                          )
                        }
                        className="min-h-[32px] px-2.5 rounded-lg border border-[var(--ds-border)] text-[11px] font-medium text-[var(--ds-text-secondary)] hover:text-[var(--ds-text-primary)]"
                      >
                        POST_NOTIFICATIONS:{' '}
                        {notificationPermission === 'granted' ? 'Allowed' : 'Denied / Off'}
                      </button>
                      {deliveredNotifications.length > 0 && (
                        <button
                          type="button"
                          onClick={() => setDeliveredNotifications([])}
                          className="min-h-[32px] px-2.5 rounded-lg text-[11px] font-medium text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)]"
                        >
                          Clear Shade
                        </button>
                      )}
                    </div>
                  </div>

                  {lastNotificationNotice && (
                    <p className="font-mono text-[11px] text-[var(--ds-text-muted)]">
                      {lastNotificationNotice}
                    </p>
                  )}

                  {deliveredNotifications.length === 0 ? (
                    <p className="text-xs text-[var(--ds-text-muted)]">
                      Allow notifications above and trigger a result, WorkManager sync, or
                      call-state toggle to preview privacy-safe Android alerts and tap-to-open
                      deep-linking.
                    </p>
                  ) : (
                    <div className="space-y-2">
                      {deliveredNotifications.map((item) => (
                        <button
                          key={item.id}
                          type="button"
                          onClick={() => handleTapDeliveredNotification(item)}
                          className="w-full text-left p-3 rounded-xl bg-[var(--ds-canvas)] border border-[var(--ds-border)] hover:border-[#6425A5] transition-colors space-y-1"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="text-xs font-semibold text-[var(--ds-text-primary)] truncate">
                              {item.title}
                            </span>
                            <span className="font-mono text-[10px] text-[var(--ds-purple-soft-text)] shrink-0">
                              {item.actionLabel}
                            </span>
                          </div>
                          <p className="text-[11px] leading-relaxed text-[var(--ds-text-secondary)]">
                            {item.body}
                          </p>
                          <p className="font-mono text-[10px] text-[var(--ds-text-muted)]">
                            Channel: {item.channelId} · VISIBILITY_PRIVATE: {item.lockScreenPreview}
                          </p>
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              </SignalCard>

              {/* Phase 09 Model Evaluation & Selection Card */}
              <SignalCard className="space-y-4">
                <SignalSectionHeader
                  title="Pretrained Anti-Spoofing Model Selection"
                  supportingText="Documented in docs/AI_MODEL_CARD.md · Export reproducible ONNX graph via tools/export_aasist_onnx.py."
                />
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  {MODEL_RESEARCH_COMPARISON.map((candidate) => {
                    const isSelected = selectedModelProfile === candidate.id;
                    return (
                      <button
                        key={candidate.id}
                        type="button"
                        onClick={() => setSelectedModelProfile(candidate.id)}
                        className={`text-left p-3.5 rounded-xl border space-y-2 transition-colors ${
                          isSelected
                            ? 'border-[#6425A5] bg-[#6425A5]/12'
                            : 'border-[var(--ds-border)] bg-[var(--ds-canvas)] hover:border-[#6425A5]/60'
                        }`}
                      >
                        <div className="flex items-center justify-between gap-2">
                          <p className="text-xs font-bold text-[var(--ds-text-primary)]">
                            {candidate.name}
                          </p>
                          <span
                            className={`font-mono text-[10px] px-2 py-0.5 rounded-md ${
                              candidate.decision === 'selected'
                                ? 'bg-[#6425A5] text-[#F5F0E8]'
                                : 'bg-[var(--ds-container)] text-[var(--ds-text-muted)]'
                            }`}
                          >
                            {candidate.decision === 'selected' ? 'SELECTED' : 'DEFERRED'}
                          </span>
                        </div>
                        <p className="font-mono text-[11px] text-[var(--ds-text-secondary)]">
                          {candidate.license} · {candidate.estimatedOnnxSize}
                        </p>
                        <p className="font-mono text-[10px] text-[var(--ds-text-muted)]">
                          {candidate.inputShape}
                        </p>
                        <p className="text-[11px] leading-relaxed text-[var(--ds-text-secondary)]">
                          {candidate.rationale}
                        </p>
                      </button>
                    );
                  })}
                </div>
              </SignalCard>

              {/* Phase 08–09 Signal Scan & QA Audio Verifier */}
              <SignalCard className="space-y-4">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <SignalSectionHeader
                    title="Signal Scan & Preprocessing QA"
                    supportingText="Load a 48 kHz stereo clip or trigger edge cases to verify resampling, Signal Scan animation, cancellation, and honest missing-asset handling."
                  />
                  <div className="flex flex-wrap gap-2 shrink-0">
                    <SignalButton
                      variant="secondary"
                      onClick={() => triggerVoiceLabQa('stereo_48k_long_sample')}
                      className="min-h-[40px] px-3 text-xs"
                    >
                      <FileAudio className="w-3.5 h-3.5" aria-hidden="true" />
                      48 kHz Stereo (9s)
                    </SignalButton>
                    <SignalButton
                      variant="ghost"
                      onClick={() => triggerVoiceLabQa('valid_wav_sample')}
                      className="min-h-[40px] px-3 text-xs"
                    >
                      16 kHz Mono (3s)
                    </SignalButton>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2">
                  {(
                    [
                      ['missing_metadata', 'Missing Metadata', 'neutral'],
                      ['unsupported_format', 'Unsupported Format', 'warning'],
                      ['empty_file', 'Empty File (0 B)', 'warning'],
                      ['file_too_large', 'Too Large (>25 MB)', 'warning'],
                      ['recording_too_long', 'Too Long (>10 min)', 'warning'],
                      ['corrupted_file', 'Corrupted Audio', 'warning'],
                      ['user_cancelled', 'User Cancelled', 'neutral'],
                    ] as [VoiceLabQaScenario, string, 'neutral' | 'warning'][]
                  ).map(([scenario, label, tone]) => (
                    <SignalButton
                      key={scenario}
                      variant={
                        qaVoiceLabTrigger?.scenario === scenario
                          ? tone === 'warning'
                            ? 'danger'
                            : 'secondary'
                          : 'ghost'
                      }
                      onClick={() => triggerVoiceLabQa(scenario)}
                      className="min-h-[36px] px-3 text-xs"
                    >
                      {label}
                    </SignalButton>
                  ))}
                </div>
              </SignalCard>

              {/* Interactive Android Quick Settings Shade Simulator */}
              <SignalCard className="space-y-4">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <SignalSectionHeader
                    title="Android Quick Settings Tile Preview"
                    supportingText="Tap the tile below to verify deep-link navigation to Voice Lab and live subtitle sync."
                  />
                  <SignalButton
                    variant="ghost"
                    onClick={() => {
                      setOnboardingCompleted(true);
                      handleNavigateTopBar('settings');
                    }}
                    className="min-h-[38px] px-3 text-xs shrink-0"
                  >
                    <LayoutGrid className="w-3.5 h-3.5" aria-hidden="true" />
                    Open Setup Guide
                  </SignalButton>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-[220px_1fr] gap-4 items-center">
                  <button
                    type="button"
                    disabled={quickTileAvailability === 'unavailable_device'}
                    onClick={handleTapQuickTile}
                    className={`w-full min-h-[76px] px-4 py-3 rounded-2xl border text-left flex items-center gap-3 transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)] ${
                      quickTileAvailability === 'unavailable_device'
                        ? 'bg-[var(--ds-container)] border-[var(--ds-border)] opacity-55 cursor-not-allowed'
                        : quickTilePresentation.isActive
                          ? 'bg-[#6425A5] border-[#6425A5] text-[#F5F0E8] hover:brightness-110'
                          : 'bg-[var(--ds-canvas)] border-[var(--ds-border)] text-[var(--ds-text-primary)] hover:border-[#6425A5]'
                    }`}
                  >
                    <span
                      className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 ${
                        quickTilePresentation.isActive &&
                        quickTileAvailability !== 'unavailable_device'
                          ? 'bg-[#F5F0E8]/15 text-[#F5F0E8]'
                          : 'bg-[var(--ds-container)] text-[var(--ds-purple-soft-text)]'
                      }`}
                    >
                      <Shield className="w-5 h-5" aria-hidden="true" />
                    </span>
                    <span className="min-w-0">
                      <span className="block text-sm font-semibold truncate">
                        {quickTilePresentation.label}
                      </span>
                      <span
                        className={`block font-mono text-[11px] truncate ${
                          quickTilePresentation.isActive &&
                          quickTileAvailability !== 'unavailable_device'
                            ? 'text-[#F5F0E8]/85'
                            : 'text-[var(--ds-text-muted)]'
                        }`}
                      >
                        {quickTileAvailability === 'unavailable_device'
                          ? 'Unavailable'
                          : quickTilePresentation.subtitle}
                      </span>
                    </span>
                  </button>

                  <div className="space-y-2.5">
                    <p className="text-xs font-semibold text-[var(--ds-text-muted)]">
                      Tile Availability &amp; WorkManager Controls
                    </p>
                    <div className="flex flex-wrap gap-2">
                      {(
                        [
                          ['available_not_added', 'Not Added'],
                          ['added', 'Added'],
                          ['unavailable_device', 'Unsupported Device'],
                        ] as [QuickTileAvailabilityKey, string][]
                      ).map(([stateKey, label]) => (
                        <SignalButton
                          key={stateKey}
                          variant={
                            quickTileAvailability === stateKey
                              ? stateKey === 'unavailable_device'
                                ? 'danger'
                                : 'secondary'
                              : 'ghost'
                          }
                          onClick={() => setQuickTileAvailability(stateKey)}
                          className="min-h-[36px] px-3 text-xs"
                        >
                          {label}
                        </SignalButton>
                      ))}
                      <SignalButton
                        variant="ghost"
                        onClick={handleRunMaintenanceCheck}
                        className="min-h-[36px] px-3 text-xs"
                      >
                        <RefreshCw className="w-3.5 h-3.5" aria-hidden="true" />
                        Run WorkManager Sync
                      </SignalButton>
                    </div>
                  </div>
                </div>
              </SignalCard>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">
                <SignalCard>
                  <SignalSectionHeader
                    title="Live Runtime & Background State"
                    supportingText="Zero idle foreground services · Lifecycle-bound Telephony."
                  />
                  <div className="mt-4">
                    <SignalKeyValueRow
                      label="Top Bar Status"
                      value={callStatusMeta.topBarStatus}
                      valueTone={callStatusMeta.isWarning ? 'crimson' : 'muted'}
                    />
                    <SignalKeyValueRow
                      label="Quick Settings Tile"
                      value={
                        quickTileAvailability === 'added'
                          ? `ADDED (${quickTilePresentation.subtitle})`
                          : quickTileAvailability === 'unavailable_device'
                            ? 'UNSUPPORTED DEVICE'
                            : 'AVAILABLE · NOT ADDED'
                      }
                      valueTone={
                        quickTileAvailability === 'added'
                          ? 'safe'
                          : quickTileAvailability === 'unavailable_device'
                            ? 'crimson'
                            : 'muted'
                      }
                    />
                    <SignalKeyValueRow
                      label="Foreground Service"
                      value="NONE (battery-safe)"
                      valueTone="safe"
                    />
                    <SignalKeyValueRow
                      label="Active Route"
                      value={`/${activeRoute} · ${activeRouteTitle}`}
                      valueTone="purple"
                    />
                  </div>
                </SignalCard>

                <SignalCard className="space-y-4">
                  <SignalSectionHeader
                    title="QA Call-State Verifier (Preview Only)"
                    supportingText="Simulate supported Android telephony states to verify live Home & Tile sync."
                  />
                  <div className="space-y-2">
                    <p className="text-xs font-semibold text-[var(--ds-text-muted)]">
                      Android Telephony &amp; Reliability States
                    </p>
                    <div className="grid grid-cols-2 gap-2">
                      {(
                        [
                          ['not_enabled', 'Off (Default)', 'neutral'],
                          ['no_call_detected', 'No Call', 'neutral'],
                          ['call_detected_ringing', 'Call Ringing', 'warning'],
                          ['call_detected_audio_unavailable', 'Call — No Audio', 'warning'],
                          ['authorized_audio_available', 'Auth Audio', 'neutral'],
                          ['permission_denied', 'Perm Denied', 'warning'],
                          ['unsupported_device', 'No Telephony', 'neutral'],
                          ['interrupted', 'Interrupted', 'warning'],
                        ] as [CallMonitoringStatusKey, string, 'neutral' | 'warning'][]
                      ).map(([key, label, tone]) => (
                        <SignalButton
                          key={key}
                          variant={
                            callMonitoringStatus === key
                              ? tone === 'warning'
                                ? 'danger'
                                : 'secondary'
                              : 'ghost'
                          }
                          onClick={() => {
                            setCallMonitoringStatus(key);
                            if (key === 'permission_denied') {
                              setPhoneStatePermission('denied');
                              setCallStateDetectionEnabled(false);
                            } else if (
                              key === 'no_call_detected' ||
                              key === 'call_detected_ringing' ||
                              key === 'call_detected_audio_unavailable'
                            ) {
                              setPhoneStatePermission('granted');
                              setCallStateDetectionEnabled(true);
                            } else if (key === 'not_enabled') {
                              setCallStateDetectionEnabled(false);
                            }
                            handleNavigateBottom('home');
                          }}
                          className="min-h-[38px] px-2.5 text-xs"
                        >
                          {label}
                        </SignalButton>
                      ))}
                    </div>
                  </div>
                </SignalCard>
              </div>

              <SignalCard className="space-y-4">
                <SignalSectionHeader
                  title="Navigation & Onboarding Controls"
                  supportingText="Verify end-to-end routing across Home, Voice Lab, History, Safety, Privacy Center, Settings, and Onboarding."
                />
                <div className="flex flex-wrap gap-2.5">
                  {BOTTOM_NAV_DESTINATIONS.map((dest) => (
                    <SignalButton
                      key={dest.route}
                      variant={activeRoute === dest.route ? 'secondary' : 'ghost'}
                      onClick={() => {
                        setOnboardingCompleted(true);
                        handleNavigateBottom(dest.route);
                      }}
                      className="min-h-[42px] px-3.5 text-xs"
                    >
                      {dest.label}
                    </SignalButton>
                  ))}
                  <SignalButton
                    variant={activeRoute === 'settings' ? 'secondary' : 'ghost'}
                    onClick={() => {
                      setOnboardingCompleted(true);
                      handleNavigateTopBar('settings');
                    }}
                    className="min-h-[42px] px-3.5 text-xs"
                  >
                    Settings
                  </SignalButton>
                  <SignalButton
                    variant="ghost"
                    onClick={handleResetFirstRun}
                    className="min-h-[42px] px-3.5 text-xs"
                  >
                    <RotateCcw className="w-3.5 h-3.5" aria-hidden="true" />
                    Test First-Run Onboarding
                  </SignalButton>
                </div>
              </SignalCard>
            </div>
          </section>
        )}

        {activeSection === 'identity' && (
          <section className="space-y-10">
            <div className="space-y-2 max-w-2xl">
              <h1 className="text-3xl font-bold tracking-tight text-[var(--ds-text-primary)]">
                DARK SIGNAL Visual Identity System
              </h1>
              <p className="text-base leading-relaxed text-[var(--ds-text-secondary)]">
                Four signature acoustic-security visuals paired with the exact four-color brand
                palette and Space Grotesk, Inter, and JetBrains Mono typography.
              </p>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <SignalCard className="space-y-5">
                <div className="flex items-start justify-between gap-4">
                  <SignalSectionHeader
                    title="01. Signal Core"
                    supportingText="24-tick radial security emblem switching between Royal Purple armed and Crimson Red high-risk alert."
                  />
                  <SignalCore isHighRisk={coreHighRisk} size={88} />
                </div>
                <div className="flex items-center gap-3">
                  <SignalButton
                    variant={!coreHighRisk ? 'secondary' : 'ghost'}
                    onClick={() => setCoreHighRisk(false)}
                    className="min-h-[44px] text-xs"
                  >
                    Armed Core
                  </SignalButton>
                  <SignalButton
                    variant={coreHighRisk ? 'danger' : 'ghost'}
                    onClick={() => setCoreHighRisk(true)}
                    className="min-h-[44px] text-xs"
                  >
                    High-Risk Alert
                  </SignalButton>
                </div>
              </SignalCard>

              <SignalCard className="space-y-5">
                <div className="flex items-center justify-between gap-4">
                  <SignalSectionHeader
                    title="02. Protection Ring"
                    supportingText="Circular sweep indicator reflecting real service status rather than static claims."
                  />
                  <ProtectionRing
                    coverageFraction={coreHighRisk ? 0.25 : 0}
                    statusTitle={coreHighRisk ? 'Call' : 'Manual'}
                    statusSubtitle={coreHighRisk ? 'No Audio' : 'Shield Off'}
                    isWarning={coreHighRisk}
                    size={110}
                  />
                </div>
                <p className="font-mono text-xs text-[var(--ds-text-muted)]">
                  Composable: ProtectionRing(coverageFraction, statusTitle, statusSubtitle)
                </p>
              </SignalCard>

              <SignalCard className="space-y-5">
                <SignalSectionHeader
                  title="03. Voice Pulse"
                  supportingText="Calibrated amplitude visualizer communicating Standby, Listening, Analyzing, and Alert states."
                />
                <VoicePulse mode={pulseMode} />
                <div className="flex flex-wrap gap-2">
                  {(['standby', 'listening', 'analyzing', 'alert'] as VoicePulseMode[]).map(
                    (mode) => (
                      <SignalButton
                        key={mode}
                        variant={
                          pulseMode === mode
                            ? mode === 'alert'
                              ? 'danger'
                              : 'secondary'
                            : 'ghost'
                        }
                        onClick={() => setPulseMode(mode)}
                        className="min-h-[40px] px-3.5 text-xs capitalize"
                      >
                        {mode}
                      </SignalButton>
                    ),
                  )}
                </div>
              </SignalCard>

              <SignalCard className="space-y-5">
                <SignalSectionHeader
                  title="04. Threat Meter"
                  supportingText="4-segment calibrated risk gauge pairing icon, explicit tier label, and tabular index."
                />
                <ThreatMeter tier={meterTier} signalIndex={meterScoreMap[meterTier]} />
                <div className="flex flex-wrap gap-2">
                  {(['UNVERIFIED', 'INCONCLUSIVE', 'LOW', 'ELEVATED', 'HIGH'] as RiskTier[]).map(
                    (tier) => (
                      <SignalButton
                        key={tier}
                        variant={
                          meterTier === tier
                            ? tier === 'HIGH'
                              ? 'danger'
                              : 'secondary'
                            : 'ghost'
                        }
                        onClick={() => setMeterTier(tier)}
                        className="min-h-[40px] px-3.5 text-xs"
                      >
                        {tier}
                      </SignalButton>
                    ),
                  )}
                </div>
              </SignalCard>
            </div>

            <div className="space-y-4">
              <SignalSectionHeader
                title="Exact Brand Palette"
                supportingText="Click any swatch to copy the hex token."
              />
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
                {CORE_BRAND_COLORS.map((color) => {
                  const isCopied = copiedHex === color.hex;
                  return (
                    <button
                      key={color.hex}
                      type="button"
                      onClick={() => handleCopyHex(color.hex)}
                      className="text-left bg-[var(--ds-surface)] border border-[var(--ds-border)] rounded-2xl p-4 space-y-4 hover:border-[#6425A5] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
                    >
                      <div
                        className="h-20 w-full rounded-xl border border-[var(--ds-border)] flex items-end justify-end p-2.5"
                        style={{ backgroundColor: color.hex }}
                      >
                        <span className="inline-flex items-center gap-1.5 px-2 py-1 rounded-md bg-[#101014]/85 text-[#F5F0E8] font-mono text-xs tabular-nums">
                          {isCopied ? (
                            <>
                              <Check className="w-3.5 h-3.5" aria-hidden="true" />
                              Copied
                            </>
                          ) : (
                            <>
                              <Copy className="w-3.5 h-3.5" aria-hidden="true" />
                              {color.hex}
                            </>
                          )}
                        </span>
                      </div>
                      <div className="space-y-1">
                        <p className="text-sm font-semibold text-[var(--ds-text-primary)]">
                          {color.name}
                        </p>
                        <p className="text-xs text-[var(--ds-text-muted)]">{color.role}</p>
                        <p className="font-mono text-[11px] text-[var(--ds-text-secondary)]">
                          {color.contrastNote}
                        </p>
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <SignalCard>
                <SignalSectionHeader
                  title="Crafted Dual-Theme Surface Matrix"
                  supportingText="Light mode uses warm Off-White (#F5F0E8) and crisp White elevated cards."
                />
                <div className="mt-4">
                  {SURFACE_PAIRS.map((pair) => (
                    <SignalKeyValueRow
                      key={pair.role}
                      label={pair.role}
                      value={`Dark ${pair.darkHex} · Light ${pair.lightHex}`}
                    />
                  ))}
                </div>
              </SignalCard>

              <SignalCard>
                <SignalSectionHeader
                  title="Typography Hierarchy"
                  supportingText="Space Grotesk headings · Inter body prose · JetBrains Mono technical readouts."
                />
                <div className="mt-4 divide-y divide-[var(--ds-border)]">
                  {DARK_SIGNAL_TYPOGRAPHY.map((item) => (
                    <div key={item.name} className="py-3.5 first:pt-0 last:pb-0 space-y-1">
                      <div className="flex items-center justify-between gap-2 text-xs text-[var(--ds-text-muted)]">
                        <span className="font-mono">{item.fontFamily}</span>
                        <span className="font-mono tabular-nums">
                          {item.size} / {item.lineHeight}
                        </span>
                      </div>
                      <p
                        className={`text-[var(--ds-text-primary)] truncate ${
                          item.fontFamily === 'Space Grotesk'
                            ? 'font-display font-bold text-base'
                            : item.fontFamily === 'JetBrains Mono'
                              ? 'font-mono text-xs tabular-nums'
                              : 'text-sm'
                        }`}
                      >
                        {item.sample}
                      </p>
                    </div>
                  ))}
                </div>
              </SignalCard>
            </div>
          </section>
        )}

        {activeSection === 'components' && (
          <section className="space-y-8">
            <div className="space-y-2 max-w-2xl">
              <h1 className="text-3xl font-bold tracking-tight text-[var(--ds-text-primary)]">
                Reusable Compose &amp; UI Component System
              </h1>
              <p className="text-base leading-relaxed text-[var(--ds-text-secondary)]">
                Interactive verification of buttons, risk labels, input fields, modal dialogs, and
                all five usability feedback states.
              </p>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <SignalCard className="space-y-5">
                <SignalSectionHeader
                  title="Buttons & Dialog Triggers"
                  supportingText="48dp minimum touch targets with Royal Purple secondary actions and Crimson Red high-risk warnings."
                />
                <div className="flex flex-wrap gap-3">
                  <SignalButton variant="primary" onClick={() => setActiveSection('shell')}>
                    Primary Action
                  </SignalButton>
                  <SignalButton variant="secondary" onClick={() => setDialogMode('neutral')}>
                    Open Info Dialog
                  </SignalButton>
                  <SignalButton variant="danger" onClick={() => setDialogMode('danger')}>
                    High-Risk Alert Dialog
                  </SignalButton>
                  <SignalButton
                    variant="ghost"
                    onClick={() => setThemeMode(themeMode === 'dark' ? 'light' : 'dark')}
                  >
                    Toggle Theme
                  </SignalButton>
                </div>
              </SignalCard>

              <SignalCard className="space-y-5">
                <SignalSectionHeader
                  title="Accessible Input Field"
                  supportingText="Royal Purple focus border and Crimson Red error state with explicit icon + plain-language message."
                />
                <SignalTextField
                  id="component-demo-input"
                  label="Trusted Contact Safe Word"
                  value={sampleFieldValue}
                  onChange={(val) => {
                    setSampleFieldValue(val);
                    if (val.trim().length >= 4) setShowFieldError(false);
                  }}
                  placeholder="Enter a memorable verification phrase"
                  supportingText="Used to verify family callers off-script."
                  errorMessage={
                    showFieldError
                      ? 'Safe word must contain at least 4 characters.'
                      : undefined
                  }
                />
                <div className="flex gap-3">
                  <SignalButton
                    variant="ghost"
                    onClick={() => setShowFieldError((prev) => !prev)}
                    className="min-h-[40px] text-xs"
                  >
                    {showFieldError ? 'Clear Validation Error' : 'Simulate Validation Error'}
                  </SignalButton>
                </div>
              </SignalCard>
            </div>

            <SignalCard className="space-y-5">
              <SignalSectionHeader
                title="Non-Color-Only Risk Labels"
                supportingText="Every tier pairs an accessible icon, label, border, and high-contrast container."
              />
              <div className="flex flex-wrap gap-3">
                <SignalRiskLabel tier="UNVERIFIED" />
                <SignalRiskLabel tier="LOW" />
                <SignalRiskLabel tier="ELEVATED" />
                <SignalRiskLabel tier="HIGH" />
              </div>
            </SignalCard>

            <div className="space-y-4">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <SignalSectionHeader
                  title="Usability State Views"
                  supportingText="Standardized Loading, Empty, Error, Success, and Permission-Denied templates."
                />
                <div className="flex flex-wrap gap-2">
                  {(
                    [
                      ['loading', 'Loading'],
                      ['empty', 'Empty'],
                      ['error', 'Error'],
                      ['success', 'Success'],
                      ['permission_denied', 'Permission Denied'],
                    ] as [UsabilityStateKind, string][]
                  ).map(([kind, label]) => (
                    <SignalButton
                      key={kind}
                      variant={
                        previewStateKind === kind
                          ? kind === 'error' || kind === 'permission_denied'
                            ? 'danger'
                            : 'secondary'
                          : 'ghost'
                      }
                      onClick={() => setPreviewStateKind(kind)}
                      className="min-h-[40px] px-3.5 text-xs"
                    >
                      {label}
                    </SignalButton>
                  ))}
                </div>
              </div>

              {previewStateKind === 'loading' && (
                <SignalStateView
                  kind="loading"
                  title="Initializing Acoustic Pipeline"
                  supportingText="Preparing local audio buffers and verifying device microphone capabilities."
                />
              )}
              {previewStateKind === 'empty' && (
                <SignalStateView
                  kind="empty"
                  title="No Voice Verifications Recorded"
                  supportingText="Run your first voice sample inspection in Voice Lab to populate local verification history."
                  actionLabel="Analyze Audio"
                  onAction={() => {
                    setOnboardingCompleted(true);
                    handleNavigateBottom('voice_lab');
                    setActiveSection('shell');
                  }}
                />
              )}
              {previewStateKind === 'error' && (
                <SignalStateView
                  kind="error"
                  title="Audio Stream Interrupted"
                  supportingText="Another application claimed the microphone input before verification could complete."
                  actionLabel="Retry Verification"
                  onAction={() => setPreviewStateKind('loading')}
                />
              )}
              {previewStateKind === 'success' && (
                <SignalStateView
                  kind="success"
                  title="Verification Configuration Saved"
                  supportingText="Your DARK SIGNAL theme and security controls are active across all screens."
                  actionLabel="Return to App Shell"
                  onAction={() => setActiveSection('shell')}
                />
              )}
              {previewStateKind === 'permission_denied' && (
                <SignalStateView
                  kind="permission_denied"
                  title="Microphone Permission Required"
                  supportingText="VoiceTrust AI needs microphone access only while you actively verify a voice sample."
                  actionLabel="Review Permission Policy"
                  onAction={() => setDialogMode('neutral')}
                />
              )}
            </div>
          </section>
        )}

        {activeSection === 'packages' && (
          <section className="space-y-8">
            <div className="space-y-2 max-w-2xl">
              <h1 className="text-3xl font-bold tracking-tight text-[var(--ds-text-primary)]">
                Preserved MVVM Package Architecture
              </h1>
              <p className="text-base leading-relaxed text-[var(--ds-text-secondary)]">
                Phase 06 adds VoiceTrustQuickTileService, QuickTileHelper (manual Edit + API 33+
                user-confirmed prompt), WorkManager periodic upkeep, and Settings setup guidance
                within the preserved DARK SIGNAL architecture.
              </p>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-[360px_1fr] gap-6 items-start">
              <div className="bg-[var(--ds-surface)] border border-[var(--ds-border)] rounded-2xl divide-y divide-[var(--ds-border)] overflow-hidden">
                {ANDROID_PACKAGES.map((pkg) => {
                  const isSelected = pkg.id === selectedPackage.id;
                  return (
                    <button
                      key={pkg.id}
                      type="button"
                      onClick={() => setSelectedPackageId(pkg.id)}
                      className={`w-full text-left px-5 py-3.5 min-h-[56px] flex items-center justify-between gap-4 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-[var(--ds-purple)] ${
                        isSelected
                          ? 'bg-[var(--ds-container)] text-[var(--ds-text-primary)]'
                          : 'bg-transparent text-[var(--ds-text-secondary)] hover:bg-[var(--ds-container)]/50'
                      }`}
                    >
                      <div className="min-w-0">
                        <p className="font-mono text-sm font-semibold truncate">{pkg.id}</p>
                        <p className="text-xs text-[var(--ds-text-muted)] truncate">
                          {pkg.layer} · {pkg.files.length}{' '}
                          {pkg.files.length === 1 ? 'file' : 'files'}
                        </p>
                      </div>
                      <ChevronRight
                        className={`w-4 h-4 shrink-0 ${
                          isSelected ? 'text-[#6425A5]' : 'text-[var(--ds-text-muted)]'
                        }`}
                        aria-hidden="true"
                      />
                    </button>
                  );
                })}
              </div>

              <SignalCard className="space-y-5">
                <div className="space-y-1.5">
                  <p className="font-mono text-xs text-[var(--ds-purple-soft-text)]">
                    {selectedPackage.packagePath} · {selectedPackage.layer} Layer
                  </p>
                  <h2 className="text-2xl font-bold text-[var(--ds-text-primary)]">
                    Package: {selectedPackage.id}
                  </h2>
                  <p className="text-sm leading-relaxed text-[var(--ds-text-secondary)]">
                    {selectedPackage.responsibility}
                  </p>
                </div>

                <div className="space-y-2">
                  <h3 className="text-xs font-semibold text-[var(--ds-text-muted)]">
                    Kotlin Source Files
                  </h3>
                  <div className="bg-[var(--ds-canvas)] border border-[var(--ds-border)] rounded-xl px-4 py-1">
                    {selectedPackage.files.map((file) => (
                      <SignalKeyValueRow
                        key={file}
                        label={file}
                        value={`${selectedPackage.packagePath}.${file.replace('.kt', '')}`}
                        valueTone="muted"
                      />
                    ))}
                  </div>
                </div>

                <div className="space-y-2">
                  <h3 className="text-xs font-semibold text-[var(--ds-text-muted)]">
                    Primary Contract
                  </h3>
                  <pre className="bg-[var(--ds-canvas)] border border-[var(--ds-border)] rounded-xl p-4 overflow-x-auto font-mono text-xs leading-relaxed text-[var(--ds-text-primary)]">
                    <code>{selectedPackage.contractPreview}</code>
                  </pre>
                </div>
              </SignalCard>
            </div>
          </section>
        )}
      </main>

      <footer className="border-t border-[var(--ds-border)] py-6">
        <div className="max-w-7xl mx-auto px-6 lg:px-8 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-[var(--ds-text-muted)]">
          <span>
            {BRAND_IDENTITY.appName} · {BRAND_IDENTITY.systemName}
          </span>
          <span>{BRAND_IDENTITY.tagline}</span>
        </div>
      </footer>

      <EnvironmentReportModal
        isOpen={isReportOpen}
        onClose={() => setIsReportOpen(false)}
      />

      <SignalAlertDialog
        isOpen={dialogMode !== 'none'}
        isHighRisk={dialogMode === 'danger'}
        title={
          dialogMode === 'danger'
            ? 'High-Risk Synthetic Voice Warning'
            : 'Audio Permission Policy'
        }
        message={
          dialogMode === 'danger'
            ? 'This confirmation pattern uses Crimson Red (#A30D32) paired with an explicit warning icon and plain-language guidance before critical security actions.'
            : 'VoiceTrust AI requests microphone access strictly during user-initiated verification sessions and processes audio locally.'
        }
        confirmLabel={dialogMode === 'danger' ? 'Acknowledge Warning' : 'Understood'}
        onConfirm={() => setDialogMode('none')}
        onDismiss={() => setDialogMode('none')}
      />
    </div>
  );
}
