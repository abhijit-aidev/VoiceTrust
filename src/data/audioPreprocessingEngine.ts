export type WaveformNormalizationMode =
  | 'PCM16_UNIT_RANGE'
  | 'PEAK_NORMALIZE'
  | 'ZERO_MEAN_UNIT_VARIANCE';

export type SegmentPaddingStrategy = 'REPEAT_PAD' | 'ZERO_PAD';
export type AudioTensorLayout = 'BATCH_SAMPLES' | 'BATCH_CHANNELS_SAMPLES';

export interface AntiSpoofingModelInputSpec {
  modelId: string;
  displayName: string;
  documentationSource: string;
  requiredSampleRateHz: number;
  requiredChannels: 1 | 2;
  normalizationMode: WaveformNormalizationMode;
  segmentSampleCount: number;
  segmentHopSampleCount: number;
  paddingStrategy: SegmentPaddingStrategy;
  tensorLayout: AudioTensorLayout;
  maxSegments: number;
}

export const DOCUMENTED_MODEL_PROFILES: Record<'aasist' | 'wav2vec2_xlsr', AntiSpoofingModelInputSpec> = {
  aasist: {
    modelId: 'aasist-la-16k',
    displayName: 'AASIST (ASVspoof LA · 16 kHz)',
    documentationSource: 'Jung et al., ICASSP 2022 (clovaai/aasist)',
    requiredSampleRateHz: 16000,
    requiredChannels: 1,
    normalizationMode: 'PCM16_UNIT_RANGE',
    segmentSampleCount: 64600,
    segmentHopSampleCount: 32300,
    paddingStrategy: 'REPEAT_PAD',
    tensorLayout: 'BATCH_SAMPLES',
    maxSegments: 30,
  },
  wav2vec2_xlsr: {
    modelId: 'wav2vec2-xlsr-spoof-16k',
    displayName: 'Wav2Vec2-XLSR Spoof (16 kHz)',
    documentationSource: 'Tak et al., Odyssey 2022 / HuggingFace Wav2Vec2FeatureExtractor',
    requiredSampleRateHz: 16000,
    requiredChannels: 1,
    normalizationMode: 'ZERO_MEAN_UNIT_VARIANCE',
    segmentSampleCount: 64000,
    segmentHopSampleCount: 32000,
    paddingStrategy: 'ZERO_PAD',
    tensorLayout: 'BATCH_SAMPLES',
    maxSegments: 30,
  },
};

export type PreprocessingStageKey =
  | 'reading_audio'
  | 'decoding_audio'
  | 'preparing_audio'
  | 'validating_tensors'
  | 'ready_for_analysis';

export const PREPROCESSING_STAGES: {
  key: PreprocessingStageKey;
  stepNumber: number;
  userLabel: string;
  detailLabel: string;
}[] = [
  {
    key: 'reading_audio',
    stepNumber: 1,
    userLabel: 'Reading audio',
    detailLabel: 'Validating file readability, container format, and duration guardrails.',
  },
  {
    key: 'decoding_audio',
    stepNumber: 2,
    userLabel: 'Decoding audio',
    detailLabel: 'Streaming compressed audio into bounded on-device PCM frames.',
  },
  {
    key: 'preparing_audio',
    stepNumber: 3,
    userLabel: 'Preparing audio',
    detailLabel: 'Converting channels, resampling, normalizing, and segmenting for the model.',
  },
  {
    key: 'validating_tensors',
    stepNumber: 4,
    userLabel: 'Validating tensors',
    detailLabel: 'Verifying tensor shape, sample counts, and finite numerical integrity.',
  },
  {
    key: 'ready_for_analysis',
    stepNumber: 5,
    userLabel: 'Ready for analysis',
    detailLabel: 'Temporary model tensors verified and handed to the voice inference engine.',
  },
];

export interface AudioTensorSegment {
  segmentIndex: number;
  startTimeMs: number;
  endTimeMs: number;
  shape: number[];
  values: Float32Array;
  wasPadded: boolean;
  release: () => void;
}

