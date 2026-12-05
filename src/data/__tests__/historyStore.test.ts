import assert from 'node:assert/strict';
import test from 'node:test';
import {
  addHistoryRecord,
  clearAllHistoryRecords,
  deleteHistoryRecord,
  filterHistoryRecords,
  HistoryStorageAdapter,
  loadHistoryRecords,
} from '../historyStore';
import { VoiceAnalysisRecord } from '../homeData';

function createMemoryStorage(): HistoryStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (key) => map.get(key) ?? null,
    setItem: (key, value) => {
      map.set(key, value);
    },
    removeItem: (key) => {
      map.delete(key);
    },
  };
}

function makeRecord(
  id: string,
  sourceLabel: string,
  riskTier: VoiceAnalysisRecord['riskTier'],
  analysisStatus: VoiceAnalysisRecord['analysisStatus'],
  analyzedAtEpochMs: number,
): VoiceAnalysisRecord {
  return {
    id,
    sourceLabel,
    analyzedAtEpochMs,
    durationSeconds: 5,
    riskTier,
    analysisStatus,
    syntheticScorePercent: analysisStatus === 'FAILED' ? null : 42,
    modelName: 'AASIST (ASVspoof 2019 LA)',
    modelVersion: 'aasist-la-16k · v1.0',
    explanationSummary: 'Summary',
    scoreMeaning: 'Uncalibrated score',
    limitationsText: 'Limitations',
    recommendedSteps: ['Verify independently'],
    failureReason: analysisStatus === 'FAILED' ? 'Decode error' : null,
  };
}

test('persists metadata records across reloads and deletes individual or all entries cleanly', () => {
  const storage = createMemoryStorage();
  assert.deepEqual(loadHistoryRecords(storage), []);

  const r1 = makeRecord('1', 'family_call.wav', 'LOW', 'COMPLETED', 1000);
  const r2 = makeRecord('2', 'urgent_wire.mp3', 'HIGH', 'COMPLETED', 2000);

  let records = addHistoryRecord([], r1, storage);
  records = addHistoryRecord(records, r2, storage);

  // Simulate app restart by reading fresh from storage
  const reloaded = loadHistoryRecords(storage);
  assert.deepEqual(
    reloaded.map((r) => r.id),
    ['2', '1'],
  );

  // Delete single item and verify persistence
  deleteHistoryRecord(reloaded, '2', storage);
  assert.deepEqual(
    loadHistoryRecords(storage).map((r) => r.id),
    ['1'],
  );

  // Clear all history and verify empty persistence
  clearAllHistoryRecords(storage);
  assert.deepEqual(loadHistoryRecords(storage), []);
});

test('filters by all categories and searches case-insensitively by filename or label', () => {
  const records = [
    makeRecord('1', 'family_call.wav', 'LOW', 'COMPLETED', 5000),
    makeRecord('2', 'bank_voicemail.m4a', 'ELEVATED', 'COMPLETED', 4000),
    makeRecord('3', 'urgent_transfer.mp3', 'HIGH', 'COMPLETED', 3000),
    makeRecord('4', 'noisy_clip.wav', 'INCONCLUSIVE', 'INCONCLUSIVE', 2000),
    makeRecord('5', 'corrupt_note.aac', 'UNVERIFIED', 'FAILED', 1000),
  ];

  assert.equal(filterHistoryRecords(records, 'all', '').length, 5);
  assert.deepEqual(
    filterHistoryRecords(records, 'low_risk', '').map((r) => r.id),
    ['1'],
  );
  assert.deepEqual(
    filterHistoryRecords(records, 'suspicious', '').map((r) => r.id),
    ['2'],
  );
  assert.deepEqual(
    filterHistoryRecords(records, 'high_risk', '').map((r) => r.id),
    ['3'],
  );
  assert.deepEqual(
    filterHistoryRecords(records, 'inconclusive_or_failed', '').map((r) => r.id),
    ['4', '5'],
  );
  assert.deepEqual(
    filterHistoryRecords(records, 'all', 'VOICEMAIL').map((r) => r.id),
    ['2'],
  );
  assert.deepEqual(filterHistoryRecords(records, 'high_risk', 'voicemail'), []);
});
