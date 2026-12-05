import React, { useMemo, useState } from 'react';
import { ChevronRight, Search, Trash2 } from 'lucide-react';
import { ActivityViewOverride, VoiceAnalysisRecord } from '../data/homeData';
import {
  filterHistoryRecords,
  HISTORY_FILTER_OPTIONS,
  HistoryFilterOption,
} from '../data/historyStore';
import { readableAnalysisStatus } from '../data/riskAssessmentEngine';
import {
  SignalAlertDialog,
  SignalButton,
  SignalCard,
  SignalRiskLabel,
  SignalStateView,
} from './SignalPrimitives';

interface HistoryViewProps {
  records: VoiceAnalysisRecord[];
  viewOverride: ActivityViewOverride;
  onRetryLoad: () => void;
  onOpenVoiceLab: () => void;
  onOpenReport: (recordId: string) => void;
  onDeleteRecord: (recordId: string) => void;
  onClearAllHistory: () => void;
}

/**
 * Companion DARK SIGNAL History screen mirroring Android Phase 12 `HistoryScreen`.
 * Clean, readable list with category filters, filename/label search, tap-to-open report,
 * and safe confirmation dialogs for individual and bulk deletion.
 */
export function HistoryView({
  records,
  viewOverride,
  onRetryLoad,
  onOpenVoiceLab,
  onOpenReport,
  onDeleteRecord,
  onClearAllHistory,
}: HistoryViewProps) {
  const [selectedFilter, setSelectedFilter] = useState<HistoryFilterOption>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [pendingDeleteId, setPendingDeleteId] = useState<string | null>(null);
  const [showClearAllDialog, setShowClearAllDialog] = useState(false);

  const filteredRecords = useMemo(
    () => filterHistoryRecords(records, selectedFilter, searchQuery),
    [records, selectedFilter, searchQuery],
  );

  return (
    <div className="space-y-4">
      <div className="space-y-1">
        <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">
          Verification History
        </h2>
        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          Local metadata-only history of your real voice analyses. Raw audio recordings are never
          saved.
        </p>
      </div>

      {viewOverride === 'loading' && (
        <SignalStateView
          kind="loading"
          title="Loading Verification History"
          supportingText="Reading locally saved analysis reports from storage."
        />
      )}

      {viewOverride === 'error' && (
        <SignalStateView
          kind="error"
          title="History Unavailable"
          supportingText="Local analysis storage could not be read."
          actionLabel="Try Again"
          onAction={onRetryLoad}
        />
      )}

      {viewOverride === 'actual' && records.length === 0 && (
        <SignalStateView
          kind="empty"
          title="No Voice Analyses Yet"
          supportingText="Open Voice Lab, choose an audio recording, and run Signal Scan. Completed, inconclusive, and failed checks appear here automatically."
          actionLabel="Run First Analysis"
          onAction={onOpenVoiceLab}
        />
      )}

      {viewOverride === 'actual' && records.length > 0 && (
        <>
          {/* Search by filename or privacy-safe label */}
          <div className="relative">
            <Search
              className="w-4 h-4 text-[var(--ds-text-muted)] absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none"
              aria-hidden="true"
            />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search by filename or label"
              aria-label="Search history by filename or label"
              className="w-full min-h-[44px] pl-10 pr-3.5 py-2 rounded-xl bg-[var(--ds-surface)] text-[var(--ds-text-primary)] placeholder:text-[var(--ds-text-muted)] text-xs border border-[var(--ds-border)] focus:outline-none focus:border-[#6425A5] focus:ring-2 focus:ring-[#6425A5]/30"
            />
          </div>

          {/* Easy-to-reach interactive filter controls */}
          <div
            role="group"
            aria-label="Filter analysis history"
            className="flex items-center gap-1.5 overflow-x-auto pb-1"
          >
            {HISTORY_FILTER_OPTIONS.map((option) => {
              const isSelected = selectedFilter === option.key;
              return (
                <button
                  key={option.key}
                  type="button"
                  onClick={() => setSelectedFilter(option.key)}
                  aria-pressed={isSelected}
                  className={`min-h-[36px] px-3 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap shrink-0 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)] ${
                    isSelected
                      ? 'bg-[#6425A5] text-[#F5F0E8]'
                      : 'bg-[var(--ds-surface)] text-[var(--ds-text-secondary)] border border-[var(--ds-border)] hover:text-[var(--ds-text-primary)]'
                  }`}
                >
                  {option.label}
                </button>
              );
            })}
          </div>

          {filteredRecords.length === 0 ? (
            <SignalStateView
              kind="empty"
              title="No Matching Reports"
              supportingText="No saved reports match your current filter or search term."
              actionLabel="Reset Filters"
              onAction={() => {
                setSelectedFilter('all');
                setSearchQuery('');
              }}
            />
          ) : (
            <SignalCard className="p-3 divide-y divide-[var(--ds-border)]">
              {filteredRecords.map((record) => {
                const formattedDate = new Date(record.analyzedAtEpochMs).toLocaleString([], {
                  month: 'short',
                  day: 'numeric',
                  hour: '2-digit',
                  minute: '2-digit',
                });
                return (
                  <div key={record.id} className="py-3 first:pt-1 last:pb-1 space-y-2">
                    <div className="flex items-start justify-between gap-2">
                      <button
                        type="button"
                        onClick={() => onOpenReport(record.id)}
                        className="flex-1 min-w-0 text-left space-y-0.5 rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)]"
                      >
                        <p className="text-sm font-semibold text-[var(--ds-text-primary)] truncate">
                          {record.sourceLabel}
                        </p>
                        <p className="font-mono text-[11px] text-[var(--ds-text-muted)] truncate">
                          {formattedDate} · {readableAnalysisStatus(record.analysisStatus)} ·{' '}
                          {record.modelVersion}
                        </p>
                      </button>

                      <div className="flex items-center gap-0.5 shrink-0">
                        <button
                          type="button"
                          onClick={() => setPendingDeleteId(record.id)}
                          aria-label={`Delete ${record.sourceLabel}`}
                          className="min-w-[36px] min-h-[36px] flex items-center justify-center rounded-lg text-[var(--ds-text-muted)] hover:text-[var(--ds-crimson-soft-text)] hover:bg-[var(--ds-container)]"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => onOpenReport(record.id)}
                          aria-label={`Open full report for ${record.sourceLabel}`}
                          className="min-w-[36px] min-h-[36px] flex items-center justify-center rounded-lg text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)]"
                        >
                          <ChevronRight className="w-4 h-4" />
                        </button>
                      </div>
                    </div>

                    <button
                      type="button"
                      onClick={() => onOpenReport(record.id)}
                      className="block text-left"
                    >
                      <SignalRiskLabel tier={record.riskTier} />
                    </button>
                  </div>
                );
              })}
            </SignalCard>
          )}

          <SignalButton
            variant="ghost"
            onClick={() => setShowClearAllDialog(true)}
            className="w-full min-h-[42px] text-xs"
          >
            <Trash2 className="w-4 h-4" aria-hidden="true" />
            Clear All History ({records.length})
          </SignalButton>
        </>
      )}

      <SignalAlertDialog
        isOpen={pendingDeleteId !== null}
        title="Delete Report?"
        message="This permanently removes this analysis entry from your device history."
        confirmLabel="Delete"
        dismissLabel="Cancel"
        isHighRisk
        onConfirm={() => {
          if (pendingDeleteId) {
            onDeleteRecord(pendingDeleteId);
          }
          setPendingDeleteId(null);
        }}
        onDismiss={() => setPendingDeleteId(null)}
      />

      <SignalAlertDialog
        isOpen={showClearAllDialog}
        title="Clear All Analysis History?"
        message="All locally saved voice analysis reports will be permanently deleted from this device."
        confirmLabel="Clear All"
        dismissLabel="Cancel"
        isHighRisk
        onConfirm={() => {
          setShowClearAllDialog(false);
          onClearAllHistory();
        }}
        onDismiss={() => setShowClearAllDialog(false)}
      />
    </div>
  );
}