export interface PreprocessedAudioSummary {
  sourceDisplayName: string;
  sourceSampleRateHz: number;
  sourceChannels: number;
  targetModelId: string;
  targetModelName: string;
  targetSampleRateHz: number;
  targetChannels: number;
  normalizationLabel: WaveformNormalizationMode;
  segmentCount: number;
  tensorShapeDescription: string;
  samplesPerSegment: number;
  totalProcessedDurationMs: number;
  wasTruncatedBySegmentCap: boolean;
  temporaryBuffersReleased: boolean;
}

export interface PreparedTensorBatch {
  modelSpec: AntiSpoofingModelInputSpec;
  segments: AudioTensorSegment[];
  summary: PreprocessedAudioSummary;
  isReleased: () => boolean;
  release: () => void;
  summaryAfterRelease: () => PreprocessedAudioSummary;
}

export class PreprocessingCancelledError extends Error {
  constructor(message = 'Audio preparation cancelled by user.') {
    super(message);
    this.name = 'PreprocessingCancelledError';
  }
}

export function getExpectedSegmentShape(spec: AntiSpoofingModelInputSpec): number[] {
  return spec.tensorLayout === 'BATCH_CHANNELS_SAMPLES'
    ? [1, spec.requiredChannels, spec.segmentSampleCount]
    : [1, spec.segmentSampleCount];
}

export function formatTensorShape(shape: number[]): string {
  return `[${shape.join(', ')}]`;
}

export function getExpectedElementsPerSegment(spec: AntiSpoofingModelInputSpec): number {
  return getExpectedSegmentShape(spec).reduce((acc, dim) => acc * dim, 1);
}

/**
 * Decodes little-endian 16-bit PCM WAV bytes directly (used in deterministic Node unit tests
 * and fallback verification without browser Web Audio dependencies).
 */
export function decodePcm16WavBuffer(arrayBuffer: ArrayBuffer): {
  sampleRateHz: number;
  channelCount: number;
  interleaved: Float32Array;
} {
  if (arrayBuffer.byteLength < 44) {
    throw new Error('WAV buffer is too small to contain a valid RIFF header.');
  }
  const view = new DataView(arrayBuffer);
  const riff = String.fromCharCode(
    view.getUint8(0),
    view.getUint8(1),
    view.getUint8(2),
    view.getUint8(3),
  );
  const wave = String.fromCharCode(
    view.getUint8(8),
    view.getUint8(9),
    view.getUint8(10),
    view.getUint8(11),
  );
  if (riff !== 'RIFF' || wave !== 'WAVE') {
    throw new Error('Invalid RIFF/WAVE header.');
  }

  const audioFormat = view.getUint16(20, true);
  if (audioFormat !== 1) {
    throw new Error(`Unsupported WAV format code ${audioFormat}; expected PCM (1).`);
  }
  const channelCount = view.getUint16(22, true);
  const sampleRateHz = view.getUint32(24, true);
  const bitsPerSample = view.getUint16(34, true);
  if (bitsPerSample !== 16) {
    throw new Error(`Unsupported WAV bit depth ${bitsPerSample}; expected 16-bit PCM.`);
  }
  if (channelCount < 1 || sampleRateHz <= 0) {
    throw new Error('Invalid WAV channel count or sample rate.');
  }

  // Locate 'data' chunk robustly
  let offset = 12;
  let dataOffset = -1;
  let dataSize = 0;
  while (offset + 8 <= arrayBuffer.byteLength) {
    const chunkId = String.fromCharCode(
      view.getUint8(offset),
      view.getUint8(offset + 1),
      view.getUint8(offset + 2),
      view.getUint8(offset + 3),
    );
    const chunkSize = view.getUint32(offset + 4, true);
    if (chunkId === 'data') {
      dataOffset = offset + 8;
      dataSize = Math.min(chunkSize, arrayBuffer.byteLength - dataOffset);
      break;
    }
    offset += 8 + chunkSize + (chunkSize % 2);
  }

  if (dataOffset < 0 || dataSize <= 0) {
    throw new Error('WAV file does not contain a readable audio data chunk.');
  }

  const sampleCount = Math.floor(dataSize / 2);
  const interleaved = new Float32Array(sampleCount);
  for (let i = 0; i < sampleCount; i += 1) {
    const sample16 = view.getInt16(dataOffset + i * 2, true);
    interleaved[i] = Math.max(-1, Math.min(1, sample16 / 32768));
  }

  return { sampleRateHz, channelCount, interleaved };
}

