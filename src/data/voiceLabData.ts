import {
  AntiSpoofingModelInputSpec,
  PreprocessedAudioSummary,
  PreparedTensorBatch,
  PreprocessingStageKey,
  runAudioPreprocessingPipeline,
} from './audioPreprocessingEngine';
import { InferenceModelMetadata, VoiceInferenceOutput } from './voiceInferenceEngine';

export type SupportedAudioFormat = 'WAV' | 'MP3' | 'M4A' | 'AAC' | 'FLAC';

export type VoiceLabStepKey = 'select' | 'preview' | 'analyze' | 'result';

export const VOICE_LAB_STEPS: { key: VoiceLabStepKey; number: number; label: string }[] = [
  { key: 'select', number: 1, label: 'Select' },
  { key: 'preview', number: 2, label: 'Preview' },
  { key: 'analyze', number: 3, label: 'Analyze' },
  { key: 'result', number: 4, label: 'Result' },
];

export const AUDIO_VALIDATION_LIMITS = {
  maxFileSizeBytes: 25 * 1024 * 1024, // 25 MB
  maxDurationMs: 10 * 60 * 1000, // 10 minutes
  minDurationMs: 500, // 0.5 seconds
  maxDecodedPcmBytes: 4 * 1024 * 1024, // 4 MB bounded PCM buffer
} as const;

export const SUPPORTED_AUDIO_ACCEPT =
  '.wav,.mp3,.m4a,.aac,.flac,audio/wav,audio/x-wav,audio/mpeg,audio/mp4,audio/x-m4a,audio/aac,audio/flac,audio/x-flac';

export interface ImportedAudioMeta {
  displayName: string;
  format: SupportedAudioFormat;
  mimeType: string | null;
  durationMs: number | null;
  sizeBytes: number | null;
  sampleRateHz: number | null;
  channelCount: number | null;
  hasMissingMetadata: boolean;
  objectUrl: string | null;
  sourceFile: File | null;
}

export interface AudioValidationError {
  code:
    | 'unsupported_format'
    | 'empty_file'
    | 'file_too_large'
    | 'recording_too_long'
    | 'recording_too_short'
    | 'corrupted_or_unreadable';
  title: string;
  message: string;
}

export type VoiceLabStage =
  | { kind: 'idle' }
  | { kind: 'importing' }
  | { kind: 'preprocessing'; stage: PreprocessingStageKey }
  | { kind: 'running_inference' }
  | { kind: 'completed'; summary: PreprocessedAudioSummary; output: VoiceInferenceOutput }
  | {
      kind: 'model_asset_required';
      summary: PreprocessedAudioSummary;
      metadata: InferenceModelMetadata;
      explanation: string;
    }
  | { kind: 'failed'; title: string; message: string };

export type VoiceLabQaScenario =
  | 'valid_wav_sample'
  | 'stereo_48k_long_sample'
  | 'missing_metadata'
  | 'unsupported_format'
  | 'empty_file'
  | 'file_too_large'
  | 'recording_too_long'
  | 'corrupted_file'
  | 'user_cancelled';

export function formatDurationMs(durationMs: number | null | undefined): string {
  if (durationMs == null || !Number.isFinite(durationMs) || durationMs < 0) {
    return 'Unavailable';
  }
  const totalSeconds = Math.max(0, Math.floor(durationMs / 1000));
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
}

export function formatFileSizeBytes(bytes: number | null | undefined): string {
  if (bytes == null || !Number.isFinite(bytes) || bytes < 0) {
    return 'Unavailable';
  }
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  const mb = kb / 1024;
  return `${mb.toFixed(2)} MB`;
}

export function detectSupportedAudioFormat(
  mimeType: string | null | undefined,
  fileName: string | null | undefined,
): SupportedAudioFormat | null {
  const mime = (mimeType ?? '').toLowerCase().trim();
  if (mime === 'audio/wav' || mime === 'audio/x-wav' || mime === 'audio/vnd.wave') return 'WAV';
  if (mime === 'audio/mpeg' || mime === 'audio/mp3') return 'MP3';
  if (mime === 'audio/mp4' || mime === 'audio/x-m4a' || mime === 'audio/m4a') return 'M4A';
  if (mime === 'audio/aac' || mime === 'audio/aac-adts' || mime === 'audio/x-aac') return 'AAC';
  if (mime === 'audio/flac' || mime === 'audio/x-flac') return 'FLAC';

  const ext = (fileName ?? '').split('.').pop()?.toLowerCase().trim() ?? '';
  if (ext === 'wav') return 'WAV';
  if (ext === 'mp3') return 'MP3';
  if (ext === 'm4a') return 'M4A';
  if (ext === 'aac') return 'AAC';
  if (ext === 'flac') return 'FLAC';
  return null;
}

