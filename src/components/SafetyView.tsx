import React, { useEffect, useState } from 'react';
import {
  AlertTriangle,
  AudioWaveform,
  Building2,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Circle,
  Eye,
  EyeOff,
  KeyRound,
  Link2Off,
  RotateCcw,
  ShieldAlert,
  Trash2,
  Users,
  Wallet,
} from 'lucide-react';
import {
  CORE_SAFETY_DISCLAIMER,
  EMERGENCY_ACTION_CHECKLIST,
  FamilySafeWordMetadata,
  SAFE_WORD_SECURITY_CLARIFICATION,
  SAFE_WORD_SETUP_INSTRUCTIONS,
  SCAM_AWARENESS_SCENARIOS,
  ScamAwarenessScenario,
} from '../data/safetyData';
import {
  SignalAlertDialog,
  SignalButton,
  SignalCard,
  SignalInAppAlertBanner,
  SignalRiskLabel,
  SignalSectionHeader,
} from './SignalPrimitives';

interface SafetyViewProps {
  safeWordMetadata: FamilySafeWordMetadata;
  revealedSafeWord: string | null;
  safeWordFeedback: string | null;
  safeWordError: string | null;
  onSaveSafeWord: (phrase: string) => boolean;
  onRevealSafeWord: () => void;
  onHideSafeWord: () => void;
  onDisableSafeWord: () => void;
  onClearFeedback: () => void;
}

function renderScenarioIcon(id: ScamAwarenessScenario['id']) {
  const iconClass = 'w-5 h-5 text-[var(--ds-purple-soft-text)] shrink-0';
  switch (id) {
    case 'urgent_money_requests':
      return <Wallet className={iconClass} aria-hidden="true" />;
    case 'family_emergency_scams':
      return <Users className={iconClass} aria-hidden="true" />;
    case 'otp_banking_requests':
      return <Building2 className={iconClass} aria-hidden="true" />;
    case 'secret_transactions':
      return <ShieldAlert className={iconClass} aria-hidden="true" />;
    case 'suspicious_voice_notes':
      return <AudioWaveform className={iconClass} aria-hidden="true" />;
    case 'unknown_apps_and_links':
      return <Link2Off className={iconClass} aria-hidden="true" />;
  }
}