export function convertChannels(
  interleaved: Float32Array,
  sourceChannels: number,
  targetChannels: 1 | 2,
): Float32Array {
  if (sourceChannels < 1) {
    throw new Error('sourceChannels must be >= 1');
  }
  const frames = Math.floor(interleaved.length / sourceChannels);
  if (frames <= 0) return new Float32Array(0);

  if (sourceChannels === targetChannels) {
    return interleaved.slice(0, frames * sourceChannels);
  }

  if (targetChannels === 1) {
    const mono = new Float32Array(frames);
    const inv = 1 / sourceChannels;
    for (let f = 0; f < frames; f += 1) {
      let sum = 0;
      const base = f * sourceChannels;
      for (let ch = 0; ch < sourceChannels; ch += 1) {
        sum += interleaved[base + ch];
      }
      mono[f] = sum * inv;
    }
    return mono;
  }

  // targetChannels === 2
  const stereo = new Float32Array(frames * 2);
  if (sourceChannels === 1) {
    for (let f = 0; f < frames; f += 1) {
      const s = interleaved[f];
      stereo[f * 2] = s;
      stereo[f * 2 + 1] = s;
    }
  } else {
    for (let f = 0; f < frames; f += 1) {
      const base = f * sourceChannels;
      stereo[f * 2] = interleaved[base];
      stereo[f * 2 + 1] = interleaved[base + 1];
    }
  }
  return stereo;
}

const SINC_HALF_WIDTH = 8;

export function resampleMono(
  input: Float32Array,
  sourceRateHz: number,
  targetRateHz: number,
): Float32Array {
  if (sourceRateHz <= 0 || targetRateHz <= 0) {
    throw new Error(`Invalid sample rates: ${sourceRateHz} -> ${targetRateHz}`);
  }
  if (input.length === 0) return new Float32Array(0);
  if (sourceRateHz === targetRateHz) return input.slice();

  const ratio = sourceRateHz / targetRateHz;
  const outputLength = Math.max(1, Math.round(input.length / ratio));
  const output = new Float32Array(outputLength);

  if (targetRateHz < sourceRateHz) {
    const cutoff = targetRateHz / sourceRateHz;
    const halfWindow = Math.max(SINC_HALF_WIDTH, Math.round(SINC_HALF_WIDTH / cutoff));

    for (let outIdx = 0; outIdx < outputLength; outIdx += 1) {
      const center = outIdx * ratio;
      const start = Math.max(0, Math.floor(center) - halfWindow);
      const end = Math.min(input.length - 1, Math.floor(center) + halfWindow);
      let accum = 0;
      let weightSum = 0;

      for (let srcIdx = start; srcIdx <= end; srcIdx += 1) {
        const delta = srcIdx - center;
        const normPos = Math.max(-1, Math.min(1, delta / halfWindow));
        const hann = 0.5 * (1 + Math.cos(Math.PI * normPos));
        const x = Math.PI * cutoff * delta;
        const sinc = Math.abs(x) < 1e-8 ? 1 : Math.sin(x) / x;
        const weight = sinc * hann;
        accum += input[srcIdx] * weight;
        weightSum += weight;
      }

      output[outIdx] =
        Math.abs(weightSum) > 1e-12 ? Math.max(-1, Math.min(1, accum / weightSum)) : 0;
    }
  } else {
    for (let outIdx = 0; outIdx < outputLength; outIdx += 1) {
      const pos = outIdx * ratio;
      const i0 = Math.min(input.length - 1, Math.max(0, Math.floor(pos)));
      const i1 = Math.min(input.length - 1, i0 + 1);
      const frac = pos - i0;
      output[outIdx] = input[i0] + (input[i1] - input[i0]) * frac;
    }
  }

  return output;
}

