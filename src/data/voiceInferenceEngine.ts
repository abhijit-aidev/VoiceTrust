import {
  AntiSpoofingModelInputSpec,
  AudioTensorSegment,
  DOCUMENTED_MODEL_PROFILES,
  formatTensorShape,
  getExpectedSegmentShape,
  PreparedTensorBatch,
} from './audioPreprocessingEngine';
import { RiskTier } from '../theme/tokens';
import { classifyAasistSegments } from './riskAssessmentEngine';

export type ModelReadinessState =
  | 'not_loaded'
  | 'loading'
  | 'ready'
  | 'asset_missing'
  | 'unsupported_device'
  | 'initialization_failed';

export interface InferenceModelMetadata {
  modelId: string;
  modelName: string;
  sourceRepository: string;
  license: string;
  runtimeName: string;
  assetPath: string;
  trainingDataset: string;
  knownLimitations: string;
}

export interface ModelCandidateComparison {
  id: 'aasist' | 'wav2vec2_xlsr';
  name: string;
  decision: 'selected' | 'deferred';
  source: string;
  license: string;
  parameterCount: string;
  estimatedOnnxSize: string;
  inputShape: string;
  runtime: string;
  rationale: string;
}

export const AASIST_DEFAULT_ASSET_PATH = 'models/aasist.onnx';

export const AASIST_MODEL_METADATA: InferenceModelMetadata = {
  modelId: DOCUMENTED_MODEL_PROFILES.aasist.modelId,
  modelName: 'AASIST (ASVspoof 2019 LA)',
  sourceRepository: 'github.com/clovaai/aasist',
  license: 'MIT License (NAVER Corp.)',
  runtimeName: 'ONNX Runtime Mobile (1.22.0)',
  assetPath: AASIST_DEFAULT_ASSET_PATH,
  trainingDataset: 'ASVspoof 2019 Logical Access (LA)',
  knownLimitations:
    'Trained on ASVspoof 2019 LA; raw logits are uncalibrated and accuracy may shift on modern neural TTS, heavy VoIP/cellular compression, or noisy audio.',
};

export const MODEL_RESEARCH_COMPARISON: ModelCandidateComparison[] = [
  {
    id: 'aasist',
    name: 'AASIST (clovaai/aasist)',
    decision: 'selected',
    source: 'github.com/clovaai/aasist (ICASSP 2022)',
    license: 'MIT License',
    parameterCount: '~297.9K (~85.3K AASIST-L)',
    estimatedOnnxSize: '~1.2 MB FP32 (~0.35 MB AASIST-L)',
    inputShape: '[1, 64600] · 16 kHz Mono Float32',
    runtime: 'ONNX Runtime Mobile 1.22.0 (CPU)',
    rationale:
      'Compact end-to-end raw-waveform graph attention network with permissive MIT licensing, tiny APK footprint, and direct PyTorch-to-ONNX opset 13 exportability.',
  },
  {
    id: 'wav2vec2_xlsr',
    name: 'Wav2Vec2-XLSR Anti-Spoofing',
    decision: 'deferred',
    source: 'Tak et al. (Odyssey 2022) / HuggingFace checkpoints',
    license: 'Apache-2.0 base / Mixed or CC-BY-NC-SA-4.0 fine-tuned',
    parameterCount: '~95M (Base) – 317M (XLSR-53)',
    estimatedOnnxSize: '~360 MB – 1.2 GB FP32 (~95–300 MB INT8)',
    inputShape: '[1, 64000] · 16 kHz Mono (0-mean/1-var)',
    runtime: 'ONNX Runtime Mobile (heavy RAM / latency)',
    rationale:
      'Stronger cross-domain robustness, but impractical for a default mobile APK bundle due to 100 MB–1.2 GB model size, peak RAM pressure, and non-commercial checkpoint licenses.',
  },
];

