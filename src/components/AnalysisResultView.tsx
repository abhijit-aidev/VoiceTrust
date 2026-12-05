import React, { useState } from 'react';
import {
  ChevronDown,
  ChevronUp,
  FileAudio,
  History,
  Trash2,
} from 'lucide-react';
import { VoiceAnalysisRecord } from '../data/homeData';
import {
  MODEL_SCORE_DISCLAIMER,
  readableAnalysisStatus,
  recommendedStepsFor,
  STANDARD_LIMITATIONS,
} from '../data/riskAssessmentEngine';
import { ThreatMeter } from './SignalIdentityElements';
import {
  SignalAccentCard,
  SignalAlertDialog,
  SignalButton,
  SignalCard,
  SignalInAppAlertBanner,
  SignalKeyValueRow,
  SignalSectionHeader,
  SignalStateView,
} from './SignalPrimitives';

interface AnalysisResultViewProps {
  record: VoiceAnalysisRecord | null;
  onReturnToVoiceLab: () => void;
  onOpenHistory: () => void;
  onDeleteRecord?: (recordId: string) => void;
}

/**
 * Companion DARK SIGNAL web view mirroring Android `AnalysisResultScreen` (Phase 10).
 * Presents risk category, Threat Meter, actual uncalibrated model score & meaning,
 * strictly output-grounded plain-language summary, limitations, recommended steps,
 * and navigation back to Voice Lab or History.
 */
