import React, { useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  AudioWaveform,
  Ban,
  Bell,
  BellOff,
  CheckCircle2,
  History,
  Home,
  LayoutGrid,
  Lightbulb,
  Lock,
  Phone,
  PhoneCall,
  PhoneIncoming,
  PhoneOff,
  RefreshCw,
  RotateCcw,
  Settings,
  ShieldCheck,
} from 'lucide-react';
import {
  ActivityViewOverride,
  CALL_MONITORING_COPY,
  CallMonitoringStatusKey,
  PhoneStatePermissionState,
  QuickTileAvailabilityKey,
  SAFETY_TIPS,
  VoiceAnalysisRecord,
} from '../data/homeData';
import {
  AppRouteKey,
  BOTTOM_NAV_DESTINATIONS,
  BottomNavRouteKey,
  NotificationPermissionState,
  TOP_BAR_DESTINATIONS,
} from '../navigation/destinations';
import { BRAND_IDENTITY, ThemeMode } from '../theme/tokens';
import { OnboardingPreviewFlow } from './OnboardingPreviewFlow';
import { ProtectionRing } from './SignalIdentityElements';
import {
  SignalAccentCard,
  SignalAlertDialog,
  SignalButton,
  SignalCard,
  SignalInAppAlertBanner,
  SignalKeyValueRow,
  SignalRiskLabel,
  SignalSectionHeader,
  SignalStateView,
  InAppAlertSeverity,
} from './SignalPrimitives';
import { AntiSpoofingModelInputSpec } from '../data/audioPreprocessingEngine';
import { FamilySafeWordMetadata } from '../data/safetyData';
import { AnalysisResultView } from './AnalysisResultView';
import { HistoryView } from './HistoryView';
import { PrivacyCenterView } from './PrivacyCenterView';
import { SafetyView } from './SafetyView';
import { VoiceLabPreview, VoiceLabQaTrigger } from './VoiceLabPreview';

export interface InAppBannerState {
  title: string;
  message: string;
  severity: InAppAlertSeverity;
  actionLabel?: string;
  targetRoute?: 'analysis_result' | 'settings' | 'home';
  targetRecordId?: string;
}

interface MobileShellPreviewProps {
  activeRoute: AppRouteKey;
  lastBottomRoute: BottomNavRouteKey;
  themeMode: ThemeMode;
  notificationPermission: NotificationPermissionState;
  phoneStatePermission: PhoneStatePermissionState;
  callMonitoringStatus: CallMonitoringStatusKey;
  quickTileAvailability: QuickTileAvailabilityKey;
  lastMaintenanceEpochMs: number | null;
  activityViewOverride: ActivityViewOverride;
  analysisRecords: VoiceAnalysisRecord[];
  selectedResultRecord: VoiceAnalysisRecord | null;
  inAppBanner: InAppBannerState | null;
  onDismissInAppBanner: () => void;
  onActionInAppBanner: () => void;
  onOpenAnalysisResult: (recordId: string) => void;
  onRecordSaved: (record: VoiceAnalysisRecord) => void;
  onDeleteAnalysisRecord: (recordId: string) => void;
  onClearAnalysisHistory: () => void;
  onRetryActivity: () => void;
  onUpdateNotificationPermission: (state: NotificationPermissionState) => void;
  onEnableCallStateDetection: () => void;
  onDisableCallStateDetection: () => void;
  onPhoneStatePermissionResult: (granted: boolean) => void;
  onRetryCallMonitoring: () => void;
  onUpdateQuickTileAvailability: (state: QuickTileAvailabilityKey) => void;
  onCompleteOnboarding: () => void;
  onReplayOnboarding: () => void;
  onExitOnboardingReplay: () => void;
  onNavigateBottom: (route: BottomNavRouteKey) => void;
  onNavigateTopBar: (route: 'settings' | 'privacy_center') => void;
  onNavigateBack: () => void;
  onChangeTheme: (mode: ThemeMode) => void;
  selectedModelSpec?: AntiSpoofingModelInputSpec;
  qaVoiceLabTrigger?: VoiceLabQaTrigger | null;
  safeWordMetadata: FamilySafeWordMetadata;
  revealedSafeWord: string | null;
  safeWordFeedback: string | null;
  safeWordError: string | null;
  dataActionFeedback: string | null;
  dataActionError: string | null;
  onSaveSafeWord: (phrase: string) => boolean;
  onRevealSafeWord: () => void;
  onHideSafeWord: () => void;
  onDisableSafeWord: () => void;
  onDeleteAllLocalData: () => void;
  onClearSafetyPrivacyFeedback: () => void;
}

const BOTTOM_ICONS: Record<BottomNavRouteKey, React.ComponentType<{ className?: string }>> = {
  home: Home,
  voice_lab: AudioWaveform,
  history: History,
  safety: ShieldCheck,
};