export interface SegmentInferenceOutput {
  segmentIndex: number;
  startTimeMs: number;
  endTimeMs: number;
  spoofLogit: number;
  bonaFideLogit: number;
  logitMargin: number;
  uncalibratedSpoofScore: number;
}

export interface VoiceInferenceOutput {
  modelMetadata: InferenceModelMetadata;
  segmentOutputs: SegmentInferenceOutput[];
  rawSpoofLogit: number;
  rawBonaFideLogit: number;
  peakLogitMargin: number;
  meanLogitMargin: number;
  uncalibratedSpoofScore: number;
  riskTier: RiskTier;
  aggregationMethod: string;
  inferenceLatencyMs: number;
  isCalibratedProbability: false;
  calibrationDisclaimer: string;
}

export const DEFAULT_CALIBRATION_DISCLAIMER =
  'Raw acoustic model output from ASVspoof 2019 LA training — not a calibrated probability of fraud. Always verify urgent requests using a trusted callback number.';

export class VoiceInferenceError extends Error {
  readonly userTitle: string;

  constructor(userTitle: string, message: string) {
    super(message);
    this.name = 'VoiceInferenceError';
    this.userTitle = userTitle;
  }
}

export class ModelAssetMissingError extends VoiceInferenceError {
  readonly assetPath: string;

  constructor(
    assetPath: string,
    message = `Pretrained model asset '${assetPath}' is not bundled in this build yet. Export official clovaai/aasist weights using tools/export_aasist_onnx.py and rebuild.`,
  ) {
    super('AI Model Asset Not Bundled', message);
    this.name = 'ModelAssetMissingError';
    this.assetPath = assetPath;
  }
}

export class UnsupportedInferenceDeviceError extends VoiceInferenceError {
  constructor(
    message = 'This device architecture does not support the bundled ONNX Runtime Mobile binary.',
  ) {
    super('Device Runtime Unsupported', message);
    this.name = 'UnsupportedInferenceDeviceError';
  }
}

export class ModelInitializationError extends VoiceInferenceError {
  constructor(message = 'The anti-spoofing model failed to initialize safely.') {
    super('Model Initialization Failed', message);
    this.name = 'ModelInitializationError';
  }
}

export class InferenceExecutionError extends VoiceInferenceError {
  constructor(message = 'Audio inference failed while executing the anti-spoofing model.') {
    super('Inference Execution Failed', message);
    this.name = 'InferenceExecutionError';
  }
}

export interface OnnxSessionRunner {
  runSingleSegment: (
    inputValues: Float32Array,
    inputShape: number[],
  ) => Promise<number[] | Float32Array> | number[] | Float32Array;
  close: () => Promise<void> | void;
}

export interface OnnxSessionFactory {
  createSession: (assetPath: string) => Promise<OnnxSessionRunner> | OnnxSessionRunner;
}

const AGGREGATION_METHOD = 'Peak spoof logit margin across analyzed segments';

export function stableBinarySoftmaxFirst(a: number, b: number): number {
  const m = Math.max(a, b);
  const ea = Math.exp(a - m);
  const eb = Math.exp(b - m);
  const denom = ea + eb;
  if (denom <= 0 || !Number.isFinite(denom)) return 0.5;
  return Math.max(0, Math.min(1, ea / denom));
}

/**
 * Pure deterministic interpreter for official clovaai/aasist [1, 2] binary logit outputs:
 * index 0 = spoof logit, index 1 = bona fide logit.
 */