export async function validateAndInspectBrowserFile(
  file: File,
): Promise<{ ok: true; audio: ImportedAudioMeta } | { ok: false; error: AudioValidationError }> {
  const format = detectSupportedAudioFormat(file.type, file.name);
  if (!format) {
    const extLabel = file.type || file.name.split('.').pop() || 'unknown format';
    return {
      ok: false,
      error: {
        code: 'unsupported_format',
        title: 'Unsupported Audio Format',
        message: `This file (${extLabel}) cannot be processed. Choose a WAV, MP3, M4A, AAC, or FLAC audio file.`,
      },
    };
  }

  if (file.size <= 0) {
    return {
      ok: false,
      error: {
        code: 'empty_file',
        title: 'Empty Audio File',
        message: 'The selected file contains no audio data (0 bytes). Choose another recording.',
      },
    };
  }

  if (file.size > AUDIO_VALIDATION_LIMITS.maxFileSizeBytes) {
    return {
      ok: false,
      error: {
        code: 'file_too_large',
        title: 'File Exceeds Size Limit',
        message: `This file is ${formatFileSizeBytes(file.size)}, which exceeds the 25.0 MB limit. Trim or compress the clip and try again.`,
      },
    };
  }

  let durationMs: number | null = null;
  let sampleRateHz: number | null = null;
  let channelCount: number | null = null;

  try {
    const buffer = await file.arrayBuffer();
    if (buffer.byteLength === 0) {
      return {
        ok: false,
        error: {
          code: 'empty_file',
          title: 'Empty Audio File',
          message: 'The selected file contains no audio data (0 bytes). Choose another recording.',
        },
      };
    }
    const AudioCtx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (AudioCtx) {
      const ctx = new AudioCtx();
      try {
        const decoded = await ctx.decodeAudioData(buffer.slice(0));
        durationMs = Math.round(decoded.duration * 1000);
        sampleRateHz = decoded.sampleRate;
        channelCount = decoded.numberOfChannels;
      } finally {
        await ctx.close().catch(() => {});
      }
    }
  } catch {
    return {
      ok: false,
      error: {
        code: 'corrupted_or_unreadable',
        title: 'Unreadable or Corrupted Audio',
        message:
          'This audio file could not be decoded. It may be corrupted, encrypted, or use an unsupported codec.',
      },
    };
  }

  if (durationMs != null && durationMs < AUDIO_VALIDATION_LIMITS.minDurationMs) {
    return {
      ok: false,
      error: {
        code: 'recording_too_short',
        title: 'Recording Too Short',
        message:
          'This clip is under half a second long. Choose a recording with at least a short spoken phrase.',
      },
    };
  }

  if (durationMs != null && durationMs > AUDIO_VALIDATION_LIMITS.maxDurationMs) {
    return {
      ok: false,
      error: {
        code: 'recording_too_long',
        title: 'Recording Too Long',
        message:
          'This recording is longer than 10 minutes. Choose a shorter clip for voice verification.',
      },
    };
  }

  const displayName = file.name?.trim() || 'Imported Audio Clip';
  const hasMissingMetadata =
    !file.name?.trim() || durationMs == null || sampleRateHz == null || channelCount == null;

  return {
    ok: true,
    audio: {
      displayName,
      format,
      mimeType: file.type || null,
      durationMs,
      sizeBytes: file.size,
      sampleRateHz,
      channelCount,
      hasMissingMetadata,
      objectUrl: URL.createObjectURL(file),
      sourceFile: file,
    },
  };
}

/**
 * Decodes browser File via Web Audio API into interleaved temporary PCM and executes the full
 * Phase 08 AudioPreprocessingEngine (channel downmix, resampling, model normalization,
 * segmentation, tensor shape validation, and deterministic buffer release).
 */
