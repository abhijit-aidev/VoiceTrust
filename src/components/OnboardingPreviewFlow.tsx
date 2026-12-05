import React, { useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Bell,
  BellOff,
  CheckCircle2,
  Settings,
  Shield,
} from 'lucide-react';
import { NotificationPermissionState } from '../navigation/destinations';
import { BRAND_IDENTITY } from '../theme/tokens';
import { ProtectionRing, SignalCore, ThreatMeter } from './SignalIdentityElements';
import {
  SignalAccentCard,
  SignalAlertDialog,
  SignalButton,
  SignalCard,
  SignalKeyValueRow,
  SignalSectionHeader,
} from './SignalPrimitives';

interface OnboardingPreviewFlowProps {
  isReplay: boolean;
  notificationPermission: NotificationPermissionState;
  onUpdateNotificationPermission: (state: NotificationPermissionState) => void;
  onComplete: () => void;
  onExitReplay: () => void;
}

const TOTAL_STEPS = 5;

export function OnboardingPreviewFlow({
  isReplay,
  notificationPermission,
  onUpdateNotificationPermission,
  onComplete,
  onExitReplay,
}: OnboardingPreviewFlowProps) {
  const [step, setStep] = useState(1);
  const [showRationale, setShowRationale] = useState(false);
  const [showSystemPrompt, setShowSystemPrompt] = useState(false);
  const [showSettingsNotice, setShowSettingsNotice] = useState(false);

  const finishAction = isReplay ? onExitReplay : onComplete;

  return (
    <div className="flex flex-col h-full">
      {/* Progress Header */}
      <div className="px-4 pt-3.5 pb-3 border-b border-[var(--ds-border)] space-y-2.5 bg-[var(--ds-canvas)]">
        <div className="flex items-center justify-between gap-2 min-h-[40px]">
          <div className="flex items-center gap-1.5">
            {step > 1 ? (
              <button
                type="button"
                onClick={() => setStep((s) => Math.max(1, s - 1))}
                aria-label="Previous onboarding step"
                className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-xl text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
              >
                <ArrowLeft className="w-4 h-4" />
              </button>
            ) : isReplay ? (
              <button
                type="button"
                onClick={onExitReplay}
                aria-label="Close onboarding guide"
                className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-xl text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
              >
                <ArrowLeft className="w-4 h-4" />
              </button>
            ) : null}
            <span className="font-mono text-xs tabular-nums text-[var(--ds-text-muted)]">
              Step {step} of {TOTAL_STEPS}
            </span>
          </div>

          {step < TOTAL_STEPS && (
            <button
              type="button"
              onClick={finishAction}
              className="min-h-[40px] px-3 rounded-lg text-xs font-semibold text-[var(--ds-text-secondary)] hover:text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
            >
              {isReplay ? 'Close' : 'Skip'}
            </button>
          )}
        </div>

        {/* 5-segment progress indicator */}
        <div
          className="grid grid-cols-5 gap-1.5"
          role="progressbar"
          aria-valuenow={step}
          aria-valuemin={1}
          aria-valuemax={TOTAL_STEPS}
          aria-label={`Onboarding step ${step} of ${TOTAL_STEPS}`}
        >
          {[1, 2, 3, 4, 5].map((index) => (
            <span
              key={index}
              className="h-1.5 rounded-full transition-colors duration-200"
              style={{
                backgroundColor:
                  index <= step ? 'var(--ds-purple)' : 'var(--ds-container)',
              }}
            />
          ))}
        </div>
      </div>

      {/* Scrollable Step Content */}
      <div className="flex-1 overflow-y-auto px-4 py-5 space-y-4">
        {step === 1 && (
          <>
            <SignalAccentCard className="p-5 text-center flex flex-col items-center gap-3">
              <SignalCore size={92} />
              <p className="font-mono text-[11px] font-medium text-[var(--ds-purple-soft-text)]">
                {BRAND_IDENTITY.systemName}
              </p>
              <h2 className="text-2xl font-bold tracking-tight text-[var(--ds-text-primary)]">
                {BRAND_IDENTITY.appName}
              </h2>
              <p className="text-base font-semibold text-[var(--ds-text-primary)]">
                {BRAND_IDENTITY.tagline}
              </p>
            </SignalAccentCard>

            <SignalCard className="p-4">
              <SignalSectionHeader
                title="Personal Voice Security"
                supportingText="Spot AI-generated voices and voice-cloning scams before you send money or share security codes."
              />
            </SignalCard>
          </>
        )}

        {step === 2 && (
          <>
            <div className="space-y-1">
              <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">The Problem</h2>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                Short clips from voicemail or social video can be cloned in seconds.
              </p>
            </div>

            <SignalCard className="p-4">
              <SignalSectionHeader
                title="01. Familiar Voices Can Be Cloned"
                supportingText="Scammers imitate family members, managers, or bank staff with realistic tone."
              />
            </SignalCard>

            <SignalCard className="p-4">
              <SignalSectionHeader
                title="02. Urgency Creates Pressure"
                supportingText="Fraud calls demand fast transfers or one-time passcodes before you stop to think."
              />
            </SignalCard>

            <SignalCard className="p-4">
              <SignalSectionHeader
                title="03. Ears Alone Can Miss It"
                supportingText="Phone compression hides synthetic artifacts. Verification gives you a calm second check."
              />
            </SignalCard>
          </>
        )}

        {step === 3 && (
          <>
            <div className="space-y-1">
              <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">
                Your Protection
              </h2>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                Clear tools built for fast voice verification and readable warnings.
              </p>
            </div>

            <SignalAccentCard className="p-4 space-y-4">
              <div className="flex items-center justify-between gap-3">
                <div className="space-y-1 min-w-0">
                  <h3 className="text-base font-bold text-[var(--ds-text-primary)]">
                    Voice Lab &amp; Warnings
                  </h3>
                  <p className="text-xs text-[var(--ds-text-secondary)]">
                    Risk tiers pair clear icons and plain-language labels.
                  </p>
                </div>
                <ProtectionRing
                  coverageFraction={0.75}
                  statusTitle="4 Pillars"
                  statusSubtitle="Voice Shield"
                  size={92}
                />
              </div>
              <ThreatMeter tier="ELEVATED" signalIndex={null} />
            </SignalAccentCard>

            <SignalCard className="p-4">
              <SignalSectionHeader title="Included in VoiceTrust AI" />
              <div className="mt-2">
                <SignalKeyValueRow label="Audio Analysis" value="Voice Lab checks" />
                <SignalKeyValueRow label="Suspicious Warnings" value="Clear risk tiers" />
                <SignalKeyValueRow label="Scan History" value="Local verification log" />
                <SignalKeyValueRow label="Safety Guidance" value="Scam defense steps" />
              </div>
            </SignalCard>
          </>
        )}

        {step === 4 && (
          <>
            <div className="space-y-1">
              <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">Privacy First</h2>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                We only ask for permissions when a feature truly needs them.
              </p>
            </div>

            <SignalCard className="p-4">
              <SignalSectionHeader
                title="How Your Data Is Handled"
                supportingText="Facts backed strictly by this app's actual implementation."
              />
              <div className="mt-2">
                <SignalKeyValueRow label="Audio Processed" value="None in onboarding" />
                <SignalKeyValueRow label="Processing" value="Local-first · No cloud upload" />
                <SignalKeyValueRow label="Phone State" value="Optional on Home · No call audio" />
                <SignalKeyValueRow label="Never Requested" value="Contacts · Logs · Accessibility" />
              </div>
            </SignalCard>

            <SignalCard className="p-4 space-y-3">
              <SignalSectionHeader
                title="Alert Notifications (Android 13+)"
                supportingText="Optional. Used strictly for urgent suspicious-voice warnings—never ads."
              />

              {notificationPermission === 'granted' && (
                <div className="inline-flex items-center gap-2 px-3 py-2 rounded-lg bg-[var(--ds-safe-bg)] text-[var(--ds-safe)] font-mono text-xs font-medium">
                  <CheckCircle2 className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>Notifications Allowed</span>
                </div>
              )}

              {notificationPermission === 'not_requested' && (
                <SignalButton
                  variant="secondary"
                  onClick={() => setShowRationale(true)}
                  className="w-full"
                >
                  <Bell className="w-4 h-4" aria-hidden="true" />
                  Allow Alert Notifications
                </SignalButton>
              )}

              {notificationPermission === 'denied' && (
                <div className="space-y-3">
                  <div className="inline-flex items-center gap-2 px-3 py-2 rounded-lg bg-[var(--ds-warning-bg)] text-[var(--ds-warning)] font-mono text-xs font-medium">
                    <BellOff className="w-4 h-4 shrink-0" aria-hidden="true" />
                    <span>Notifications Off</span>
                  </div>
                  <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                    Urgent warning banners are unavailable while disabled. We will not prompt
                    again—enable alerts anytime in Android Settings.
                  </p>
                  <SignalButton
                    variant="ghost"
                    onClick={() => setShowSettingsNotice(true)}
                    className="w-full"
                  >
                    <Settings className="w-4 h-4" aria-hidden="true" />
                    Open Android Settings
                  </SignalButton>
                </div>
              )}
            </SignalCard>
          </>
        )}

        {step === 5 && (
          <>
            <SignalAccentCard className="p-5 text-center flex flex-col items-center gap-3">
              <SignalCore size={88} />
              <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">
                {isReplay ? 'Guide Complete' : "You're Ready to Verify"}
              </h2>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                Microphone access is not requested now—it will only be asked when you choose to
                record audio in Voice Lab.
              </p>
            </SignalAccentCard>

            <SignalCard className="p-4">
              <SignalSectionHeader
                title="Revisit Anytime"
                supportingText="Open Privacy Center or Settings from the top app bar whenever you want to review permissions or replay this guide."
              />
            </SignalCard>
          </>
        )}
      </div>

      {/* Anchored Primary CTA Footer */}
      <div className="p-4 border-t border-[var(--ds-border)] bg-[var(--ds-canvas)]">
        {step < TOTAL_STEPS ? (
          <SignalButton
            variant="primary"
            onClick={() => setStep((s) => Math.min(TOTAL_STEPS, s + 1))}
            className="w-full"
          >
            <span>Continue</span>
            <ArrowRight className="w-4 h-4" aria-hidden="true" />
          </SignalButton>
        ) : (
          <SignalButton variant="primary" onClick={finishAction} className="w-full">
            <Shield className="w-4 h-4" aria-hidden="true" />
            <span>{isReplay ? 'Return to VoiceTrust AI' : 'Enter VoiceTrust AI'}</span>
          </SignalButton>
        )}
      </div>

      {/* Pre-Permission Explanation Dialog (shown BEFORE OS prompt) */}
      <SignalAlertDialog
        isOpen={showRationale}
        title="Why Allow Notifications?"
        message="Notifications let VoiceTrust AI show an immediate warning if a voice check detects elevated or high synthetic-voice risk. We never send promotional alerts."
        confirmLabel="Continue to Prompt"
        dismissLabel="Not Now"
        onConfirm={() => {
          setShowRationale(false);
          setShowSystemPrompt(true);
        }}
        onDismiss={() => setShowRationale(false)}
      />

      {/* Simulated Android 13+ Runtime OS Prompt for Preview Testing */}
      <SignalAlertDialog
        isOpen={showSystemPrompt}
        title="Allow VoiceTrust AI to send you notifications?"
        message="Android 13+ runtime permission prompt preview (POST_NOTIFICATIONS). Test either Allow or Don't Allow to verify non-nagging denial handling."
        confirmLabel="Allow"
        dismissLabel="Don't Allow"
        onConfirm={() => {
          setShowSystemPrompt(false);
          onUpdateNotificationPermission('granted');
        }}
        onDismiss={() => {
          setShowSystemPrompt(false);
          onUpdateNotificationPermission('denied');
        }}
      />

      {/* Android Settings Intent Preview */}
      <SignalAlertDialog
        isOpen={showSettingsNotice}
        title="Android App Notification Settings"
        message="On Android devices, this opens Settings.ACTION_APP_NOTIFICATION_SETTINGS directly for com.voicetrust.ai. For preview testing, you can simulate enabling notifications below."
        confirmLabel="Simulate Grant in Settings"
        dismissLabel="Keep Denied"
        onConfirm={() => {
          setShowSettingsNotice(false);
          onUpdateNotificationPermission('granted');
        }}
        onDismiss={() => setShowSettingsNotice(false)}
      />
    </div>
  );
}