export function AnalysisResultView({
  record,
  onReturnToVoiceLab,
  onOpenHistory,
  onDeleteRecord,
}: AnalysisResultViewProps) {
  const [showTechnicalDetails, setShowTechnicalDetails] = useState(false);
  const [showDeleteDialog, setShowDeleteDialog] = useState(false);

  if (!record) {
    return (
      <SignalStateView
        kind="error"
        title="Analysis Report Not Found"
        supportingText="This report may have been deleted from local history. Run a new check in Voice Lab or browse saved reports."
        actionLabel="Return to Voice Lab"
        onAction={onReturnToVoiceLab}
      />
    );
  }

  const isFailed = record.analysisStatus === 'FAILED';
  const formattedDate = new Date(record.analyzedAtEpochMs).toLocaleString([], {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });

  const headline = isFailed
    ? 'Analysis Could Not Complete'
    : record.riskTier === 'HIGH'
      ? 'High Risk · Synthetic Speech Signals Detected'
      : record.riskTier === 'ELEVATED'
        ? 'Suspicious · Verify Caller Independently'
        : record.riskTier === 'LOW'
          ? 'Low Risk · No Strong Synthetic Signal'
          : 'Inconclusive · Could Not Confidently Classify';

  const statusSubtext = isFailed
    ? 'No risk category was assigned because analysis stopped before scoring.'
    : record.riskTier === 'HIGH'
      ? 'This audio shows acoustic signals associated with synthetic or spoofed speech. It does not prove fraud.'
      : record.riskTier === 'ELEVATED'
        ? 'Some acoustic patterns leaned toward synthetic speech. Further verification is recommended before acting.'
        : record.riskTier === 'LOW'
          ? 'Low Risk does not prove that a voice is authentic. Always confirm urgent or financial requests independently.'
          : 'The model could not separate synthetic and human speech confidently enough to assign a Low, Suspicious, or High category.';

  const steps =
    record.recommendedSteps && record.recommendedSteps.length > 0
      ? record.recommendedSteps
      : recommendedStepsFor(record.riskTier);

  return (
    <div className="space-y-4">
      {/* Contextual calm in-app alert banner */}
      {isFailed && (
        <SignalInAppAlertBanner
          title="Analysis Interrupted"
          message={
            record.failureReason ??
            'This clip could not be scored. Treat the recording as unverified.'
          }
          severity="warning"
        />
      )}
      {!isFailed && record.riskTier === 'HIGH' && (
        <SignalInAppAlertBanner
          title="Pause Before Acting on This Voice"
          message="Signals associated with synthetic speech were detected. Verify through a known callback number — never rush transfers."
          severity="high_risk"
        />
      )}
      {!isFailed && record.riskTier === 'ELEVATED' && (
        <SignalInAppAlertBanner
          title="Verification Recommended"
          message="The model flagged moderate synthetic-speech indicators. Confirm the speaker through an independent contact method."
          severity="warning"
        />
      )}
      {!isFailed && record.riskTier === 'INCONCLUSIVE' && (
        <SignalInAppAlertBanner
          title="Inconclusive Check"
          message="VoiceTrust AI avoided forcing a risk tier because the acoustic signal was ambiguous or too short."
          severity="info"
        />
      )}

      {/* 1 & 2. Risk category, readable status label, and visual Threat Meter */}
      <SignalAccentCard
        tone={isFailed || record.riskTier === 'HIGH' ? 'crimson' : 'purple'}
        className="p-4 space-y-3"
      >
        <p className="font-mono text-[11px] text-[var(--ds-text-muted)] truncate">
          {record.sourceLabel} · {formattedDate}
        </p>
        <h2 className="text-lg font-bold tracking-tight text-[var(--ds-text-primary)] leading-snug">
          {headline}
        </h2>
        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          {statusSubtext}
        </p>
        <div className="pt-1">
          <ThreatMeter tier={record.riskTier} signalIndex={record.syntheticScorePercent} />
        </div>
      </SignalAccentCard>

      {/* 3. Actual Model Score & What It Represents */}
      <SignalCard className="p-4 space-y-2.5">
        <SignalSectionHeader
          title="Model Score & What It Represents"
          supportingText={record.scoreMeaning || MODEL_SCORE_DISCLAIMER}
        />
        <div>
          <SignalKeyValueRow
            label="Uncalibrated Model Score"
            value={
              typeof record.syntheticScorePercent === 'number'
                ? `${record.syntheticScorePercent} / 100`
                : 'Not produced'
            }
            valueTone={record.riskTier === 'HIGH' ? 'crimson' : 'purple'}
          />
          {typeof record.peakLogitMargin === 'number' && (
            <SignalKeyValueRow
              label="Logit Margin (spoof - human)"
              value={`${record.peakLogitMargin >= 0 ? '+' : ''}${record.peakLogitMargin.toFixed(2)}`}
            />
          )}
          <SignalKeyValueRow
            label="Analysis Status"
            value={readableAnalysisStatus(record.analysisStatus)}
          />
          <SignalKeyValueRow label="Probability Notice" value="Not a fraud probability" />
        </div>
      </SignalCard>

      {/* 4. Plain-Language Explanation */}
      <SignalCard className="p-4 space-y-2.5">
        <SignalSectionHeader
          title="Plain-Language Summary"
          supportingText="Based strictly on actual model outputs — no unmeasured acoustic claims."
        />
        <p className="text-xs leading-relaxed text-[var(--ds-text-primary)]">
          {record.explanationSummary || statusSubtext}
        </p>
      </SignalCard>

      {/* 5. Recommended Next Steps */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="Recommended Next Steps"
          supportingText="Practical steps to stay safe regardless of model score."
        />
        <ol className="divide-y divide-[var(--ds-border)]">
          {steps.map((step, index) => (
            <li
              key={index}
              className="py-2.5 first:pt-0 last:pb-0 flex items-start gap-2.5 text-xs leading-relaxed text-[var(--ds-text-secondary)]"
            >
              <span className="font-mono font-semibold text-[var(--ds-purple-soft-text)] shrink-0">
                0{index + 1}.
              </span>
              <span>{step}</span>
            </li>
          ))}
        </ol>
      </SignalCard>

      {/* 6. Important Limitations & Uncertainty */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="Important Limitations & Uncertainty"
          supportingText="Understand what this check can and cannot prove."
        />
        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          {record.limitationsText || STANDARD_LIMITATIONS}
        </p>

        <SignalButton
          variant="ghost"
          onClick={() => setShowTechnicalDetails((prev) => !prev)}
          className="w-full min-h-[40px] text-xs"
        >
          {showTechnicalDetails ? (
            <>
              <ChevronUp className="w-4 h-4" aria-hidden="true" />
              Hide Technical Model Details
            </>
          ) : (
            <>
              <ChevronDown className="w-4 h-4" aria-hidden="true" />
              Show Technical Model Details
            </>
          )}
        </SignalButton>

        {showTechnicalDetails && (
          <div>
            <SignalKeyValueRow label="Model" value={record.modelName} />
            <SignalKeyValueRow label="Model Version" value={record.modelVersion} />
            {typeof record.rawSpoofLogit === 'number' &&
              typeof record.rawBonaFideLogit === 'number' && (
                <SignalKeyValueRow
                  label="Raw Logits [spoof, human]"
                  value={`[${record.rawSpoofLogit.toFixed(2)}, ${record.rawBonaFideLogit.toFixed(2)}]`}
                  valueTone="purple"
                />
              )}
            {typeof record.segmentCount === 'number' && record.segmentCount > 0 && (
              <SignalKeyValueRow
                label="Analyzed Segments"
                value={`${record.segmentCount} x [1, 64600]`}
              />
            )}
            {typeof record.inferenceLatencyMs === 'number' && (
              <SignalKeyValueRow
                label="Inference Time"
                value={`${record.inferenceLatencyMs} ms`}
              />
            )}
            <SignalKeyValueRow
              label="Audio Stored"
              value="Metadata only (no audio saved)"
              valueTone="safe"
            />
          </div>
        )}
      </SignalCard>

      {/* 7. Return to Voice Lab, View History, and Optional Delete */}
      <div className="space-y-2">
        <SignalButton variant="primary" onClick={onReturnToVoiceLab} className="w-full">
          <FileAudio className="w-4 h-4" aria-hidden="true" />
          Return to Voice Lab
        </SignalButton>
        <SignalButton variant="secondary" onClick={onOpenHistory} className="w-full">
          <History className="w-4 h-4" aria-hidden="true" />
          View History
        </SignalButton>
        {onDeleteRecord && (
          <SignalButton
            variant="ghost"
            onClick={() => setShowDeleteDialog(true)}
            className="w-full min-h-[42px] text-xs"
          >
            <Trash2 className="w-4 h-4" aria-hidden="true" />
            Delete This Report
          </SignalButton>
        )}
      </div>

      <SignalAlertDialog
        isOpen={showDeleteDialog}
        title="Delete Analysis Report?"
        message={`This removes "${record.sourceLabel}" from local history on this device. No audio recordings are stored.`}
        confirmLabel="Delete Report"
        dismissLabel="Cancel"
        isHighRisk
        onConfirm={() => {
          setShowDeleteDialog(false);
          onDeleteRecord?.(record.id);
        }}
        onDismiss={() => setShowDeleteDialog(false)}
      />
    </div>
  );
}