const NORM_EPSILON = 1e-7;

export function applyNormalization(
  samples: Float32Array,
  mode: WaveformNormalizationMode,
): Float32Array {
  if (samples.length === 0) return new Float32Array(0);
  const out = new Float32Array(samples.length);

  if (mode === 'PCM16_UNIT_RANGE') {
    for (let i = 0; i < samples.length; i += 1) {
      out[i] = Math.max(-1, Math.min(1, samples[i]));
    }
    return out;
  }

  if (mode === 'PEAK_NORMALIZE') {
    let peak = 0;
    for (let i = 0; i < samples.length; i += 1) {
      const a = Math.abs(samples[i]);
      if (a > peak) peak = a;
    }
    if (peak <= NORM_EPSILON) return out;
    const scale = 1 / peak;
    for (let i = 0; i < samples.length; i += 1) {
      out[i] = Math.max(-1, Math.min(1, samples[i] * scale));
    }
    return out;
  }

  // ZERO_MEAN_UNIT_VARIANCE
  let sum = 0;
  for (let i = 0; i < samples.length; i += 1) sum += samples[i];
  const mean = sum / samples.length;

  let varSum = 0;
  for (let i = 0; i < samples.length; i += 1) {
    const diff = samples[i] - mean;
    varSum += diff * diff;
  }
  const std = Math.sqrt(varSum / samples.length + NORM_EPSILON);
  for (let i = 0; i < samples.length; i += 1) {
    out[i] = (samples[i] - mean) / std;
  }
  return out;
}

export function padSegment(
  source: Float32Array,
  targetLength: number,
  strategy: SegmentPaddingStrategy,
): Float32Array {
  if (source.length >= targetLength) return source.slice(0, targetLength);
  const out = new Float32Array(targetLength);
  if (source.length === 0) return out;

  if (strategy === 'ZERO_PAD') {
    out.set(source, 0);
    return out;
  }

  // REPEAT_PAD
  let written = 0;
  while (written < targetLength) {
    const copyLen = Math.min(source.length, targetLength - written);
    out.set(source.subarray(0, copyLen), written);
    written += copyLen;
  }
  return out;
}

export function segmentWaveform(
  samples: Float32Array,
  spec: AntiSpoofingModelInputSpec,
): { segments: AudioTensorSegment[]; wasTruncated: boolean } {
  const windowElements = getExpectedElementsPerSegment(spec);
  const hopElements = spec.segmentHopSampleCount * spec.requiredChannels;
  const shape = getExpectedSegmentShape(spec);
  if (samples.length === 0) return { segments: [], wasTruncated: false };

  const totalFrames = Math.floor(samples.length / spec.requiredChannels);
  const segments: AudioTensorSegment[] = [];
  let wasTruncated = false;

  const makeSegment = (
    index: number,
    startTimeMs: number,
    endTimeMs: number,
    values: Float32Array,
    wasPadded: boolean,
  ): AudioTensorSegment => ({
    segmentIndex: index,
    startTimeMs,
    endTimeMs,
    shape: [...shape],
    values,
    wasPadded,
    release: () => {
      values.fill(0);
    },
  });

  if (samples.length <= windowElements) {
    const padded = padSegment(samples, windowElements, spec.paddingStrategy);
    const normalized = applyNormalization(padded, spec.normalizationMode);
    padded.fill(0);
    const endMs = Math.max(1, Math.round((totalFrames * 1000) / spec.requiredSampleRateHz));
    segments.push(makeSegment(0, 0, endMs, normalized, samples.length < windowElements));
    return { segments, wasTruncated: false };
  }

  let offset = 0;
  let index = 0;
  while (offset < samples.length) {
    if (index >= spec.maxSegments) {
      wasTruncated = true;
      break;
    }
    const remaining = samples.length - offset;
    const isPartial = remaining < windowElements;
    const rawWindow = isPartial
      ? padSegment(samples.subarray(offset), windowElements, spec.paddingStrategy)
      : samples.slice(offset, offset + windowElements);
    const normalized = applyNormalization(rawWindow, spec.normalizationMode);
    rawWindow.fill(0);

    const startFrame = Math.floor(offset / spec.requiredChannels);
    const endFrame = Math.min(totalFrames, startFrame + spec.segmentSampleCount);
    const startMs = Math.round((startFrame * 1000) / spec.requiredSampleRateHz);
    const endMs = Math.round((endFrame * 1000) / spec.requiredSampleRateHz);

    segments.push(makeSegment(index, startMs, endMs, normalized, isPartial));

    if (offset + windowElements >= samples.length) break;
    offset += hopElements;
    index += 1;
  }

  return { segments, wasTruncated };
}