export async function preprocessBrowserAudioForModel(params: {
  audio: ImportedAudioMeta;
  modelSpec: AntiSpoofingModelInputSpec;
  signal: AbortSignal;
  onStageChanged: (stage: PreprocessingStageKey) => void;
}): Promise<PreparedTensorBatch> {
  const { audio, modelSpec, signal, onStageChanged } = params;
  if (!audio.sourceFile) {
    throw new Error('The selected audio file could not be reopened. Choose the clip again.');
  }

  onStageChanged('reading_audio');
  const rawBuffer = await audio.sourceFile.arrayBuffer();
  if (signal.aborted) {
    const { PreprocessingCancelledError } = await import('./audioPreprocessingEngine');
    throw new PreprocessingCancelledError();
  }

  const AudioCtx =
    window.AudioContext ||
    (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
  if (!AudioCtx) {
    throw new Error('Browser Web Audio decoding is unavailable in this environment.');
  }

  onStageChanged('decoding_audio');
  const ctx = new AudioCtx();
  let interleaved: Float32Array | null = null;

  try {
    const decoded = await ctx.decodeAudioData(rawBuffer.slice(0));
    const channels = decoded.numberOfChannels;
    const frames = decoded.length;
    interleaved = new Float32Array(frames * channels);
    for (let ch = 0; ch < channels; ch += 1) {
      const channelData = decoded.getChannelData(ch);
      for (let f = 0; f < frames; f += 1) {
        interleaved[f * channels + ch] = channelData[f];
      }
    }

    return await runAudioPreprocessingPipeline({
      displayName: audio.displayName,
      sourceSampleRateHz: decoded.sampleRate,
      sourceChannels: channels,
      interleavedPcm: interleaved,
      modelSpec,
      signal,
      onStageChanged,
      stageDelayMs: 180,
    });
  } finally {
    interleaved?.fill(0);
    await ctx.close().catch(() => {});
  }
}

/**
 * Synthesizes a genuine PCM16 WAV File in memory for QA testing of playback,
 * stereo-to-mono downmixing, resampling, and multi-segment tensor generation.
 */
export function createPlayableQaWavFile(
  fileName = 'voice_check_sample.wav',
  options?: { sampleRateHz?: number; channels?: 1 | 2; durationSeconds?: number },
): File {
  const sampleRate = options?.sampleRateHz ?? 16000;
  const durationSeconds = options?.durationSeconds ?? 3;
  const numChannels = options?.channels ?? 1;
  const bitsPerSample = 16;
  const numSamples = sampleRate * durationSeconds;
  const dataSize = numSamples * numChannels * (bitsPerSample / 8);
  const buffer = new ArrayBuffer(44 + dataSize);
  const view = new DataView(buffer);

  const writeStr = (offset: number, value: string) => {
    for (let i = 0; i < value.length; i += 1) {
      view.setUint8(offset + i, value.charCodeAt(i));
    }
  };

  writeStr(0, 'RIFF');
  view.setUint32(4, 36 + dataSize, true);
  writeStr(8, 'WAVE');
  writeStr(12, 'fmt ');
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, numChannels, true);
  view.setUint32(24, sampleRate, true);
  view.setUint32(28, sampleRate * numChannels * (bitsPerSample / 8), true);
  view.setUint16(32, numChannels * (bitsPerSample / 8), true);
  view.setUint16(34, bitsPerSample, true);
  writeStr(36, 'data');
  view.setUint32(40, dataSize, true);

  for (let i = 0; i < numSamples; i += 1) {
    const t = i / sampleRate;
    const envelope = Math.min(1, t * 8) * Math.min(1, (durationSeconds - t) * 8);
    const cadence = 0.55 + 0.45 * Math.sin(2 * Math.PI * 2.5 * t);
    const wave =
      0.5 * Math.sin(2 * Math.PI * 220 * t) +
      0.3 * Math.sin(2 * Math.PI * 440 * t) +
      0.15 * Math.sin(2 * Math.PI * 660 * t);
    const sample = Math.max(-1, Math.min(1, wave * envelope * cadence * 0.28));
    const pcm16 = Math.round(sample * 32767);
    for (let ch = 0; ch < numChannels; ch += 1) {
      view.setInt16(44 + (i * numChannels + ch) * 2, pcm16, true);
    }
  }

  return new File([buffer], fileName, { type: 'audio/wav' });
}
