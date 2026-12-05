import { RiskTier } from '../theme/tokens';
import { AnalysisOutcomeStatus, VoiceAnalysisRecord } from './homeData';
import type { SegmentInferenceOutput, VoiceInferenceOutput } from './voiceInferenceEngine';

/**
 * Operational uncalibrated AASIST logit-margin thresholds.
 * Documented in docs/AI_MODEL_CARD.md Section 5:
 * - Official AASIST ASVspoof 2019 LA benchmark reports EER ~0.83% and min t-DCF ~0.0275
 *   using a posteriori oracle thresholds; raw logits are NOT calibrated fraud probabilities.
 * - These conservative bands act as engineering guardrails and preserve an explicit
 *   Inconclusive zone when model outputs are ambiguous, conflicting, or too short.
 */
export const AMBIGUITY_MARGIN_THRESHOLD = 0.75;
export const HIGH_RISK_MARGIN_THRESHOLD = 2.25;
export const CONFLICTING_SEGMENT_SPREAD_THRESHOLD = 3.5;
export const MIN_CONFIDENT_DURATION_MS = 1000;

export const MODEL_SCORE_DISCLAIMER =
  'This number is an uncalibrated acoustic model score derived from the AASIST output logits — not a percentage probability of fraud or authenticity.';

export const STANDARD_LIMITATIONS =
  'AASIST was trained on ASVspoof 2019 Logical Access audio (EER ~0.83% on that lab benchmark). Real-world phone compression, messaging codecs, background noise, short clips, or newer voice generators can reduce accuracy. Treat this result as one signal alongside independent verification.';

export interface RiskClassificationResult {
  riskTier: RiskTier;
  analysisStatus: AnalysisOutcomeStatus;
  inconclusiveReason: string | null;
  peakSegment: SegmentInferenceOutput;
  meanLogitMargin: number;
  segmentMarginSpread: number;
}

export function classifyAasistSegments(
  segments: SegmentInferenceOutput[],
  analyzedDurationMs: number | null = null,
): RiskClassificationResult {
  if (segments.length === 0) {
    throw new Error('Cannot classify empty segment outputs.');
  }

  let peakSegment = segments[0];
  let minMargin = segments[0].logitMargin;
  let maxMargin = segments[0].logitMargin;
  let marginSum = 0;

  for (const seg of segments) {
    marginSum += seg.logitMargin;
    if (seg.logitMargin > peakSegment.logitMargin) {
      peakSegment = seg;
    }
    if (seg.logitMargin < minMargin) minMargin = seg.logitMargin;
    if (seg.logitMargin > maxMargin) maxMargin = seg.logitMargin;
  }

  const meanLogitMargin = marginSum / segments.length;
  const spread = maxMargin - minMargin;

  if (analyzedDurationMs !== null && analyzedDurationMs < MIN_CONFIDENT_DURATION_MS) {
    return {
      riskTier: 'INCONCLUSIVE',
      analysisStatus: 'INCONCLUSIVE',
      inconclusiveReason:
        'The audio clip is under 1 second long, which is too brief for reliable anti-spoofing classification.',
      peakSegment,
      meanLogitMargin,
      segmentMarginSpread: spread,
    };
  }

  if (Math.abs(peakSegment.logitMargin) < AMBIGUITY_MARGIN_THRESHOLD) {
    return {
      riskTier: 'INCONCLUSIVE',
      analysisStatus: 'INCONCLUSIVE',
      inconclusiveReason:
        'The model logits for synthetic and human speech were too close to assign a Low, Suspicious, or High category confidently.',
      peakSegment,
      meanLogitMargin,
      segmentMarginSpread: spread,
    };
  }

  if (
    segments.length > 1 &&
    peakSegment.logitMargin < HIGH_RISK_MARGIN_THRESHOLD &&
    spread >= CONFLICTING_SEGMENT_SPREAD_THRESHOLD &&
    meanLogitMargin < 0
  ) {
    return {
      riskTier: 'INCONCLUSIVE',
      analysisStatus: 'INCONCLUSIVE',
      inconclusiveReason:
        'Different windows of this recording produced conflicting model scores, so VoiceTrust AI avoided forcing a single risk tier.',
      peakSegment,
      meanLogitMargin,
      segmentMarginSpread: spread,
    };
  }

  if (peakSegment.logitMargin >= HIGH_RISK_MARGIN_THRESHOLD) {
    return {
      riskTier: 'HIGH',
      analysisStatus: 'COMPLETED',
      inconclusiveReason: null,
      peakSegment,
      meanLogitMargin,
      segmentMarginSpread: spread,
    };
  }

  if (peakSegment.logitMargin >= AMBIGUITY_MARGIN_THRESHOLD) {
    return {
      riskTier: 'ELEVATED',
      analysisStatus: 'COMPLETED',
      inconclusiveReason: null,
      peakSegment,
      meanLogitMargin,
      segmentMarginSpread: spread,
    };
  }

  return {
    riskTier: 'LOW',
    analysisStatus: 'COMPLETED',
    inconclusiveReason: null,
    peakSegment,
    meanLogitMargin,
    segmentMarginSpread: spread,
  };
}