export function validateTensorSegments(
  segments: AudioTensorSegment[],
  spec: AntiSpoofingModelInputSpec,
): string | null {
  if (segments.length === 0) {
    return 'No audio tensor segments were produced from the selected file.';
  }
  const expectedShape = getExpectedSegmentShape(spec);
  const expectedSize = getExpectedElementsPerSegment(spec);

  for (const segment of segments) {
    if (
      segment.shape.length !== expectedShape.length ||
      segment.shape.some((dim, idx) => dim !== expectedShape[idx])
    ) {
      return `Segment ${segment.segmentIndex} shape ${formatTensorShape(segment.shape)} does not match expected ${formatTensorShape(expectedShape)}.`;
    }
    if (segment.values.length !== expectedSize) {
      return `Segment ${segment.segmentIndex} sample count ${segment.values.length} does not match expected ${expectedSize}.`;
    }
    for (let i = 0; i < segment.values.length; i += 1) {
      if (!Number.isFinite(segment.values[i])) {
        return `Segment ${segment.segmentIndex} contains non-finite numerical values (NaN/Infinity).`;
      }
    }
  }
  return null;
}

export interface PreprocessPipelineInput {
  displayName: string;
  sourceSampleRateHz: number;
  sourceChannels: number;
  interleavedPcm: Float32Array;
  modelSpec: AntiSpoofingModelInputSpec;
  signal?: AbortSignal;
  onStageChanged?: (stage: PreprocessingStageKey) => void;
  stageDelayMs?: number;
}

async function yieldOrAbort(signal?: AbortSignal, delayMs = 0): Promise<void> {
  if (signal?.aborted) {
    throw new PreprocessingCancelledError();
  }
  if (delayMs > 0) {
    await new Promise<void>((resolve, reject) => {
      const timer = setTimeout(() => {
        signal?.removeEventListener('abort', onAbort);
        resolve();
      }, delayMs);
      const onAbort = () => {
        clearTimeout(timer);
        reject(new PreprocessingCancelledError());
      };
      signal?.addEventListener('abort', onAbort, { once: true });
    });
  }
}