export function MobileShellPreview({
  activeRoute,
  lastBottomRoute,
  themeMode,
  notificationPermission,
  phoneStatePermission,
  callMonitoringStatus,
  quickTileAvailability,
  lastMaintenanceEpochMs,
  activityViewOverride,
  analysisRecords,
  selectedResultRecord,
  inAppBanner,
  onDismissInAppBanner,
  onActionInAppBanner,
  onOpenAnalysisResult,
  onRecordSaved,
  onDeleteAnalysisRecord,
  onClearAnalysisHistory,
  onRetryActivity,
  onUpdateNotificationPermission,
  onEnableCallStateDetection,
  onDisableCallStateDetection,
  onPhoneStatePermissionResult,
  onRetryCallMonitoring,
  onUpdateQuickTileAvailability,
  onCompleteOnboarding,
  onReplayOnboarding,
  onExitOnboardingReplay,
  onNavigateBottom,
  onNavigateTopBar,
  onNavigateBack,
  onChangeTheme,
  selectedModelSpec,
  qaVoiceLabTrigger,
  safeWordMetadata,
  revealedSafeWord,
  safeWordFeedback,
  safeWordError,
  dataActionFeedback,
  dataActionError,
  onSaveSafeWord,
  onRevealSafeWord,
  onHideSafeWord,
  onDisableSafeWord,
  onDeleteAllLocalData,
  onClearSafetyPrivacyFeedback,
}: MobileShellPreviewProps) {
  const [tipIndex, setTipIndex] = useState(0);
  const [showPrivacyRationale, setShowPrivacyRationale] = useState(false);
  const [showPrivacyOsPrompt, setShowPrivacyOsPrompt] = useState(false);
  const [showSettingsSimDialog, setShowSettingsSimDialog] = useState(false);
  const [showPhoneRationale, setShowPhoneRationale] = useState(false);
  const [showPhoneOsPrompt, setShowPhoneOsPrompt] = useState(false);
  const [showPhoneSettingsSimDialog, setShowPhoneSettingsSimDialog] = useState(false);
  const [showAddTileOsPrompt, setShowAddTileOsPrompt] = useState(false);
  const [tileFeedback, setTileFeedback] = useState<string | null>(null);

  const isOnboarding = activeRoute === 'onboarding' || activeRoute === 'onboarding_replay';
  const isAnalysisResult = activeRoute === 'analysis_result';
  const utilityRoute = TOP_BAR_DESTINATIONS.find((d) => d.route === activeRoute);
  const isDetailOrUtility = Boolean(utilityRoute) || isAnalysisResult;
  const currentBottom =
    BOTTOM_NAV_DESTINATIONS.find((d) => d.route === activeRoute) ??
    BOTTOM_NAV_DESTINATIONS.find((d) => d.route === lastBottomRoute) ??
    BOTTOM_NAV_DESTINATIONS[0];

  const callModel = CALL_MONITORING_COPY[callMonitoringStatus];
  const currentTip = SAFETY_TIPS[tipIndex % SAFETY_TIPS.length];

  const renderCallIcon = () => {
    switch (callMonitoringStatus) {
      case 'authorized_audio_available':
        return <PhoneCall className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />;
      case 'call_detected_ringing':
        return <PhoneIncoming className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />;
      case 'no_call_detected':
        return <Phone className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />;
      case 'interrupted':
        return <AlertTriangle className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />;
      default:
        return <PhoneOff className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />;
    }
  };

  if (isOnboarding) {
    return (
      <div
        aria-label="Android VoiceTrustAppRoot Onboarding Preview"
        className="flex flex-col h-full min-h-[700px] bg-[var(--ds-canvas)] border border-[var(--ds-border)] rounded-3xl overflow-hidden transition-colors duration-200"
      >
        <OnboardingPreviewFlow
          isReplay={activeRoute === 'onboarding_replay'}
          notificationPermission={notificationPermission}
          onUpdateNotificationPermission={onUpdateNotificationPermission}
          onComplete={onCompleteOnboarding}
          onExitReplay={onExitOnboardingReplay}
        />
      </div>
    );
  }

  return (
    <div
      aria-label="Android VoiceTrustAppRoot Live Preview"
      className="flex flex-col h-full min-h-[700px] bg-[var(--ds-canvas)] border border-[var(--ds-border)] rounded-3xl overflow-hidden transition-colors duration-200"
    >
      {/* Android SignalTopBar (Home displays real protection status + Settings shortcut) */}
      <div className="px-3 py-3 border-b border-[var(--ds-border)] bg-[var(--ds-canvas)] flex items-center justify-between gap-2">
        <div className="flex items-center gap-1 min-w-0">
          {isDetailOrUtility ? (
            <button
              type="button"
              onClick={onNavigateBack}
              aria-label="Navigate back"
              className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
          ) : (
            <span className="w-2 shrink-0" />
          )}

          <div className="min-w-0">
            <p className="font-display text-base font-bold tracking-tight text-[var(--ds-text-primary)] truncate">
              {isAnalysisResult
                ? 'Analysis Result'
                : utilityRoute
                  ? utilityRoute.title
                  : BRAND_IDENTITY.appName}
            </p>
            <p
              className={`font-mono text-[11px] truncate ${
                activeRoute === 'home' && callModel.isWarning
                  ? 'text-[var(--ds-warning)]'
                  : 'text-[var(--ds-text-muted)]'
              }`}
            >
              {isDetailOrUtility
                ? BRAND_IDENTITY.appName
                : activeRoute === 'home'
                  ? callModel.topBarStatus
                  : currentBottom.title}
            </p>
          </div>
        </div>

        {!isDetailOrUtility && (
          <div className="flex items-center gap-0.5 shrink-0">
            <button
              type="button"
              onClick={() => onNavigateTopBar('privacy_center')}
              aria-label="Open Privacy Center"
              title="Privacy Center"
              className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
            >
              <Lock className="w-[18px] h-[18px]" />
            </button>
            <button
              type="button"
              onClick={() => onNavigateTopBar('settings')}
              aria-label="Open Settings"
              title="Settings"
              className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
            >
              <Settings className="w-[18px] h-[18px]" />
            </button>
          </div>
        )}
      </div>

      {/* Screen Content */}
      <div className="flex-1 overflow-y-auto px-4 py-5 space-y-5">
        {inAppBanner && activeRoute !== 'analysis_result' && (
          <SignalInAppAlertBanner
            title={inAppBanner.title}
            message={inAppBanner.message}
            severity={inAppBanner.severity}
            actionLabel={inAppBanner.actionLabel}
            onAction={onActionInAppBanner}
            onDismiss={onDismissInAppBanner}
          />
        )}
        {activeRoute === 'home' && (
          <>
            {/* Protection Overview + Prominent Analyze Audio CTA */}
            <SignalAccentCard
              tone={callModel.isWarning ? 'crimson' : 'purple'}
              className="p-4 space-y-4"
            >
              <div className="flex items-center justify-between gap-3">
                <div className="space-y-1.5 min-w-0">
                  <span
                    className={`inline-flex items-center gap-1.5 px-2 py-1 rounded-md font-mono text-[11px] font-medium ${
                      callModel.isWarning
                        ? 'bg-[var(--ds-warning-bg)] text-[var(--ds-warning)]'
                        : callModel.isSafe
                          ? 'bg-[var(--ds-safe-bg)] text-[var(--ds-safe)]'
                          : 'bg-[var(--ds-container)] text-[var(--ds-text-secondary)]'
                    }`}
                  >
                    {callModel.statusBadge}
                  </span>
                  <h2 className="text-base font-bold tracking-tight text-[var(--ds-text-primary)] leading-snug">
                    {callModel.headline}
                  </h2>
                  <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                    {callModel.overviewSummary}
                  </p>
                </div>
                <ProtectionRing
                  coverageFraction={callModel.ringProgress}
                  statusTitle={callModel.ringTitle}
                  statusSubtitle={callModel.ringSubtitle}
                  isWarning={callModel.isWarning}
                  size={98}
                />
              </div>

              <SignalButton
                variant="primary"
                onClick={() => onNavigateBottom('voice_lab')}
                className="w-full"
              >
                <AudioWaveform className="w-4 h-4" aria-hidden="true" />
                Analyze Audio
              </SignalButton>
            </SignalAccentCard>

            {/* Quick Actions */}
            <div className="space-y-2.5">
              <h3 className="text-sm font-semibold text-[var(--ds-text-primary)]">
                Quick Actions
              </h3>
              <div className="grid grid-cols-3 gap-2.5">
                <button
                  type="button"
                  onClick={() => onNavigateBottom('voice_lab')}
                  className="min-h-[76px] p-3 rounded-2xl bg-[var(--ds-surface)] border border-[var(--ds-border)] hover:border-[#6425A5] flex flex-col items-center justify-center gap-1.5 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
                >
                  <AudioWaveform className="w-5 h-5 text-[var(--ds-purple-soft-text)]" />
                  <span className="text-xs font-semibold text-[var(--ds-text-primary)] whitespace-nowrap">
                    Voice Lab
                  </span>
                </button>
                <button
                  type="button"
                  onClick={() => onNavigateBottom('history')}
                  className="min-h-[76px] p-3 rounded-2xl bg-[var(--ds-surface)] border border-[var(--ds-border)] hover:border-[#6425A5] flex flex-col items-center justify-center gap-1.5 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
                >
                  <History className="w-5 h-5 text-[var(--ds-purple-soft-text)]" />
                  <span className="text-xs font-semibold text-[var(--ds-text-primary)] whitespace-nowrap">
                    History
                  </span>
                </button>
                <button
                  type="button"
                  onClick={() => onNavigateBottom('safety')}
                  className="min-h-[76px] p-3 rounded-2xl bg-[var(--ds-surface)] border border-[var(--ds-border)] hover:border-[#6425A5] flex flex-col items-center justify-center gap-1.5 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
                >
                  <ShieldCheck className="w-5 h-5 text-[var(--ds-purple-soft-text)]" />
                  <span className="text-xs font-semibold text-[var(--ds-text-primary)] whitespace-nowrap">
                    Safety
                  </span>
                </button>
              </div>
            </div>

            {/* Recent Activity */}
            <div className="space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <h3 className="text-sm font-semibold text-[var(--ds-text-primary)]">
                  Recent Activity
                </h3>
                {activityViewOverride === 'actual' && analysisRecords.length > 0 && (
                  <button
                    type="button"
                    onClick={() => onNavigateBottom('history')}
                    className="text-xs font-semibold text-[var(--ds-purple-soft-text)] hover:underline"
                  >
                    View All
                  </button>
                )}
              </div>

              {activityViewOverride === 'loading' && (
                <SignalStateView
                  kind="loading"
                  title="Loading Recent Activity"
                  supportingText="Reading locally saved voice verification records."
                />
              )}

              {activityViewOverride === 'error' && (
                <SignalStateView
                  kind="error"
                  title="Unable to Load History"
                  supportingText="Local preference storage could not be read."
                  actionLabel="Retry"
                  onAction={onRetryActivity}
                />
              )}

              {activityViewOverride === 'actual' && analysisRecords.length === 0 && (
                <SignalStateView
                  kind="empty"
                  title="No Voice Analyses Yet"
                  supportingText="Completed checks from Voice Lab appear here. No demo data is pre-filled."
                  actionLabel="Analyze Audio"
                  onAction={() => onNavigateBottom('voice_lab')}
                />
              )}

              {activityViewOverride === 'actual' && analysisRecords.length > 0 && (
                <SignalCard className="p-4 divide-y divide-[var(--ds-border)]">
                  {analysisRecords.slice(0, 3).map((rec) => (
                    <button
                      key={rec.id}
                      type="button"
                      onClick={() => onOpenAnalysisResult(rec.id)}
                      className="w-full text-left py-3 first:pt-0 last:pb-0 space-y-2 rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-sm font-semibold text-[var(--ds-text-primary)] truncate">
                          {rec.sourceLabel}
                        </span>
                        <span className="font-mono text-xs text-[var(--ds-text-muted)]">
                          {rec.durationSeconds}s
                        </span>
                      </div>
                      <SignalRiskLabel tier={rec.riskTier} />
                    </button>
                  ))}
                </SignalCard>
              )}
            </div>

            {/* Anti-Scam Safety Tip */}
            <SignalCard className="p-4 space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <span className="inline-flex items-center gap-1.5 font-mono text-xs text-[var(--ds-purple-soft-text)]">
                  <Lightbulb className="w-3.5 h-3.5" aria-hidden="true" />
                  Safety Tip · {tipIndex + 1}/{SAFETY_TIPS.length}
                </span>
                <button
                  type="button"
                  onClick={() => setTipIndex((i) => (i + 1) % SAFETY_TIPS.length)}
                  className="min-h-[36px] px-2 rounded-lg text-xs font-semibold text-[var(--ds-text-secondary)] hover:text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)]"
                >
                  Next Tip
                </button>
              </div>
              <h3 className="text-sm font-bold text-[var(--ds-text-primary)]">
                {currentTip.title}
              </h3>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                {currentTip.body}
              </p>
              <div className="pt-1">
                <SignalButton
                  variant="ghost"
                  onClick={() => onNavigateBottom('safety')}
                  className="min-h-[40px] px-3 py-1.5 text-xs"
                >
                  Open Safety Guide
                </SignalButton>
              </div>
            </SignalCard>

            {/* Call Status (Supported Android Telephony State & Honest Limitations) */}
            <SignalCard className="p-4 space-y-3">
              <SignalSectionHeader
                title="Call Status"
                supportingText="Supported Android call-state detection · Never reads call logs or live cellular audio."
              />
              <div
                className={`inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg font-mono text-xs font-medium ${
                  callModel.isWarning
                    ? 'bg-[var(--ds-warning-bg)] text-[var(--ds-warning)]'
                    : callModel.isSafe
                      ? 'bg-[var(--ds-safe-bg)] text-[var(--ds-safe)]'
                      : 'bg-[var(--ds-container)] text-[var(--ds-text-secondary)]'
                }`}
              >
                {renderCallIcon()}
                <span>{callModel.label}</span>
              </div>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                {callModel.explanation}
              </p>

              <div className="space-y-2 pt-1">
                {callMonitoringStatus === 'not_enabled' && (
                  <>
                    <SignalButton
                      variant="secondary"
                      onClick={() => {
                        if (phoneStatePermission === 'granted') {
                          onEnableCallStateDetection();
                        } else if (phoneStatePermission === 'denied') {
                          setShowPhoneSettingsSimDialog(true);
                        } else {
                          setShowPhoneRationale(true);
                        }
                      }}
                      className="w-full min-h-[44px] text-xs"
                    >
                      <Phone className="w-4 h-4" aria-hidden="true" />
                      Enable Call-State Detection
                    </SignalButton>
                    <SignalButton
                      variant="ghost"
                      onClick={() => onNavigateBottom('voice_lab')}
                      className="w-full min-h-[42px] text-xs"
                    >
                      <AudioWaveform className="w-4 h-4" aria-hidden="true" />
                      Analyze Recording in Voice Lab
                    </SignalButton>
                  </>
                )}

                {callMonitoringStatus === 'permission_denied' && (
                  <>
                    <SignalButton
                      variant="secondary"
                      onClick={() => setShowPhoneSettingsSimDialog(true)}
                      className="w-full min-h-[44px] text-xs"
                    >
                      <Settings className="w-4 h-4" aria-hidden="true" />
                      Open Android Settings
                    </SignalButton>
                    <SignalButton
                      variant="ghost"
                      onClick={() => onNavigateBottom('voice_lab')}
                      className="w-full min-h-[42px] text-xs"
                    >
                      <AudioWaveform className="w-4 h-4" aria-hidden="true" />
                      Analyze Recording in Voice Lab
                    </SignalButton>
                  </>
                )}

                {callMonitoringStatus === 'interrupted' && (
                  <>
                    <SignalButton
                      variant="secondary"
                      onClick={onRetryCallMonitoring}
                      className="w-full min-h-[44px] text-xs"
                    >
                      <RefreshCw className="w-4 h-4" aria-hidden="true" />
                      Retry Call Detection
                    </SignalButton>
                    <SignalButton
                      variant="ghost"
                      onClick={() => onNavigateBottom('voice_lab')}
                      className="w-full min-h-[42px] text-xs"
                    >
                      <AudioWaveform className="w-4 h-4" aria-hidden="true" />
                      Analyze Recording in Voice Lab
                    </SignalButton>
                  </>
                )}

                {callMonitoringStatus === 'unsupported_device' && (
                  <SignalButton
                    variant="ghost"
                    onClick={() => onNavigateBottom('voice_lab')}
                    className="w-full min-h-[42px] text-xs"
                  >
                    <AudioWaveform className="w-4 h-4" aria-hidden="true" />
                    Analyze Recording in Voice Lab
                  </SignalButton>
                )}

                {(callMonitoringStatus === 'no_call_detected' ||
                  callMonitoringStatus === 'call_detected_ringing' ||
                  callMonitoringStatus === 'call_detected_audio_unavailable' ||
                  callMonitoringStatus === 'authorized_audio_available') && (
                  <>
                    <SignalButton
                      variant="secondary"
                      onClick={() => onNavigateBottom('voice_lab')}
                      className="w-full min-h-[44px] text-xs"
                    >
                      <AudioWaveform className="w-4 h-4" aria-hidden="true" />
                      Analyze Recording in Voice Lab
                    </SignalButton>
                    <SignalButton
                      variant="ghost"
                      onClick={onDisableCallStateDetection}
                      className="w-full min-h-[42px] text-xs"
                    >
                      <PhoneOff className="w-4 h-4" aria-hidden="true" />
                      Turn Off Call Detection
                    </SignalButton>
                  </>
                )}
              </div>
            </SignalCard>
          </>
        )}

        {activeRoute === 'voice_lab' && (
          <VoiceLabPreview
            modelSpec={selectedModelSpec}
            qaTrigger={qaVoiceLabTrigger}
            onRecordSaved={onRecordSaved}
            onOpenAnalysisResult={onOpenAnalysisResult}
            onOpenHistory={() => onNavigateBottom('history')}
          />
        )}

        {activeRoute === 'history' && (
          <HistoryView
            records={analysisRecords}
            viewOverride={activityViewOverride}
            onRetryLoad={onRetryActivity}
            onOpenVoiceLab={() => onNavigateBottom('voice_lab')}
            onOpenReport={onOpenAnalysisResult}
            onDeleteRecord={onDeleteAnalysisRecord}
            onClearAllHistory={onClearAnalysisHistory}
          />
        )}

        {activeRoute === 'analysis_result' && (
          <AnalysisResultView
            record={selectedResultRecord}
            onReturnToVoiceLab={() => onNavigateBottom('voice_lab')}
            onOpenHistory={() => onNavigateBottom('history')}
            onDeleteRecord={(recordId) => {
              onDeleteAnalysisRecord(recordId);
              onNavigateBack();
            }}
          />
        )}

        {activeRoute === 'safety' && (
          <SafetyView
            safeWordMetadata={safeWordMetadata}
            revealedSafeWord={revealedSafeWord}
            safeWordFeedback={safeWordFeedback}
            safeWordError={safeWordError}
            onSaveSafeWord={onSaveSafeWord}
            onRevealSafeWord={onRevealSafeWord}
            onHideSafeWord={onHideSafeWord}
            onDisableSafeWord={onDisableSafeWord}
            onClearFeedback={onClearSafetyPrivacyFeedback}
          />
        )}

        {activeRoute === 'settings' && (
          <>
            <div className="space-y-1">
              <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">
                Appearance &amp; System
              </h2>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                Manage DARK SIGNAL themes, Quick Settings tile setup, and battery-safe background behavior.
              </p>
            </div>

            <SignalCard className="p-4 space-y-4">
              <SignalSectionHeader
                title="Theme Mode"
                supportingText={`Persisted locally · Active: ${themeMode === 'dark' ? 'Dark' : 'Light'}`}
              />
              <div className="grid grid-cols-2 gap-2">
                <SignalButton
                  variant={themeMode === 'dark' ? 'secondary' : 'ghost'}
                  onClick={() => onChangeTheme('dark')}
                >
                  Dark
                </SignalButton>
                <SignalButton
                  variant={themeMode === 'light' ? 'secondary' : 'ghost'}
                  onClick={() => onChangeTheme('light')}
                >
                  Light
                </SignalButton>
              </div>
            </SignalCard>

            <SignalCard className="p-4 space-y-3">
              <SignalSectionHeader
                title="Quick Settings Tile"
                supportingText="Open Voice Lab in one tap from Android Quick Settings without persistent background services."
              />

              {quickTileAvailability === 'added' && (
                <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-safe-bg)] text-[var(--ds-safe)] font-mono text-xs font-medium">
                  <CheckCircle2 className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                  <span>Added to Quick Settings</span>
                </div>
              )}

              {quickTileAvailability === 'available_not_added' && (
                <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-container)] text-[var(--ds-text-secondary)] font-mono text-xs font-medium">
                  <LayoutGrid className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                  <span>Available · Not Added Yet</span>
                </div>
              )}

              {quickTileAvailability === 'unavailable_device' && (
                <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-warning-bg)] text-[var(--ds-warning)] font-mono text-xs font-medium">
                  <Ban className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                  <span>Unavailable on This Device</span>
                </div>
              )}

              {quickTileAvailability === 'unavailable_device' ? (
                <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                  This device form factor does not expose standard Android Quick Settings tiles.
                  Open VoiceTrust AI directly from your launcher anytime.
                </p>
              ) : (
                <>
                  <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                    VoiceTrust AI never adds tiles silently. Add it through Android&apos;s supported
                    Quick Settings Edit flow:
                  </p>
                  <div>
                    <SignalKeyValueRow label="01. Open Shade" value="Swipe down twice" />
                    <SignalKeyValueRow label="02. Edit Tiles" value="Tap Edit (pencil)" />
                    <SignalKeyValueRow label="03. Drag Tile" value='Move "VoiceTrust AI"' />
                    <SignalKeyValueRow label="Tap Action" value="Opens Voice Lab" />
                  </div>
                  {quickTileAvailability === 'available_not_added' && (
                    <SignalButton
                      variant="secondary"
                      onClick={() => setShowAddTileOsPrompt(true)}
                      className="w-full min-h-[44px] text-xs"
                    >
                      <LayoutGrid className="w-4 h-4" aria-hidden="true" />
                      Request Android Add-Tile Prompt
                    </SignalButton>
                  )}
                  {tileFeedback && (
                    <p className="text-[11px] leading-relaxed text-[var(--ds-text-muted)]">
                      {tileFeedback}
                    </p>
                  )}
                </>
              )}
            </SignalCard>

            <SignalCard className="p-4 space-y-2.5">
              <SignalSectionHeader
                title="Background Reliability & Battery"
                supportingText="Only required deferrable upkeep runs in the background—no idle foreground services."
              />
              <div>
                <SignalKeyValueRow label="Foreground Service" value="None running" />
                <SignalKeyValueRow label="Call-State Listener" value="ON_START / ON_STOP" />
                <SignalKeyValueRow label="Deferrable Upkeep" value="WorkManager · Daily" />
                <SignalKeyValueRow
                  label="Last Upkeep Sync"
                  value={
                    lastMaintenanceEpochMs
                      ? new Date(lastMaintenanceEpochMs).toLocaleTimeString([], {
                          hour: '2-digit',
                          minute: '2-digit',
                        })
                      : 'Scheduled · Pending'
                  }
                />
                <SignalKeyValueRow label="Continuous Audio" value="Not running or claimed" />
              </div>
            </SignalCard>

            {/* Phase 11 Alerts & Notification Settings Shortcut */}
            <SignalCard className="p-4 space-y-3">
              <SignalSectionHeader
                title="Alerts & Notifications"
                supportingText="Privacy-safe lock-screen previews · Dedicated channels for security alerts, analysis updates, and protection status."
              />
              {notificationPermission === 'granted' && (
                <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-safe-bg)] text-[var(--ds-safe)] font-mono text-xs font-medium">
                  <CheckCircle2 className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                  <span>Notifications Allowed</span>
                </div>
              )}
              {notificationPermission === 'denied' && (
                <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-warning-bg)] text-[var(--ds-warning)] font-mono text-xs font-medium">
                  <BellOff className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                  <span>Notifications Denied · In-App Alerts Active</span>
                </div>
              )}
              {notificationPermission === 'not_requested' && (
                <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-container)] text-[var(--ds-text-secondary)] font-mono text-xs font-medium">
                  <Bell className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                  <span>Not Requested Yet · Optional</span>
                </div>
              )}
              <div>
                <SignalKeyValueRow label="Security Alerts" value="Suspicious & High Risk" />
                <SignalKeyValueRow label="Analysis Updates" value="Completed & inconclusive" />
                <SignalKeyValueRow label="Protection Status" value="Call-state & upkeep" />
              </div>
              <SignalButton
                variant="secondary"
                onClick={() => setShowSettingsSimDialog(true)}
                className="w-full min-h-[44px] text-xs"
              >
                <Settings className="w-4 h-4" aria-hidden="true" />
                Open Android Notification Settings
              </SignalButton>
            </SignalCard>

            <SignalCard className="p-4 space-y-3">
              <SignalSectionHeader
                title="Onboarding & Privacy Guide"
                supportingText="Replay the introduction and permission explanations."
              />
              <SignalButton
                variant="secondary"
                onClick={onReplayOnboarding}
                className="w-full"
              >
                <RotateCcw className="w-4 h-4" aria-hidden="true" />
                Replay Onboarding Tour
              </SignalButton>
              <SignalButton
                variant="ghost"
                onClick={() => onNavigateTopBar('privacy_center')}
                className="w-full"
              >
                Open Privacy Center
              </SignalButton>
            </SignalCard>
          </>
        )}

        {activeRoute === 'privacy_center' && (
          <PrivacyCenterView
            notificationPermission={notificationPermission}
            phoneStatePermission={phoneStatePermission}
            callMonitoringStatus={callMonitoringStatus}
            historyCount={analysisRecords.length}
            safeWordMetadata={safeWordMetadata}
            dataActionFeedback={dataActionFeedback}
            dataActionError={dataActionError}
            onRequestNotificationPrompt={() => setShowPrivacyRationale(true)}
            onOpenAndroidSettingsPrompt={() => setShowSettingsSimDialog(true)}
            onDeleteAnalysisHistory={onClearAnalysisHistory}
            onDeleteSafeWord={onDisableSafeWord}
            onDeleteAllLocalData={onDeleteAllLocalData}
            onClearDataFeedback={onClearSafetyPrivacyFeedback}
            onReplayOnboarding={onReplayOnboarding}
          />
        )}
      </div>

      {/* Persistent 4-Tab Bottom Navigation */}
      {!isDetailOrUtility && (
        <nav
          aria-label="VoiceTrust Android Bottom Navigation"
          className="grid grid-cols-4 border-t border-[var(--ds-border)] bg-[var(--ds-canvas)] px-1.5 py-2"
        >
          {BOTTOM_NAV_DESTINATIONS.map((destination) => {
            const Icon = BOTTOM_ICONS[destination.route];
            const isSelected = destination.route === activeRoute;

            return (
              <button
                key={destination.route}
                type="button"
                onClick={() => onNavigateBottom(destination.route)}
                aria-current={isSelected ? 'page' : undefined}
                className="flex flex-col items-center justify-center gap-1 min-h-[52px] rounded-xl transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
              >
                <span
                  className={`flex items-center justify-center w-12 h-7 rounded-lg transition-colors duration-150 ${
                    isSelected
                      ? 'bg-[#6425A5] text-[#F5F0E8]'
                      : 'bg-transparent text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)]'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                </span>
                <span
                  className={`text-[11px] font-medium whitespace-nowrap ${
                    isSelected
                      ? 'text-[var(--ds-text-primary)]'
                      : 'text-[var(--ds-text-muted)]'
                  }`}
                >
                  {destination.label}
                </span>
              </button>
            );
          })}
        </nav>
      )}

      <SignalAlertDialog
        isOpen={showPrivacyRationale}
        title="Why Allow Notifications?"
        message="Notifications let VoiceTrust AI alert you immediately if a voice verification check detects elevated or high synthetic-speech risk."
        confirmLabel="Continue to Prompt"
        dismissLabel="Not Now"
        onConfirm={() => {
          setShowPrivacyRationale(false);
          setShowPrivacyOsPrompt(true);
        }}
        onDismiss={() => setShowPrivacyRationale(false)}
      />

      <SignalAlertDialog
        isOpen={showPrivacyOsPrompt}
        title="Allow VoiceTrust AI to send you notifications?"
        message="Android 13+ runtime permission prompt preview (POST_NOTIFICATIONS)."
        confirmLabel="Allow"
        dismissLabel="Don't Allow"
        onConfirm={() => {
          setShowPrivacyOsPrompt(false);
          onUpdateNotificationPermission('granted');
        }}
        onDismiss={() => {
          setShowPrivacyOsPrompt(false);
          onUpdateNotificationPermission('denied');
        }}
      />

      <SignalAlertDialog
        isOpen={showSettingsSimDialog}
        title="Android App Notification Settings"
        message="On Android, this opens Settings.ACTION_APP_NOTIFICATION_SETTINGS for com.voicetrust.ai. You can simulate enabling alerts below."
        confirmLabel="Simulate Grant in Settings"
        dismissLabel="Keep Denied"
        onConfirm={() => {
          setShowSettingsSimDialog(false);
          onUpdateNotificationPermission('granted');
        }}
        onDismiss={() => setShowSettingsSimDialog(false)}
      />

      <SignalAlertDialog
        isOpen={showPhoneRationale}
        title="Why Phone State Permission?"
        message="VoiceTrust AI uses Android's Phone State permission only to know when a call is idle, ringing, or active while the app is open. It never reads caller phone numbers, call logs, contacts, or live cellular call audio."
        confirmLabel="Continue to Prompt"
        dismissLabel="Not Now"
        onConfirm={() => {
          setShowPhoneRationale(false);
          setShowPhoneOsPrompt(true);
        }}
        onDismiss={() => setShowPhoneRationale(false)}
      />

      <SignalAlertDialog
        isOpen={showPhoneOsPrompt}
        title="Allow VoiceTrust AI to manage phone call state?"
        message="Android runtime permission prompt preview (READ_PHONE_STATE). Test Allow or Don't Allow to verify denial handling and lifecycle sync."
        confirmLabel="Allow"
        dismissLabel="Don't Allow"
        onConfirm={() => {
          setShowPhoneOsPrompt(false);
          onPhoneStatePermissionResult(true);
        }}
        onDismiss={() => {
          setShowPhoneOsPrompt(false);
          onPhoneStatePermissionResult(false);
        }}
      />

      <SignalAlertDialog
        isOpen={showPhoneSettingsSimDialog}
        title="Android App Details Settings"
        message="On Android, this opens Settings.ACTION_APPLICATION_DETAILS_SETTINGS for com.voicetrust.ai so you can grant Phone permission without nagging prompts."
        confirmLabel="Simulate Grant in Settings"
        dismissLabel="Keep Denied"
        onConfirm={() => {
          setShowPhoneSettingsSimDialog(false);
          onPhoneStatePermissionResult(true);
        }}
        onDismiss={() => setShowPhoneSettingsSimDialog(false)}
      />

      <SignalAlertDialog
        isOpen={showAddTileOsPrompt}
        title="Add VoiceTrust AI tile to Quick Settings?"
        message="Android 13+ system-owned confirmation preview (StatusBarManager.requestAddTileService). VoiceTrust AI never adds tiles silently without your consent."
        confirmLabel="Add Tile"
        dismissLabel="Cancel"
        onConfirm={() => {
          setShowAddTileOsPrompt(false);
          onUpdateQuickTileAvailability('added');
          setTileFeedback('VoiceTrust AI tile added to Quick Settings.');
        }}
        onDismiss={() => {
          setShowAddTileOsPrompt(false);
          setTileFeedback('Not added. You can still drag the tile manually via Quick Settings Edit anytime.');
        }}
      />
    </div>
  );
}