export function interpretAasistLogits(params: {
  segments: AudioTensorSegment[];
  rawLogitsPerSegment: (number[] | Float32Array)[];
  modelMetadata: InferenceModelMetadata;
  inferenceLatencyMs: number;
}): VoiceInferenceOutput {
  const { segments, rawLogitsPerSegment, modelMetadata, inferenceLatencyMs } = params;

  if (segments.length === 0 || rawLogitsPerSegment.length === 0) {
    throw new InferenceExecutionError('Model returned no output logits for the analyzed audio.');
  }
  if (segments.length !== rawLogitsPerSegment.length) {
    throw new InferenceExecutionError(
      `Output count (${rawLogitsPerSegment.length}) did not match preprocessed segment count (${segments.length}).`,
    );
  }

  const segmentOutputs: SegmentInferenceOutput[] = segments.map((segment, idx) => {
    const logits = rawLogitsPerSegment[idx];
    if (logits.length !== 2) {
      throw new InferenceExecutionError(
        `Unexpected AASIST output shape at segment ${idx}: expected 2 logits [spoof, bona_fide], got ${logits.length}.`,
      );
    }
    const spoofLogit = Number(logits[0]);
    const bonaFideLogit = Number(logits[1]);
    if (!Number.isFinite(spoofLogit) || !Number.isFinite(bonaFideLogit)) {
      throw new InferenceExecutionError(
        `Model produced non-finite logits (NaN/Infinity) at segment ${idx}.`,
      );
    }
    const margin = spoofLogit - bonaFideLogit;
    const uncalibratedSpoofScore = stableBinarySoftmaxFirst(spoofLogit, bonaFideLogit);
    return {
      segmentIndex: segment.segmentIndex,
      startTimeMs: segment.startTimeMs,
      endTimeMs: segment.endTimeMs,
      spoofLogit,
      bonaFideLogit,
      logitMargin: margin,
      uncalibratedSpoofScore,
    };
  });

  const classification = classifyAasistSegments(segmentOutputs);
  const peakSegment = classification.peakSegment;

  return {
    modelMetadata,
    segmentOutputs,
    rawSpoofLogit: peakSegment.spoofLogit,
    rawBonaFideLogit: peakSegment.bonaFideLogit,
    peakLogitMargin: peakSegment.logitMargin,
    meanLogitMargin: classification.meanLogitMargin,
    uncalibratedSpoofScore: peakSegment.uncalibratedSpoofScore,
    riskTier: classification.riskTier,
    aggregationMethod: AGGREGATION_METHOD,
    inferenceLatencyMs: Math.max(0, Math.round(inferenceLatencyMs)),
    isCalibratedProbability: false,
    calibrationDisclaimer: DEFAULT_CALIBRATION_DISCLAIMER,
  };
}

/**
 * TypeScript counterpart to Android `OnnxAasistVoiceInferenceEngine`.
 * Caches the loaded ONNX session across analyses, validates tensor dimensions and buffer liveness,
 * and never produces synthetic or hardcoded verdicts when the model asset is absent.
 */
export class AasistInferenceEngine {
  readonly inputSpec: AntiSpoofingModelInputSpec;
  readonly modelMetadata: InferenceModelMetadata;
  private readonly sessionFactory: OnnxSessionFactory;
  private cachedSession: OnnxSessionRunner | null = null;
  private initPromise: Promise<OnnxSessionRunner> | null = null;
  private readiness: ModelReadinessState = 'not_loaded';

  constructor(
    sessionFactory: OnnxSessionFactory,
    inputSpec: AntiSpoofingModelInputSpec = DOCUMENTED_MODEL_PROFILES.aasist,
    modelMetadata: InferenceModelMetadata = AASIST_MODEL_METADATA,
  ) {
    this.sessionFactory = sessionFactory;
    this.inputSpec = inputSpec;
    this.modelMetadata = modelMetadata;
  }

  getReadinessState(): ModelReadinessState {
    return this.readiness;
  }

  async initialize(): Promise<void> {
    await this.ensureSessionLoaded();
  }

