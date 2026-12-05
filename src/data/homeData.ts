import { RiskTier } from '../theme/tokens';

export type AnalysisOutcomeStatus = 'COMPLETED' | 'INCONCLUSIVE' | 'FAILED';

export interface VoiceAnalysisRecord {
  id: string;
  sourceLabel: string;
  analyzedAtEpochMs: number;
  durationSeconds: number;
  riskTier: RiskTier;
  analysisStatus: AnalysisOutcomeStatus;
  syntheticScorePercent?: number | null;
  peakLogitMargin?: number | null;
  rawSpoofLogit?: number | null;
  rawBonaFideLogit?: number | null;
  segmentCount?: number;
  inferenceLatencyMs?: number | null;
  modelName: string;
  modelVersion: string;
  explanationSummary: string;
  scoreMeaning: string;
  limitationsText: string;
  recommendedSteps: string[];
  failureReason?: string | null;
}

export interface SafetyTip {
  id: string;
  title: string;
  body: string;
}

export type CallMonitoringStatusKey =
  | 'not_enabled'
  | 'no_call_detected'
  | 'call_detected_ringing'
  | 'call_detected_audio_unavailable'
  | 'authorized_audio_available'
  | 'permission_denied'
  | 'unsupported_device'
  | 'interrupted';

export type PhoneStatePermissionState = 'not_requested' | 'granted' | 'denied';

export type ActivityViewOverride = 'actual' | 'loading' | 'error';

export const SAFETY_TIPS: SafetyTip[] = [
  {
    id: 'callback',
    title: 'Hang Up and Call Back',
    body: 'If someone claiming to be a relative or bank demands urgent money, hang up and dial their saved number directly.',
  },
  {
    id: 'safeword',
    title: 'Use a Family Safe Word',
    body: 'Agree on a private question or phrase with loved ones that an AI voice clone trained on public audio cannot guess.',
  },
  {
    id: 'otp',
    title: 'Never Share One-Time Codes',
    body: 'Real banks and support teams never ask you to read back an SMS verification code or approve an unexpected transfer.',
  },
  {
    id: 'pause',
    title: 'Slow Down Urgent Requests',
    body: 'Voice-cloning scams rely on panic. Taking 30 seconds to verify via a second channel breaks almost every scam script.',
  },
];

export const CALL_MONITORING_COPY: Record<
  CallMonitoringStatusKey,
  {
    label: string;
    statusBadge: string;
    topBarStatus: string;
    ringTitle: string;
    ringSubtitle: string;
    ringProgress: number;
    headline: string;
    overviewSummary: string;
    explanation: string;
    isWarning: boolean;
    isSafe?: boolean;
  }