export function SafetyView({
  safeWordMetadata,
  revealedSafeWord,
  safeWordFeedback,
  safeWordError,
  onSaveSafeWord,
  onRevealSafeWord,
  onHideSafeWord,
  onDisableSafeWord,
  onClearFeedback,
}: SafetyViewProps) {
  const [checkedStepIds, setCheckedStepIds] = useState<string[]>([]);
  const [expandedScenarioId, setExpandedScenarioId] = useState<string | null>(
    SCAM_AWARENESS_SCENARIOS[0]?.id ?? null,
  );
  const [isEditingSafeWord, setIsEditingSafeWord] = useState(false);
  const [phraseInput, setPhraseInput] = useState('');
  const [showPhraseWhileTyping, setShowPhraseWhileTyping] = useState(false);
  const [confirmDisableOpen, setConfirmDisableOpen] = useState(false);

  // Auto-hide revealed phrase when leaving the Safety view
  useEffect(() => {
    return () => {
      onHideSafeWord();
    };
  }, [onHideSafeWord]);

  const toggleStep = (stepId: string) => {
    setCheckedStepIds((prev) =>
      prev.includes(stepId) ? prev.filter((id) => id !== stepId) : [...prev, stepId],
    );
  };

  const handleSaveSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const ok = onSaveSafeWord(phraseInput);
    if (ok) {
      setPhraseInput('');
      setShowPhraseWhileTyping(false);
      setIsEditingSafeWord(false);
    }
  };

  const completedCount = checkedStepIds.length;

  return (
    <div className="space-y-5">
      {/* Header */}
      <div className="space-y-1">
        <h2 className="text-xl font-bold text-[var(--ds-text-primary)] leading-snug">
          Human Firewall &amp; Family Safety
        </h2>
        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          Clear steps to recognize voice-cloning scams, stay calm under pressure, and verify
          callers with people you trust.
        </p>
      </div>

      {/* Prominent Core Safety Disclaimer */}
      <SignalInAppAlertBanner
        title="AI Is Only One Signal — Verify Independently"
        message={CORE_SAFETY_DISCLAIMER}
        severity="warning"
      />

      {/* 1.4 Interactive 5-Step Emergency Action Checklist */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="Emergency Action Checklist"
          supportingText={`Follow these 5 calm steps if a call feels urgent (${completedCount} of ${EMERGENCY_ACTION_CHECKLIST.length} checked).`}
        />

        <div className="space-y-2">
          {EMERGENCY_ACTION_CHECKLIST.map((step) => {
            const isChecked = checkedStepIds.includes(step.id);
            return (
              <button
                key={step.id}
                type="button"
                role="checkbox"
                aria-checked={isChecked}
                onClick={() => toggleStep(step.id)}
                className={`w-full text-left min-h-[52px] p-3 rounded-xl border transition-colors flex items-start gap-2.5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)] ${
                  isChecked
                    ? 'bg-[var(--ds-safe-bg)] border-[var(--ds-safe)]/50'
                    : 'bg-[var(--ds-canvas)] border-[var(--ds-border)] hover:border-[#6425A5]'
                }`}
              >
                {isChecked ? (
                  <CheckCircle2
                    className="w-5 h-5 text-[var(--ds-safe)] shrink-0 mt-0.5"
                    aria-hidden="true"
                  />
                ) : (
                  <Circle
                    className="w-5 h-5 text-[var(--ds-text-muted)] shrink-0 mt-0.5"
                    aria-hidden="true"
                  />
                )}
                <div className="space-y-0.5 min-w-0">
                  <p className="text-sm font-semibold text-[var(--ds-text-primary)]">
                    {step.stepNumber}. {step.title}
                  </p>
                  <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                    {step.guidance}
                  </p>
                </div>
              </button>
            );
          })}
        </div>

        {completedCount > 0 && (
          <SignalButton
            variant="ghost"
            onClick={() => setCheckedStepIds([])}
            className="w-full min-h-[42px] text-xs"
          >
            <RotateCcw className="w-3.5 h-3.5" aria-hidden="true" />
            {completedCount === EMERGENCY_ACTION_CHECKLIST.length
              ? 'All 5 Steps Reviewed · Reset Checklist'
              : 'Reset Checklist'}
          </SignalButton>
        )}
      </SignalCard>

      {/* 1.3 Optional Family Safe Word Verification */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="Family Safe Word (Optional)"
          supportingText="A private word or short phrase agreed with close family to verify unexpected urgent calls."
        />

        <div
          className={`inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg font-mono text-xs font-medium ${
            safeWordMetadata.isEnabled
              ? 'bg-[var(--ds-safe-bg)] text-[var(--ds-safe)]'
              : 'bg-[var(--ds-container)] text-[var(--ds-text-secondary)]'
          }`}
        >
          <KeyRound className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
          <span>
            {safeWordMetadata.isEnabled
              ? 'Safe Word Saved · Masked by Default'
              : 'Optional · Not Set Yet'}
          </span>
        </div>

        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          {SAFE_WORD_SETUP_INSTRUCTIONS}
        </p>

        {safeWordFeedback && (
          <SignalInAppAlertBanner
            title="Safe Word Updated"
            message={safeWordFeedback}
            severity="safe"
            onDismiss={onClearFeedback}
          />
        )}

        {safeWordError && (
          <SignalInAppAlertBanner
            title="Could Not Update Safe Word"
            message={safeWordError}
            severity="high_risk"
            onDismiss={onClearFeedback}
          />
        )}

        {safeWordMetadata.isEnabled && !isEditingSafeWord && (
          <div className="space-y-3">
            <div className="p-3 rounded-xl bg-[var(--ds-canvas)] border border-[var(--ds-border)] space-y-1">
              <p className="font-mono text-[10px] uppercase tracking-wider text-[var(--ds-text-muted)]">
                {revealedSafeWord ? 'Revealed Safe Word' : 'Stored Safe Word (Masked)'}
              </p>
              <p className="text-lg font-bold tracking-wide text-[var(--ds-text-primary)] break-words">
                {revealedSafeWord ?? safeWordMetadata.maskedPreview}
              </p>
              <p className="text-[11px] text-[var(--ds-text-muted)]">
                {safeWordMetadata.protectionSummary}
              </p>
            </div>

            <div className="space-y-2">
              {revealedSafeWord ? (
                <SignalButton
                  variant="secondary"
                  onClick={onHideSafeWord}
                  className="w-full min-h-[44px] text-xs"
                >
                  <EyeOff className="w-4 h-4" aria-hidden="true" />
                  Hide Safe Word
                </SignalButton>
              ) : (
                <SignalButton
                  variant="secondary"
                  onClick={onRevealSafeWord}
                  className="w-full min-h-[44px] text-xs"
                >
                  <Eye className="w-4 h-4" aria-hidden="true" />
                  Reveal Safe Word
                </SignalButton>
              )}

              <div className="grid grid-cols-2 gap-2">
                <SignalButton
                  variant="ghost"
                  onClick={() => {
                    onHideSafeWord();
                    setPhraseInput('');
                    setIsEditingSafeWord(true);
                  }}
                  className="min-h-[42px] text-xs"
                >
                  Change Phrase
                </SignalButton>
                <SignalButton
                  variant="ghost"
                  onClick={() => setConfirmDisableOpen(true)}
                  className="min-h-[42px] text-xs"
                >
                  <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                  Disable
                </SignalButton>
              </div>
            </div>
          </div>
        )}

        {!safeWordMetadata.isEnabled && !isEditingSafeWord && (
          <SignalButton
            variant="primary"
            onClick={() => {
              setPhraseInput('');
              setIsEditingSafeWord(true);
            }}
            className="w-full min-h-[46px] text-xs"
          >
            <KeyRound className="w-4 h-4" aria-hidden="true" />
            Set Up Family Safe Word
          </SignalButton>
        )}

        {isEditingSafeWord && (
          <form onSubmit={handleSaveSubmit} className="space-y-3">
            <div className="space-y-1.5">
              <label
                htmlFor="safe-word-input"
                className="block text-xs font-semibold text-[var(--ds-text-primary)]"
              >
                {safeWordMetadata.isEnabled ? 'New Family Safe Word' : 'Family Safe Word'}
              </label>
              <div className="relative">
                <input
                  id="safe-word-input"
                  type={showPhraseWhileTyping ? 'text' : 'password'}
                  value={phraseInput}
                  onChange={(e) => setPhraseInput(e.target.value)}
                  placeholder="Example: Blue teapot Sunday"
                  autoComplete="off"
                  className="w-full min-h-[46px] pl-3 pr-11 rounded-xl bg-[var(--ds-canvas)] border border-[var(--ds-border)] text-sm text-[var(--ds-text-primary)] placeholder:text-[var(--ds-text-muted)] focus:outline-none focus:border-[#6425A5]"
                />
                <button
                  type="button"
                  onClick={() => setShowPhraseWhileTyping((v) => !v)}
                  aria-label={showPhraseWhileTyping ? 'Mask phrase' : 'Show phrase while typing'}
                  className="absolute right-1.5 top-1/2 -translate-y-1/2 min-w-[38px] min-h-[38px] flex items-center justify-center rounded-lg text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)]"
                >
                  {showPhraseWhileTyping ? (
                    <EyeOff className="w-4 h-4" />
                  ) : (
                    <Eye className="w-4 h-4" />
                  )}
                </button>
              </div>
              <p className="text-[11px] text-[var(--ds-text-muted)]">
                3 to 64 characters. Masked by default and never shown in notifications or logs.
              </p>
            </div>

            <div className="grid grid-cols-2 gap-2">
              <SignalButton
                variant="ghost"
                onClick={() => {
                  setPhraseInput('');
                  setShowPhraseWhileTyping(false);
                  setIsEditingSafeWord(false);
                }}
                className="min-h-[44px] text-xs"
              >
                Cancel
              </SignalButton>
              <SignalButton type="submit" variant="primary" className="min-h-[44px] text-xs">
                Save Phrase
              </SignalButton>
            </div>
          </form>
        )}

        <div className="pt-2 border-t border-[var(--ds-border)] flex items-start gap-2">
          <AlertTriangle
            className="w-3.5 h-3.5 text-[var(--ds-warning)] shrink-0 mt-0.5"
            aria-hidden="true"
          />
          <p className="text-[11px] leading-relaxed text-[var(--ds-text-muted)]">
            {SAFE_WORD_SECURITY_CLARIFICATION}
          </p>
        </div>
      </SignalCard>

      {/* 1.2 Practical Scam Awareness — All 6 Required Scenarios */}
      <div className="space-y-2.5">
        <div className="space-y-0.5">
          <h3 className="text-base font-bold text-[var(--ds-text-primary)]">
            Common Voice-Cloning &amp; Phone Scams
          </h3>
          <p className="text-xs text-[var(--ds-text-secondary)]">
            Tap any scenario to read warning signs, what to do, and what never to do.
          </p>
        </div>

        <div className="space-y-2.5">
          {SCAM_AWARENESS_SCENARIOS.map((scenario) => {
            const isExpanded = expandedScenarioId === scenario.id;
            return (
              <SignalCard key={scenario.id} className="p-3.5 space-y-3">
                <button
                  type="button"
                  aria-expanded={isExpanded}
                  onClick={() => setExpandedScenarioId(isExpanded ? null : scenario.id)}
                  className="w-full text-left min-h-[44px] flex items-start gap-3 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)] rounded-lg"
                >
                  <span className="mt-0.5">{renderScenarioIcon(scenario.id)}</span>
                  <div className="flex-1 min-w-0 space-y-1">
                    <p className="text-sm font-bold text-[var(--ds-text-primary)]">
                      {scenario.title}
                    </p>
                    <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                      {scenario.shortExplanation}
                    </p>
                  </div>
                  {isExpanded ? (
                    <ChevronUp className="w-5 h-5 text-[var(--ds-text-muted)] shrink-0" />
                  ) : (
                    <ChevronDown className="w-5 h-5 text-[var(--ds-text-muted)] shrink-0" />
                  )}
                </button>

                {isExpanded && (
                  <div className="pt-3 border-t border-[var(--ds-border)] space-y-3">
                    <div className="space-y-1">
                      <p className="font-mono text-[11px] font-semibold uppercase tracking-wide text-[var(--ds-warning)]">
                        Warning Signs
                      </p>
                      <ul className="space-y-1 text-xs leading-relaxed text-[var(--ds-text-secondary)] list-disc pl-4">
                        {scenario.warningSigns.map((item) => (
                          <li key={item}>{item}</li>
                        ))}
                      </ul>
                    </div>

                    <div className="space-y-1">
                      <p className="font-mono text-[11px] font-semibold uppercase tracking-wide text-[var(--ds-safe)]">
                        What To Do
                      </p>
                      <ul className="space-y-1 text-xs leading-relaxed text-[var(--ds-text-secondary)] list-disc pl-4">
                        {scenario.whatToDo.map((item) => (
                          <li key={item}>{item}</li>
                        ))}
                      </ul>
                    </div>

                    <div className="space-y-1">
                      <p className="font-mono text-[11px] font-semibold uppercase tracking-wide text-[var(--ds-crimson-soft-text)]">
                        What Never To Do
                      </p>
                      <ul className="space-y-1 text-xs leading-relaxed text-[var(--ds-text-secondary)] list-disc pl-4">
                        {scenario.whatNeverToDo.map((item) => (
                          <li key={item}>{item}</li>
                        ))}
                      </ul>
                    </div>
                  </div>
                )}
              </SignalCard>
            );
          })}
        </div>
      </div>

      {/* Risk Classification Guide */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="Risk Classification Guide"
          supportingText="Every risk tier pairs distinct iconography with plain-language labels rather than color alone."
        />
        <div className="flex flex-wrap gap-2">
          <SignalRiskLabel tier="LOW" />
          <SignalRiskLabel tier="ELEVATED" />
          <SignalRiskLabel tier="HIGH" />
          <SignalRiskLabel tier="INCONCLUSIVE" />
          <SignalRiskLabel tier="UNVERIFIED" />
        </div>
      </SignalCard>

      <SignalAlertDialog
        isOpen={confirmDisableOpen}
        title="Disable & Erase Family Safe Word?"
        message="This permanently deletes your stored Family Safe Word and (on Android) removes its Android Keystore encryption key from this device."
        confirmLabel="Erase Safe Word"
        dismissLabel="Keep It"
        isHighRisk
        onConfirm={() => {
          setConfirmDisableOpen(false);
          onHideSafeWord();
          onDisableSafeWord();
        }}
        onDismiss={() => setConfirmDisableOpen(false)}
      />
    </div>
  );
}