  async evaluate(batch: PreparedTensorBatch): Promise<VoiceInferenceOutput> {
    if (batch.isReleased()) {
      throw new InferenceExecutionError(
        'Cannot run inference on already-released temporary audio buffers.',
      );
    }
    if (batch.modelSpec.modelId !== this.inputSpec.modelId) {
      throw new InferenceExecutionError(
        `Preprocessed tensors were prepared for '${batch.modelSpec.modelId}', but engine expects '${this.inputSpec.modelId}'.`,
      );
    }
    if (batch.segments.length === 0) {
      throw new InferenceExecutionError('No preprocessed audio segments were provided for inference.');
    }

    const session = await this.ensureSessionLoaded();
    const expectedShape = getExpectedSegmentShape(this.inputSpec);
    const startMs = Date.now();
    const rawLogitsPerSegment: (number[] | Float32Array)[] = [];

    for (const segment of batch.segments) {
      const shapeMismatch =
        segment.shape.length !== expectedShape.length ||
        segment.shape.some((dim, i) => dim !== expectedShape[i]);
      if (shapeMismatch) {
        throw new InferenceExecutionError(
          `Segment ${segment.segmentIndex} shape ${formatTensorShape(segment.shape)} does not match required ${formatTensorShape(expectedShape)}.`,
        );
      }
      try {
        rawLogitsPerSegment.push(await session.runSingleSegment(segment.values, expectedShape));
      } catch (error) {
        if (error instanceof VoiceInferenceError) throw error;
        throw new InferenceExecutionError(
          `ONNX inference failed on segment ${segment.segmentIndex}: ${
            error instanceof Error ? error.message : String(error)
          }`,
        );
      }
    }

    return interpretAasistLogits({
      segments: batch.segments,
      rawLogitsPerSegment,
      modelMetadata: this.modelMetadata,
      inferenceLatencyMs: Date.now() - startMs,
    });
  }

  release(): void {
    const toClose = this.cachedSession;
    this.cachedSession = null;
    this.initPromise = null;
    if (toClose) {
      try {
        toClose.close();
      } catch {
        // Ignore close cleanup errors
      }
    }
    this.readiness = 'not_loaded';
  }

  private async ensureSessionLoaded(): Promise<OnnxSessionRunner> {
    if (this.cachedSession) return this.cachedSession;
    if (this.initPromise) return this.initPromise;

    this.readiness = 'loading';
    this.initPromise = (async () => {
      try {
        const session = await this.sessionFactory.createSession(this.modelMetadata.assetPath);
        this.cachedSession = session;
        this.readiness = 'ready';
        return session;
      } catch (error) {
        if (error instanceof ModelAssetMissingError) {
          this.readiness = 'asset_missing';
          throw error;
        }
        if (error instanceof UnsupportedInferenceDeviceError) {
          this.readiness = 'unsupported_device';
          throw error;
        }
        if (error instanceof ModelInitializationError) {
          this.readiness = 'initialization_failed';
          throw error;
        }
        this.readiness = 'initialization_failed';
        throw new ModelInitializationError(
          error instanceof Error ? error.message : 'Failed to initialize anti-spoofing model.',
        );
      } finally {
        this.initPromise = null;
      }
    })();

    return this.initPromise;
  }
}

/**
 * Default preview factory: honestly reports ModelAssetMissingError until a real exported
 * `aasist.onnx` artifact from official clovaai/aasist weights is bundled.
 */
export const unbundledAssetSessionFactory: OnnxSessionFactory = {
  createSession: (assetPath: string) => {
    throw new ModelAssetMissingError(assetPath);
  },
};

export function createDefaultAasistInferenceEngine(
  inputSpec: AntiSpoofingModelInputSpec = DOCUMENTED_MODEL_PROFILES.aasist,
): AasistInferenceEngine {
  const metadata: InferenceModelMetadata =
    inputSpec.modelId === DOCUMENTED_MODEL_PROFILES.aasist.modelId
      ? AASIST_MODEL_METADATA
      : {
          ...AASIST_MODEL_METADATA,
          modelId: inputSpec.modelId,
          modelName: inputSpec.displayName,
          assetPath: `models/${inputSpec.modelId}.onnx`,
          knownLimitations:
            'Wav2Vec2-XLSR is documented as a secondary research profile; AASIST is the selected mobile deployment model.',
        };
  return new AasistInferenceEngine(unbundledAssetSessionFactory, inputSpec, metadata);
}
