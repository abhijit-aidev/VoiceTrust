import assert from 'node:assert/strict';
import test from 'node:test';
import {
  buildExplainableRecord,
  buildFailedRecord,
  classifyAasistSegments,
  sanitizePrivacySafeLabel,
} from '../riskAssessmentEngine';
import {
  AASIST_MODEL_METADATA,
  interpretAasistLogits,
  SegmentInferenceOutput,
  stableBinarySoftmaxFirst,
} from '../voiceInferenceEngine';

function makeSegment(index: number, spoof: number, bonaFide: number): SegmentInferenceOutput {
  return {
    segmentIndex: index,
    startTimeMs: index * 4037,
    endTimeMs: (index + 1) * 4037,
    spoofLogit: spoof,
    bonaFideLogit: bonaFide,
    logitMargin: spoof - bonaFide,
    uncalibratedSpoofScore: stableBinarySoftmaxFirst(spoof, bonaFide),
  };
}

test('classifies Low Risk, Suspicious, High Risk, and Inconclusive deterministically', () => {
  const low = classifyAasistSegments([makeSegment(0, -2.5, 1.5)], 4000);
  assert.equal(low.riskTier, 'LOW');
  assert.equal(low.analysisStatus, 'COMPLETED');

  const suspicious = classifyAasistSegments([makeSegment(0, 1.6, 0.2)], 4000);
  assert.equal(suspicious.riskTier, 'ELEVATED');
  assert.equal(suspicious.analysisStatus, 'COMPLETED');

  const high = classifyAasistSegments([makeSegment(0, 3.6, -1.0)], 4000);
  assert.equal(high.riskTier, 'HIGH');
  assert.equal(high.analysisStatus, 'COMPLETED');

  const ambiguous = classifyAasistSegments([makeSegment(0, 0.3, -0.2)], 4000);
  assert.equal(ambiguous.riskTier, 'INCONCLUSIVE');
  assert.equal(ambiguous.analysisStatus, 'INCONCLUSIVE');
  assert.ok(ambiguous.inconclusiveReason);
});

test('marks clips under 1 second or with conflicting multi-segment spread as Inconclusive', () => {
  const shortClip = classifyAasistSegments([makeSegment(0, 3.8, -1.2)], 650);
  assert.equal(shortClip.riskTier, 'INCONCLUSIVE');
  assert.equal(shortClip.analysisStatus, 'INCONCLUSIVE');

  const conflicting = classifyAasistSegments(
    [makeSegment(0, -3.2, 1.2), makeSegment(1, 1.3, -0.1)],
    8000,
  );
  assert.equal(conflicting.riskTier, 'INCONCLUSIVE');
  assert.equal(conflicting.analysisStatus, 'INCONCLUSIVE');
});

test('buildExplainableRecord enforces honest safety wording and zero invented acoustic claims', () => {
  const output = interpretAasistLogits({
    segments: [
      {
        segmentIndex: 0,
        startTimeMs: 0,
        endTimeMs: 4037,
        shape: [1, 64600],
        values: new Float32Array(0),
        wasPadded: false,
        release: () => {},
      },
    ],
    rawLogitsPerSegment: [[-2.4, 1.8]],
    modelMetadata: AASIST_MODEL_METADATA,
    inferenceLatencyMs: 62,
  });

  const record = buildExplainableRecord({
    id: 'r-low-1',
    sourceLabel: '/storage/emulated/0/VoiceNotes/family_note.wav',
    analyzedAtEpochMs: 1700000000000,
    durationMs: 4037,
    output,
  });

  assert.equal(record.sourceLabel, 'family_note.wav');
  assert.equal(record.riskTier, 'LOW');
  assert.match(record.explanationSummary, /does not prove authenticity/i);
  assert.match(record.scoreMeaning, /not a percentage probability of fraud/i);
  assert.doesNotMatch(record.explanationSummary, /breathing|pitch|jitter|shimmer/i);
});

test('buildFailedRecord and sanitizePrivacySafeLabel store metadata safely with no fabricated score', () => {
  assert.equal(sanitizePrivacySafeLabel('  C:\\Users\\Alice\\call.mp3  '), 'call.mp3');
  assert.equal(sanitizePrivacySafeLabel('   '), 'Voice Clip');

  const failed = buildFailedRecord({
    id: 'f-1',
    sourceLabel: 'corrupt.m4a',
    analyzedAtEpochMs: 1700000000000,
    durationMs: 0,
    modelName: AASIST_MODEL_METADATA.modelName,
    modelVersion: 'aasist-la-16k · v1.0',
    failureReason: 'Malformed AAC frame',
  });

  assert.equal(failed.analysisStatus, 'FAILED');
  assert.equal(failed.riskTier, 'UNVERIFIED');
  assert.equal(failed.syntheticScorePercent, null);
  assert.equal(failed.failureReason, 'Malformed AAC frame');
});