> = {
  not_enabled: {
    label: 'Call-State Detection Off',
    statusBadge: 'Auto-Shield Off',
    topBarStatus: 'Auto-Shield Off · Manual Check',
    ringTitle: 'Manual',
    ringSubtitle: 'Shield Off',
    ringProgress: 0,
    headline: 'Manual Verification Mode',
    overviewSummary:
      'Call-state detection is off. Enable it below for call alerts, or analyze any clip on demand.',
    explanation:
      'Optional call-state detection is off. Enable it to see when a call is active, or open Voice Lab anytime to inspect a recording.',
    isWarning: false,
  },
  no_call_detected: {
    label: 'No call detected',
    statusBadge: 'Call-State Active',
    topBarStatus: 'Call-State Active · No Call Detected',
    ringTitle: 'Standby',
    ringSubtitle: 'No Call',
    ringProgress: 0.35,
    headline: 'Call-State Detection Active',
    overviewSummary:
      'No call detected. Android restricts cellular call audio—use Voice Lab to verify recordings.',
    explanation:
      'Monitoring Android call state without polling. Note: standard Android apps cannot directly capture live cellular call audio.',
    isWarning: false,
  },
  call_detected_ringing: {
    label: 'Call detected',
    statusBadge: 'Call Detected',
    topBarStatus: 'Call detected · Live audio unavailable',
    ringTitle: 'Ringing',
    ringSubtitle: 'No Audio',
    ringProgress: 0.35,
    headline: 'Incoming Call Detected',
    overviewSummary:
      'Call state detected—live cellular audio is unavailable on standard Android.',
    explanation:
      'An incoming phone call is ringing. Remember that VoiceTrust AI cannot listen to live cellular call audio—verify urgent requests calmly or inspect recordings in Voice Lab.',
    isWarning: true,
  },
  call_detected_audio_unavailable: {
    label: 'Call detected — live audio unavailable.',
    statusBadge: 'Live Audio Unavailable',
    topBarStatus: 'Call detected — live audio unavailable',
    ringTitle: 'Call',
    ringSubtitle: 'No Audio',
    ringProgress: 0.25,
    headline: 'Call detected — live audio unavailable.',
    overviewSummary:
      'Android does not grant ordinary third-party apps cellular call audio.',
    explanation:
      'An active phone call is in progress, and Android restricts ordinary apps from capturing cellular call audio. Hang up and call back on a saved number, or analyze a saved voice clip in Voice Lab.',
    isWarning: true,
  },
  authorized_audio_available: {
    label: 'Authorized audio available',
    statusBadge: 'Audio Source Ready',
    topBarStatus: 'Authorized Audio Ready · Voice Lab',
    ringTitle: 'Ready',
    ringSubtitle: 'Voice Lab',
    ringProgress: 0.5,
    headline: 'Authorized Audio Available',
    overviewSummary:
      'A user-initiated, legitimate audio source is ready for inspection in Voice Lab.',
    explanation:
      'An authorized, user-initiated audio source is available for analysis in Voice Lab.',
    isWarning: false,
    isSafe: true,
  },
  permission_denied: {
    label: 'Phone Permission Needed',
    statusBadge: 'Phone Permission Off',
    topBarStatus: 'Phone Permission Off · Manual Check',
    ringTitle: 'Manual',
    ringSubtitle: 'Phone Off',
    ringProgress: 0,
    headline: 'Manual Verification Mode',
    overviewSummary:
      'Call-state detection is off while Phone permission is denied. Voice Lab remains available.',
    explanation:
      'Call-state detection is unavailable while Phone permission is turned off. VoiceTrust AI will not ask again—enable it anytime in Android Settings.',
    isWarning: true,
  },
  unsupported_device: {
    label: 'Not Supported on This Device',
    statusBadge: 'Manual Only',
    topBarStatus: 'No Telephony · Manual Check',
    ringTitle: 'Manual',
    ringSubtitle: 'No Radio',
    ringProgress: 0,
    headline: 'Manual Verification Mode',
    overviewSummary:
      'This device has no cellular telephony hardware. Use Voice Lab to inspect recordings.',
    explanation:
      'This device does not expose Android cellular telephony hardware. You can still analyze audio recordings directly in Voice Lab.',
    isWarning: false,
  },
  interrupted: {
    label: 'Call Detection Interrupted',
    statusBadge: 'Listener Paused',
    topBarStatus: 'Call Listener Interrupted · Manual',
    ringTitle: 'Paused',
    ringSubtitle: 'Retry',
    ringProgress: 0.1,
    headline: 'Call-State Detection Interrupted',
    overviewSummary:
      'Android interrupted the telephony listener. Tap Retry below or analyze audio in Voice Lab.',
    explanation:
      'Android interrupted the telephony listener. Tap Retry or reopen the app to resume call-state detection.',
    isWarning: true,
  },
};

const HISTORY_STORAGE_KEY = 'voicetrust_analysis_history_v1';

export function loadStoredAnalysisRecords(): VoiceAnalysisRecord[] {
  try {
    const raw = window.localStorage.getItem(HISTORY_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as VoiceAnalysisRecord[]) : [];
  } catch {
    return [];
  }
}

export type QuickTileAvailabilityKey = 'available_not_added' | 'added' | 'unavailable_device';

export interface QuickTilePresentation {
  isActive: boolean;
  label: string;
  subtitle: string;
  targetRoute: 'voice_lab' | 'onboarding';
}

export function deriveQuickTilePresentation(params: {
  onboardingCompleted: boolean;
  callStateDetectionEnabled: boolean;
  phoneStatePermission: PhoneStatePermissionState;
  callMonitoringStatus: CallMonitoringStatusKey;
}): QuickTilePresentation {
  if (!params.onboardingCompleted) {
    return {
      isActive: false,
      label: 'VoiceTrust AI',
      subtitle: 'Finish Setup',
      targetRoute: 'onboarding',
    };
  }
  if (
    params.callStateDetectionEnabled &&
    params.phoneStatePermission === 'granted' &&
    params.callMonitoringStatus !== 'unsupported_device'
  ) {
    return {
      isActive: true,
      label: 'VoiceTrust AI',
      subtitle: 'Call-State On · Lab',
      targetRoute: 'voice_lab',
    };
  }
  if (params.callStateDetectionEnabled && params.phoneStatePermission !== 'granted') {
    return {
      isActive: false,
      label: 'VoiceTrust AI',
      subtitle: 'Phone Perm Off',
      targetRoute: 'voice_lab',
    };
  }
  return {
    isActive: false,
    label: 'VoiceTrust AI',
    subtitle: 'Open Voice Lab',
    targetRoute: 'voice_lab',
  };
}