export function readableRiskCategory(tier: RiskTier): string {
  switch (tier) {
    case 'LOW':
      return 'Low Risk';
    case 'ELEVATED':
      return 'Suspicious';
    case 'HIGH':
      return 'High Risk';
    case 'INCONCLUSIVE':
      return 'Inconclusive';
    case 'UNVERIFIED':
      return 'Unverified';
  }
}

export function readableAnalysisStatus(status: AnalysisOutcomeStatus): string {
  switch (status) {
    case 'COMPLETED':
      return 'Completed';
    case 'INCONCLUSIVE':
      return 'Inconclusive';
    case 'FAILED':
      return 'Failed';
  }
}

export function recommendedStepsFor(tier: RiskTier): string[] {
  switch (tier) {
    case 'HIGH':
      return [
        'Pause immediately — do not send money, share one-time passcodes, or approve account changes.',
        'Hang up and call the person or organization back using a trusted saved number or official website.',
        'Confirm identity with a private detail or family safe word that is not publicly available.',
      ];
    case 'ELEVATED':
      return [
        'Treat the recording cautiously and confirm the speaker through an independent channel.',
        'Avoid acting on urgent financial, credential, or gift-card requests until verified.',
        'If the clip was heavily compressed or noisy, test a clearer recording if available.',
      ];
    case 'LOW':
      return [
        'Low Risk does not prove authenticity — still verify urgent financial or security requests directly.',
        'Use a known callback number whenever someone asks for codes, transfers, or sensitive information.',
      ];
    case 'INCONCLUSIVE':
    case 'UNVERIFIED':
      return [
        'Do not rely on this check to confirm whether the voice is real or synthetic.',
        'Verify the speaker independently using a trusted saved phone number or in-person check.',
        'Try a clearer recording longer than 2 seconds with minimal background noise if available.',
      ];
  }
}

export function sanitizePrivacySafeLabel(rawLabel: string): string {
  const leaf = rawLabel
    .trim()
    .split('/')
    .pop()
    ?.split('\\')
    .pop()
    ?.replace(/\s+/g, ' ')
    .trim();
  if (!leaf) return 'Voice Clip';
  return leaf.length > 64 ? `${leaf.slice(0, 61)}...` : leaf;
}

