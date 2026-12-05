import { VoiceAnalysisRecord } from './homeData';

export type HistoryFilterOption =
  | 'all'
  | 'low_risk'
  | 'suspicious'
  | 'high_risk'
  | 'inconclusive_or_failed';

export const HISTORY_FILTER_OPTIONS: { key: HistoryFilterOption; label: string }[] = [
  { key: 'all', label: 'All' },
  { key: 'low_risk', label: 'Low Risk' },
  { key: 'suspicious', label: 'Suspicious' },
  { key: 'high_risk', label: 'High Risk' },
  { key: 'inconclusive_or_failed', label: 'Inconclusive / Failed' },
];

export const HISTORY_STORAGE_KEY = 'voicetrust_analysis_history_v2';

export interface HistoryStorageAdapter {
  getItem: (key: string) => string | null;
  setItem: (key: string, value: string) => void;
  removeItem: (key: string) => void;
}

function getDefaultStorage(): HistoryStorageAdapter | null {
  if (typeof window === 'undefined' || !window.localStorage) return null;
  return window.localStorage;
}

export function filterHistoryRecords(
  records: VoiceAnalysisRecord[],
  filter: HistoryFilterOption,
  query: string,
): VoiceAnalysisRecord[] {
  const normalized = query.trim().toLowerCase();
  return records.filter((record) => {
    let matchesFilter = true;
    if (filter === 'low_risk') {
      matchesFilter = record.analysisStatus === 'COMPLETED' && record.riskTier === 'LOW';
    } else if (filter === 'suspicious') {
      matchesFilter = record.analysisStatus === 'COMPLETED' && record.riskTier === 'ELEVATED';
    } else if (filter === 'high_risk') {
      matchesFilter = record.analysisStatus === 'COMPLETED' && record.riskTier === 'HIGH';
    } else if (filter === 'inconclusive_or_failed') {
      matchesFilter =
        record.analysisStatus === 'INCONCLUSIVE' ||
        record.analysisStatus === 'FAILED' ||
        record.riskTier === 'INCONCLUSIVE' ||
        record.riskTier === 'UNVERIFIED';
    }

    const matchesQuery =
      normalized.length === 0 ||
      record.sourceLabel.toLowerCase().includes(normalized) ||
      record.modelVersion.toLowerCase().includes(normalized);

    return matchesFilter && matchesQuery;
  });
}

/**
 * Local metadata-only persistence mirror of Android Room `RoomAnalysisHistoryStore`.
 * Never stores raw audio buffers; starts empty until real analyses or verified QA checks are saved.
 */
export function loadHistoryRecords(
  storage: HistoryStorageAdapter | null = getDefaultStorage(),
): VoiceAnalysisRecord[] {
  if (!storage) return [];
  try {
    const raw = storage.getItem(HISTORY_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return (parsed as VoiceAnalysisRecord[]).sort(
      (a, b) => b.analyzedAtEpochMs - a.analyzedAtEpochMs,
    );
  } catch {
    return [];
  }
}

export function saveHistoryRecords(
  records: VoiceAnalysisRecord[],
  storage: HistoryStorageAdapter | null = getDefaultStorage(),
): void {
  if (!storage) return;
  try {
    storage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(records));
  } catch {
    // Ignore storage quota errors gracefully
  }
}

export function addHistoryRecord(
  existing: VoiceAnalysisRecord[],
  record: VoiceAnalysisRecord,
  storage: HistoryStorageAdapter | null = getDefaultStorage(),
): VoiceAnalysisRecord[] {
  const deduped = existing.filter((item) => item.id !== record.id);
  const next = [record, ...deduped].sort(
    (a, b) => b.analyzedAtEpochMs - a.analyzedAtEpochMs,
  );
  saveHistoryRecords(next, storage);
  return next;
}

export function deleteHistoryRecord(
  existing: VoiceAnalysisRecord[],
  recordId: string,
  storage: HistoryStorageAdapter | null = getDefaultStorage(),
): VoiceAnalysisRecord[] {
  const next = existing.filter((item) => item.id !== recordId);
  saveHistoryRecords(next, storage);
  return next;
}

export function clearAllHistoryRecords(
  storage: HistoryStorageAdapter | null = getDefaultStorage(),
): VoiceAnalysisRecord[] {
  if (storage) {
    try {
      storage.removeItem(HISTORY_STORAGE_KEY);
    } catch {
      // Ignore storage removal errors gracefully
    }
  }
  return [];
}
