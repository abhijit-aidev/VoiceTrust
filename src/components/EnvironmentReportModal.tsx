import React, { useEffect } from 'react';
import { X } from 'lucide-react';
import { GRADLE_DEPENDENCIES } from '../architecture/packages';
import { SignalButton, SignalKeyValueRow } from './SignalPrimitives';

interface EnvironmentReportModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function EnvironmentReportModal({ isOpen, onClose }: EnvironmentReportModalProps) {
  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="env-report-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/75 backdrop-blur-sm"
      onClick={onClose}
    >
      <div
        className="w-full max-w-2xl max-h-[85vh] overflow-y-auto bg-[var(--ds-surface)] border border-[var(--ds-border)] rounded-2xl p-6 space-y-6"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4">
          <div className="space-y-1">
            <h2
              id="env-report-title"
              className="text-xl font-bold text-[var(--ds-text-primary)]"
            >
              Phases 13–15 · Human Safety, Privacy &amp; Release Readiness
            </h2>
            <p className="text-sm text-[var(--ds-text-secondary)]">
              Complete DARK SIGNAL product integration: Human Firewall (6 scam scenarios, 5-step
              checklist, Android Keystore AES-256-GCM Family Safe Word), 6-section Privacy Center
              with full local deletion, manifest &amp; ProGuard hardening, and v1.0.0 release docs.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close report"
            className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-[var(--ds-text-primary)]">
            Security, Privacy &amp; Release Verification Status
          </h3>
          <div className="bg-[var(--ds-canvas)] border border-[var(--ds-border)] rounded-xl px-4 py-1">
            <SignalKeyValueRow
              label="Human Firewall &amp; Safe Word"
              value="6 scenarios · 5-step checklist · Keystore AES-256-GCM"
              valueTone="safe"
            />
            <SignalKeyValueRow
              label="Manifest &amp; Backup Hardening"
              value="2 optional perms · allowBackup=false + XML rules"
              valueTone="safe"
            />
            <SignalKeyValueRow
              label="Selected Model &amp; Runtime"
              value="AASIST (MIT) · ONNX Runtime Mobile 1.22.0 · 45s timeout"
              valueTone="purple"
            />
            <SignalKeyValueRow
              label="Privacy Center &amp; Deletion"
              value="6 sections · Delete History / Safe Word / All Data"
              valueTone="safe"
            />
            <SignalKeyValueRow
              label="Bundled aasist.onnx Asset"
              value="Requires export via tools/export_aasist_onnx.py"
              valueTone="crimson"
            />
            <SignalKeyValueRow
              label="Android JDK / SDK / Device QA"
              value="Required in Android Studio before Play release"
              valueTone="crimson"
            />
          </div>
        </div>

        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-[var(--ds-text-primary)]">
            Tested vs Device-Required Verification
          </h3>
          <div className="bg-[var(--ds-canvas)] border border-[var(--ds-border)] rounded-xl px-4 py-1">
            <SignalKeyValueRow
              label="TS Automated Unit Tests"
              value="DSP, Inference, Risk, Alerts, History, Safety &amp; Privacy"
              valueTone="safe"
            />
            <SignalKeyValueRow
              label="Android JUnit4 Unit Tests"
              value="Authored (execute via ./gradlew testDebugUnitTest)"
              valueTone="muted"
            />
            <SignalKeyValueRow
              label="Release Readiness Documentation"
              value="docs/RELEASE_PREPARATION.md &amp; docs/AI_MODEL_CARD.md"
              valueTone="safe"
            />
          </div>
        </div>

        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-[var(--ds-text-primary)]">
            Gradle Dependencies
          </h3>
          <div className="bg-[var(--ds-canvas)] border border-[var(--ds-border)] rounded-xl px-4 py-1">
            {GRADLE_DEPENDENCIES.map((dep) => (
              <SignalKeyValueRow
                key={dep.artifact}
                label={`${dep.artifact} · ${dep.scope}`}
                value={dep.version}
              />
            ))}
          </div>
        </div>

        <div className="flex justify-end pt-2">
          <SignalButton variant="ghost" onClick={onClose}>
            Close Report
          </SignalButton>
        </div>
      </div>
    </div>
  );
}