export async function runAudioPreprocessingPipeline(
  input: PreprocessPipelineInput,
): Promise<PreparedTensorBatch> {
  const {
    displayName,
    sourceSampleRateHz,
    sourceChannels,
    interleavedPcm,
    modelSpec,
    signal,
    onStageChanged,
    stageDelayMs = 0,
  } = input;

  let workingMonoOrChannels: Float32Array | null = null;
  let workingResampled: Float32Array | null = null;

  try {
    onStageChanged?.('reading_audio');
    await yieldOrAbort(signal, stageDelayMs);

    if (interleavedPcm.length === 0) {
      throw new Error('No decodable audio samples were extracted from this file.');
    }

    onStageChanged?.('decoding_audio');
    await yieldOrAbort(signal, stageDelayMs);

    // Enforce bounded working window so huge inputs are never expanded unboundedly
    const maxTargetFrames =
      modelSpec.segmentSampleCount + (modelSpec.maxSegments - 1) * modelSpec.segmentHopSampleCount;
    const maxSourceFrames = Math.ceil(
      (maxTargetFrames * sourceSampleRateHz) / modelSpec.requiredSampleRateHz + sourceSampleRateHz,
    );
    const boundedSourceElements = Math.min(interleavedPcm.length, maxSourceFrames * sourceChannels);
    const truncatedByCapDuringRead = boundedSourceElements < interleavedPcm.length;

    onStageChanged?.('preparing_audio');
    await yieldOrAbort(signal, stageDelayMs);

    workingMonoOrChannels = convertChannels(
      interleavedPcm.subarray(0, boundedSourceElements),
      sourceChannels,
      modelSpec.requiredChannels,
    );

    if (modelSpec.requiredChannels === 1) {
      workingResampled = resampleMono(
        workingMonoOrChannels,
        sourceSampleRateHz,
        modelSpec.requiredSampleRateHz,
      );
    } else {
      // Interleaved stereo resample channel by channel
      const frames = Math.floor(workingMonoOrChannels.length / 2);
      const ch0 = new Float32Array(frames);
      const ch1 = new Float32Array(frames);
      for (let f = 0; f < frames; f += 1) {
        ch0[f] = workingMonoOrChannels[f * 2];
        ch1[f] = workingMonoOrChannels[f * 2 + 1];
      }
      const r0 = resampleMono(ch0, sourceSampleRateHz, modelSpec.requiredSampleRateHz);
      const r1 = resampleMono(ch1, sourceSampleRateHz, modelSpec.requiredSampleRateHz);
      workingResampled = new Float32Array(r0.length * 2);
      for (let f = 0; f < r0.length; f += 1) {
        workingResampled[f * 2] = r0[f];
        workingResampled[f * 2 + 1] = r1[f];
      }
      ch0.fill(0);
      ch1.fill(0);
      r0.fill(0);
      r1.fill(0);
    }

    const totalTargetFrames = Math.floor(workingResampled.length / modelSpec.requiredChannels);
    const processedDurationMs = Math.round(
      (totalTargetFrames * 1000) / modelSpec.requiredSampleRateHz,
    );

    if (processedDurationMs < 500) {
      throw new Error('This clip is under half a second long after decoding.');
    }

    const { segments, wasTruncated } = segmentWaveform(workingResampled, modelSpec);

    onStageChanged?.('validating_tensors');
    await yieldOrAbort(signal, stageDelayMs);

    const validationError = validateTensorSegments(segments, modelSpec);
    if (validationError) {
      segments.forEach((s) => s.release());
      throw new Error(validationError);
    }

    onStageChanged?.('ready_for_analysis');
    await yieldOrAbort(signal, stageDelayMs);

    let released = false;
    const summary: PreprocessedAudioSummary = {
      sourceDisplayName: displayName,
      sourceSampleRateHz,
      sourceChannels,
      targetModelId: modelSpec.modelId,
      targetModelName: modelSpec.displayName,
      targetSampleRateHz: modelSpec.requiredSampleRateHz,
      targetChannels: modelSpec.requiredChannels,
      normalizationLabel: modelSpec.normalizationMode,
      segmentCount: segments.length,
      tensorShapeDescription: formatTensorShape(getExpectedSegmentShape(modelSpec)),
      samplesPerSegment: modelSpec.segmentSampleCount,
      totalProcessedDurationMs: processedDurationMs,
      wasTruncatedBySegmentCap: truncatedByCapDuringRead || wasTruncated,
      temporaryBuffersReleased: false,
    };

    const release = () => {
      if (released) return;
      released = true;
      segments.forEach((s) => s.release());
    };

    return {
      modelSpec,
      segments,
      summary,
      isReleased: () => released,
      release,
      summaryAfterRelease: () => ({ ...summary, temporaryBuffersReleased: true }),
    };
  } finally {
    // Always zero temporary intermediate buffers on completion, error, or cancellation
    workingMonoOrChannels?.fill(0);
    workingResampled?.fill(0);
  }
}