function buildOutputGroundedSummary(
  classification: RiskClassificationResult,
  scorePercent: number,
  segmentCount: number,
): string {
  const windowLabel = segmentCount === 1 ? '1 audio window' : `${segmentCount} audio windows`;
  const marginText = `${classification.peakSegment.logitMargin >= 0 ? '+' : ''}${classification.peakSegment.logitMargin.toFixed(2)}`;

  switch (classification.riskTier) {
    case 'HIGH':
      return `Across ${windowLabel}, the AASIST anti-spoofing model produced a strong synthetic-speech signal (uncalibrated score ${scorePercent}/100, peak logit margin ${marginText}). This indicates signals associated with synthetic or spoofed speech, though it does not prove fraud on its own.`;
    case 'ELEVATED':
      return `Across ${windowLabel}, the AASIST anti-spoofing model leaned toward synthetic-speech patterns (uncalibrated score ${scorePercent}/100, peak logit margin ${marginText}). Further verification is recommended before trusting any urgent request.`;
    case 'LOW':
      return `Across ${windowLabel}, the AASIST anti-spoofing model leaned toward human speech (uncalibrated score ${scorePercent}/100, peak logit margin ${marginText}). Low Risk does not prove authenticity — always verify urgent or sensitive requests independently.`;
    case 'INCONCLUSIVE':
    case 'UNVERIFIED':
      return (
        classification.inconclusiveReason ??
        `Across ${windowLabel}, the model output (score ${scorePercent}/100, logit margin ${marginText}) was too ambiguous to assign a Low, Suspicious, or High Risk category.`
      );
  }
}

export function buildExplainableRecord(params: {
  id: string;
  sourceLabel: string;
  analyzedAtEpochMs: number;
  durationMs: number;
  output: VoiceInferenceOutput;
  modelVersion?: string;
}): VoiceAnalysisRecord {
  const classification = classifyAasistSegments(
    params.output.segmentOutputs,
    params.durationMs,
  );
  const scorePercent = Math.round(
    Math.max(0, Math.min(1, params.output.uncalibratedSpoofScore)) * 100,
  );
  const durationSeconds = Math.max(1, Math.round(params.durationMs / 1000));

  return {
    id: params.id,
    sourceLabel: sanitizePrivacySafeLabel(params.sourceLabel),
    analyzedAtEpochMs: params.analyzedAtEpochMs,
    durationSeconds,
    riskTier: classification.riskTier,
    analysisStatus: classification.analysisStatus,
    syntheticScorePercent: scorePercent,
    peakLogitMargin: classification.peakSegment.logitMargin,
    rawSpoofLogit: classification.peakSegment.spoofLogit,
    rawBonaFideLogit: classification.peakSegment.bonaFideLogit,
    segmentCount: params.output.segmentOutputs.length,
    inferenceLatencyMs: params.output.inferenceLatencyMs,
    modelName: params.output.modelMetadata.modelName,
    modelVersion: params.modelVersion ?? `${params.output.modelMetadata.modelId} · v1.0`,
    explanationSummary: buildOutputGroundedSummary(
      classification,
      scorePercent,
      params.output.segmentOutputs.length,
    ),
    scoreMeaning: MODEL_SCORE_DISCLAIMER,
    limitationsText: STANDARD_LIMITATIONS,
    recommendedSteps: recommendedStepsFor(classification.riskTier),
    failureReason: null,
  };
}

export function buildFailedRecord(params: {
  id: string;
  sourceLabel: string;
  analyzedAtEpochMs: number;
  durationMs: number;
  modelName: string;
  modelVersion: string;
  failureReason: string;
}): VoiceAnalysisRecord {
  return {
    id: params.id,
    sourceLabel: sanitizePrivacySafeLabel(params.sourceLabel),
    analyzedAtEpochMs: params.analyzedAtEpochMs,
    durationSeconds: Math.max(0, Math.round(params.durationMs / 1000)),
    riskTier: 'UNVERIFIED',
    analysisStatus: 'FAILED',
    syntheticScorePercent: null,
    peakLogitMargin: null,
    rawSpoofLogit: null,
    rawBonaFideLogit: null,
    segmentCount: 0,
    inferenceLatencyMs: null,
    modelName: params.modelName,
    modelVersion: params.modelVersion,
    explanationSummary:
      'VoiceTrust AI could not complete model scoring for this audio clip. No risk category was guessed or invented.',
    scoreMeaning:
      'No model score was produced because analysis stopped before inference completed.',
    limitationsText: STANDARD_LIMITATIONS,
    recommendedSteps: recommendedStepsFor('UNVERIFIED'),
    failureReason: params.failureReason,
  };
}
