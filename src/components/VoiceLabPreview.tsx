import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  AudioLines,
  ChevronDown,
  ChevronUp,
  FileAudio,
  History,
  Info,
  Lock,
  Pause,
  Play,
  Shield,
  X,
  XCircle,
} from 'lucide-react';
import {
  AntiSpoofingModelInputSpec,
  DOCUMENTED_MODEL_PROFILES,
  PREPROCESSING_STAGES,
  PreprocessingCancelledError,
} from '../data/audioPreprocessingEngine';
import {
  ModelAssetMissingError,
  VoiceInferenceError,
} from '../data/voiceInferenceEngine';
import { createWebAasistInferenceEngine } from '../data/onnxWebSessionFactory';
import {
  AudioValidationError,
  createPlayableQaWavFile,
  formatDurationMs,
  formatFileSizeBytes,
  ImportedAudioMeta,
  preprocessBrowserAudioForModel,
  SUPPORTED_AUDIO_ACCEPT,
  validateAndInspectBrowserFile,
  VOICE_LAB_STEPS,
  VoiceLabQaScenario,
  VoiceLabStage,
  VoiceLabStepKey,
} from '../data/voiceLabData';
import { SignalCore, ThreatMeter, VoicePulse, VoicePulseMode } from './SignalIdentityElements';
import {
  SignalButton,
  SignalCard,
  SignalKeyValueRow,
  SignalSectionHeader,
  SignalStateView,
} from './SignalPrimitives';

import { VoiceAnalysisRecord } from '../data/homeData';
import { buildExplainableRecord, buildFailedRecord } from '../data/riskAssessmentEngine';

export interface VoiceLabQaTrigger {
  scenario: VoiceLabQaScenario;
  nonce: number;
}

interface VoiceLabPreviewProps {
  modelSpec?: AntiSpoofingModelInputSpec;
  qaTrigger?: VoiceLabQaTrigger | null;
  onRecordSaved?: (record: VoiceAnalysisRecord) => void;
  onOpenAnalysisResult?: (recordId: string) => void;
  onOpenHistory?: () => void;
}

export function VoiceLabPreview({
  modelSpec = DOCUMENTED_MODEL_PROFILES.aasist,
  qaTrigger,
  onRecordSaved,
  onOpenAnalysisResult,
  onOpenHistory,
}: VoiceLabPreviewProps) {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const audioElRef = useRef<HTMLAudioElement | null>(null);
  const activeAbortRef = useRef<AbortController | null>(null);

  const [selectedAudio, setSelectedAudio] = useState<ImportedAudioMeta | null>(null);
  const [validationError, setValidationError] = useState<AudioValidationError | null>(null);
  const [statusNotice, setStatusNotice] = useState<string | null>(null);
  const [stage, setStage] = useState<VoiceLabStage>({ kind: 'idle' });
  const [lastSavedRecordId, setLastSavedRecordId] = useState<string | null>(null);
  const [showTechnicalDetails, setShowTechnicalDetails] = useState(false);

  const inferenceEngine = useMemo(
    () => createWebAasistInferenceEngine(modelSpec),
    [modelSpec],
  );

  useEffect(() => {
    return () => {
      inferenceEngine.release();
    };
  }, [inferenceEngine]);

  // Playback state
  const [isPlaying, setIsPlaying] = useState(false);
  const [playbackPosMs, setPlaybackPosMs] = useState(0);
  const [playbackDurationMs, setPlaybackDurationMs] = useState(0);
  const [playbackError, setPlaybackError] = useState<string | null>(null);

  const isBusy =
    stage.kind === 'importing' ||
    stage.kind === 'preprocessing' ||
    stage.kind === 'running_inference';

  const currentStepKey: VoiceLabStepKey =
    stage.kind === 'model_asset_required' || stage.kind === 'completed'
      ? 'result'
      : stage.kind === 'preprocessing' || stage.kind === 'running_inference'
        ? 'analyze'
        : selectedAudio != null
          ? 'preview'
          : 'select';

  const currentStepNumber =
    VOICE_LAB_STEPS.find((step) => step.key === currentStepKey)?.number ?? 1;

  // Cleanup object URLs and active preprocessing jobs on unmount
  useEffect(() => {
    return () => {
      activeAbortRef.current?.abort();
      if (selectedAudio?.objectUrl) {
        URL.revokeObjectURL(selectedAudio.objectUrl);
      }
    };
  }, [selectedAudio]);

  useEffect(() => {
    const input = fileInputRef.current;
    if (!input) return;
    const handleCancel = () => {
      setStatusNotice(
        selectedAudio == null
          ? 'Audio selection cancelled. Tap Choose Audio whenever you are ready.'
          : 'Selection cancelled. Your current audio clip remains loaded.',
      );
    };
    input.addEventListener('cancel', handleCancel);
    return () => input.removeEventListener('cancel', handleCancel);
  }, [selectedAudio]);

  const stopPlayback = () => {
    const el = audioElRef.current;
    if (el) {
      el.pause();
      el.currentTime = 0;
    }
    setIsPlaying(false);
    setPlaybackPosMs(0);
  };

  const ingestFile = async (file: File, forceMissingMetadata = false) => {
    if (isBusy) return;
    stopPlayback();
    setValidationError(null);
    setStatusNotice(null);
    setPlaybackError(null);
    setStage({ kind: 'importing' });

    const result = await validateAndInspectBrowserFile(file);
    if (!result.ok) {
      setSelectedAudio(null);
      setValidationError(result.error);
      setStage({ kind: 'idle' });
      return;
    }

    const finalAudio: ImportedAudioMeta = forceMissingMetadata
      ? {
          ...result.audio,
          sizeBytes: null,
          durationMs: null,
          hasMissingMetadata: true,
        }
      : result.audio;

    setSelectedAudio(finalAudio);
    setPlaybackDurationMs(finalAudio.durationMs ?? 0);
    setPlaybackPosMs(0);
    setStage({ kind: 'idle' });
  };

  useEffect(() => {
    if (!qaTrigger) return;
    activeAbortRef.current?.abort();
    stopPlayback();
    setPlaybackError(null);

    switch (qaTrigger.scenario) {
      case 'valid_wav_sample': {
        const wavFile = createPlayableQaWavFile('voicemail_callback_sample.wav', {
          sampleRateHz: 16000,
          channels: 1,
          durationSeconds: 3,
        });
        void ingestFile(wavFile, false);
        break;
      }
      case 'stereo_48k_long_sample': {
        const wavFile = createPlayableQaWavFile('stereo_48khz_call_clip.wav', {
          sampleRateHz: 48000,
          channels: 2,
          durationSeconds: 9,
        });
        void ingestFile(wavFile, false);
        break;
      }
      case 'missing_metadata': {
        const wavFile = createPlayableQaWavFile('unlabeled_audio_clip.wav');
        void ingestFile(wavFile, true);
        break;
      }
      case 'unsupported_format': {
        setSelectedAudio(null);
        setStatusNotice(null);
        setStage({ kind: 'idle' });
        setValidationError({
          code: 'unsupported_format',
          title: 'Unsupported Audio Format',
          message:
            'This file (application/pdf) cannot be processed. Choose a WAV, MP3, M4A, AAC, or FLAC audio file.',
        });
        break;
      }
      case 'empty_file': {
        setSelectedAudio(null);
        setStatusNotice(null);
        setStage({ kind: 'idle' });
        setValidationError({
          code: 'empty_file',
          title: 'Empty Audio File',
          message:
            'The selected file contains no audio data (0 bytes). Choose another recording.',
        });
        break;
      }
      case 'file_too_large': {
        setSelectedAudio(null);
        setStatusNotice(null);
        setStage({ kind: 'idle' });
        setValidationError({
          code: 'file_too_large',
          title: 'File Exceeds Size Limit',
          message:
            'This file is 34.8 MB, which exceeds the 25.0 MB limit. Trim or compress the clip and try again.',
        });
        break;
      }
      case 'recording_too_long': {
        setSelectedAudio(null);
        setStatusNotice(null);
        setStage({ kind: 'idle' });
        setValidationError({
          code: 'recording_too_long',
          title: 'Recording Too Long',
          message:
            'This recording is longer than 10 minutes. Choose a shorter clip for voice verification.',
        });
        break;
      }
      case 'corrupted_file': {
        setSelectedAudio(null);
        setStatusNotice(null);
        setStage({ kind: 'idle' });
        setValidationError({
          code: 'corrupted_or_unreadable',
          title: 'Unreadable or Corrupted Audio',
          message:
            'This audio file could not be decoded. It may be corrupted, encrypted, or use an unsupported codec.',
        });
        break;
      }
      case 'user_cancelled': {
        setValidationError(null);
        setStage({ kind: 'idle' });
        setStatusNotice(
          selectedAudio == null
            ? 'Audio selection cancelled. Tap Choose Audio whenever you are ready.'
            : 'Selection cancelled. Your current audio clip remains loaded.',
        );
        break;
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [qaTrigger?.nonce]);

  const handleOpenPicker = () => {
    if (isBusy) return;
    if (fileInputRef.current) {
      fileInputRef.current.value = '';
      fileInputRef.current.click();
    }
  };

  const handleFileChange = (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (!file) {
      setStatusNotice(
        selectedAudio == null
          ? 'Audio selection cancelled. Tap Choose Audio whenever you are ready.'
          : 'Selection cancelled. Your current audio clip remains loaded.',
      );
      return;
    }
    void ingestFile(file, false);
  };

  const handleTogglePlayback = () => {
    if (isBusy || !selectedAudio?.objectUrl) return;
    const el = audioElRef.current;
    if (!el) return;
    if (isPlaying) {
      el.pause();
      setIsPlaying(false);
    } else {
      setPlaybackError(null);
      el.play()
        .then(() => setIsPlaying(true))
        .catch(() => {
          setIsPlaying(false);
          setPlaybackError('Preview playback could not start for this clip.');
        });
    }
  };

  const handleSeek = (event: React.ChangeEvent<HTMLInputElement>) => {
    if (isBusy) return;
    const nextMs = Number(event.target.value);
    const el = audioElRef.current;
    if (el && Number.isFinite(nextMs)) {
      el.currentTime = nextMs / 1000;
      setPlaybackPosMs(nextMs);
    }
  };

  const handleClearSelection = () => {
    if (isBusy) return;
    stopPlayback();
    setSelectedAudio(null);
    setValidationError(null);
    setStatusNotice(null);
    setPlaybackError(null);
    setStage({ kind: 'idle' });
  };

  const handleCancelProcessing = () => {
    if (!activeAbortRef.current) return;
    activeAbortRef.current.abort();
    activeAbortRef.current = null;
    setStage({ kind: 'idle' });
    setStatusNotice(
      'Audio preparation cancelled. Temporary processing buffers were cleared.',
    );
  };

  const handleAnalyzeVoice = async () => {
    if (!selectedAudio || isBusy) return;
    stopPlayback();
    setValidationError(null);
    setStatusNotice(null);
    setShowTechnicalDetails(false);

    const controller = new AbortController();
    activeAbortRef.current = controller;
    setStage({ kind: 'preprocessing', stage: 'reading_audio' });

    let tensorBatch: Awaited<ReturnType<typeof preprocessBrowserAudioForModel>> | null = null;
    try {
      tensorBatch = await preprocessBrowserAudioForModel({
        audio: selectedAudio,
        modelSpec,
        signal: controller.signal,
        onStageChanged: (nextStage) => {
          if (!controller.signal.aborted) {
            setStage({ kind: 'preprocessing', stage: nextStage });
          }
        },
      });

      if (controller.signal.aborted) {
        throw new PreprocessingCancelledError();
      }

      setStage({ kind: 'running_inference' });
      await new Promise<void>((resolve, reject) => {
        const timer = window.setTimeout(() => {
          controller.signal.removeEventListener('abort', onAbort);
          resolve();
        }, 280);
        const onAbort = () => {
          window.clearTimeout(timer);
          reject(new PreprocessingCancelledError());
        };
        controller.signal.addEventListener('abort', onAbort, { once: true });
      });

      const output = await inferenceEngine.evaluate(tensorBatch);
      const releasedSummary = tensorBatch.summaryAfterRelease();
      tensorBatch.release();

      const recordId = `vt-${Date.now()}`;
      const record = buildExplainableRecord({
        id: recordId,
        sourceLabel: selectedAudio.displayName,
        analyzedAtEpochMs: Date.now(),
        durationMs: releasedSummary.totalProcessedDurationMs,
        output,
      });
      setLastSavedRecordId(recordId);
      onRecordSaved?.(record);

      setStage({
        kind: 'completed',
        summary: releasedSummary,
        output,
      });
    } catch (error) {
      const releasedSummary = tensorBatch?.summaryAfterRelease() ?? null;
      tensorBatch?.release();

      if (error instanceof PreprocessingCancelledError || controller.signal.aborted) {
        setStage({ kind: 'idle' });
        setStatusNotice(
          'Signal Scan cancelled. Temporary audio processing buffers were cleared.',
        );
      } else if (error instanceof ModelAssetMissingError && releasedSummary) {
        setStage({
          kind: 'model_asset_required',
          summary: releasedSummary,
          metadata: inferenceEngine.modelMetadata,
          explanation: `${error.message} Audio tensors (${releasedSummary.segmentCount}x ${releasedSummary.tensorShapeDescription}) passed validation, and no synthetic-voice risk score was fabricated.`,
        });
      } else if (error instanceof VoiceInferenceError) {
        const failedRecord = buildFailedRecord({
          id: `vt-fail-${Date.now()}`,
          sourceLabel: selectedAudio.displayName,
          analyzedAtEpochMs: Date.now(),
          durationMs: selectedAudio.durationMs ?? 0,
          modelName: inferenceEngine.modelMetadata.modelName,
          modelVersion: `${inferenceEngine.modelMetadata.modelId} · v1.0`,
          failureReason: error.message,
        });
        setLastSavedRecordId(failedRecord.id);
        onRecordSaved?.(failedRecord);
        setStage({
          kind: 'failed',
          title: error.userTitle,
          message: error.message,
        });
      } else {
        const message =
          error instanceof Error
            ? error.message
            : 'VoiceTrust AI could not process this clip. Choose another recording.';
        const failedRecord = buildFailedRecord({
          id: `vt-fail-${Date.now()}`,
          sourceLabel: selectedAudio.displayName,
          analyzedAtEpochMs: Date.now(),
          durationMs: selectedAudio.durationMs ?? 0,
          modelName: inferenceEngine.modelMetadata.modelName,
          modelVersion: `${inferenceEngine.modelMetadata.modelId} · v1.0`,
          failureReason: message,
        });
        setLastSavedRecordId(failedRecord.id);
        onRecordSaved?.(failedRecord);
        setStage({
          kind: 'failed',
          title: 'Audio Analysis Failed',
          message,
        });
      }
    } finally {
      tensorBatch?.release();
      if (activeAbortRef.current === controller) {
        activeAbortRef.current = null;
      }
    }
  };

  const pulseMode: VoicePulseMode =
    stage.kind === 'preprocessing' || stage.kind === 'running_inference'
      ? 'analyzing'
      : isPlaying
        ? 'listening'
        : 'standby';

  const effectiveDurationMs =
    playbackDurationMs > 0 ? playbackDurationMs : (selectedAudio?.durationMs ?? 0);

  const activePrepMeta =
    stage.kind === 'preprocessing'
      ? PREPROCESSING_STAGES.find((s) => s.key === stage.stage) ?? PREPROCESSING_STAGES[0]
      : null;

  return (
    <div className="space-y-4">
      <input
        ref={fileInputRef}
        type="file"
        accept={SUPPORTED_AUDIO_ACCEPT}
        onChange={handleFileChange}
        aria-label="Choose audio file"
        className="sr-only"
      />

      {selectedAudio?.objectUrl && (
        <audio
          ref={audioElRef}
          src={selectedAudio.objectUrl}
          preload="metadata"
          onLoadedMetadata={(e) => {
            const dur = e.currentTarget.duration;
            if (Number.isFinite(dur) && dur > 0) {
              setPlaybackDurationMs(Math.round(dur * 1000));
            }
          }}
          onTimeUpdate={(e) => {
            setPlaybackPosMs(Math.round(e.currentTarget.currentTime * 1000));
          }}
          onEnded={() => {
            setIsPlaying(false);
            setPlaybackPosMs(0);
          }}
          onError={() => {
            setIsPlaying(false);
            setPlaybackError('Preview playback is unavailable for this audio encoding.');
          }}
        />
      )}

      {/* Header + 4-Step Workflow Indicator */}
      <div className="space-y-2.5">
        <div className="space-y-1">
          <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">Voice Lab</h2>
          <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
            Import a voice message or audio clip to prepare validated tensors for anti-spoofing
            verification.
          </p>
        </div>

        <div className="space-y-1.5" aria-label={`Step ${currentStepNumber} of 4`}>
          <div className="grid grid-cols-4 gap-1.5">
            {VOICE_LAB_STEPS.map((step) => (
              <span
                key={step.key}
                className={`h-1.5 rounded-full transition-colors ${
                  step.number <= currentStepNumber ? 'bg-[#6425A5]' : 'bg-[var(--ds-container)]'
                }`}
              />
            ))}
          </div>
          <div className="grid grid-cols-4 gap-1 text-[10px] font-mono">
            {VOICE_LAB_STEPS.map((step) => {
              const isCurrent = step.key === currentStepKey;
              const isDone = step.number < currentStepNumber;
              return (
                <span
                  key={step.key}
                  className={
                    isCurrent
                      ? 'text-[var(--ds-text-primary)] font-semibold'
                      : isDone
                        ? 'text-[var(--ds-purple-soft-text)]'
                        : 'text-[var(--ds-text-muted)]'
                  }
                >
                  {step.number}. {step.label}
                </span>
              );
            })}
          </div>
        </div>
      </div>

      {/* Step 1: Choose Audio (SAF document picker — no broad storage permissions) */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title={selectedAudio ? 'Audio Source' : 'Select Audio Clip'}
          supportingText="Uses Android's Storage Access Framework so VoiceTrust AI only reads the single file you choose."
        />

        <SignalButton
          variant={selectedAudio ? 'secondary' : 'primary'}
          onClick={handleOpenPicker}
          disabled={isBusy}
          className="w-full"
        >
          <FileAudio className="w-4 h-4" aria-hidden="true" />
          {stage.kind === 'importing'
            ? 'Reading audio...'
            : selectedAudio
              ? 'Choose Another Audio'
              : 'Choose Audio'}
        </SignalButton>

        {statusNotice && (
          <p className="text-[11px] leading-relaxed text-[var(--ds-text-muted)]">{statusNotice}</p>
        )}
      </SignalCard>

      {/* Validation Error Card */}
      {validationError && (
        <SignalStateView
          kind="error"
          title={validationError.title}
          supportingText={validationError.message}
          actionLabel="Choose Another File"
          onAction={handleOpenPicker}
        />
      )}

      {/* Step 2: Selected Audio Preview, Playback & Analyze Action */}
      {selectedAudio && (
        <SignalCard className="p-4 space-y-3.5">
          <SignalSectionHeader
            title="Selected Audio Preview"
            supportingText="Review the clip details and listen before preparing model tensors."
          />

          <div>
            <SignalKeyValueRow label="Filename" value={selectedAudio.displayName} />
            <SignalKeyValueRow label="Format" value={selectedAudio.format} valueTone="purple" />
            <SignalKeyValueRow
              label="Source Audio"
              value={
                selectedAudio.sampleRateHz && selectedAudio.channelCount
                  ? `${selectedAudio.sampleRateHz} Hz · ${selectedAudio.channelCount} ch`
                  : 'Verified on decode'
              }
            />
            <SignalKeyValueRow
              label="Duration"
              value={formatDurationMs(selectedAudio.durationMs)}
            />
            <SignalKeyValueRow
              label="File Size"
              value={formatFileSizeBytes(selectedAudio.sizeBytes)}
            />
          </div>

          {selectedAudio.hasMissingMetadata && (
            <div className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-[var(--ds-container)] text-[var(--ds-text-secondary)] font-mono text-[11px]">
              <Info className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
              <span>Partial file metadata · Stream verified directly</span>
            </div>
          )}

          <VoicePulse mode={pulseMode} />

          {/* Real Playback Controls */}
          <div className="flex items-center gap-3 pt-1">
            <SignalButton
              variant="secondary"
              onClick={handleTogglePlayback}
              disabled={isBusy || !selectedAudio.objectUrl}
              className="min-h-[44px] px-3.5 text-xs shrink-0"
            >
              {isPlaying ? (
                <>
                  <Pause className="w-4 h-4" aria-hidden="true" />
                  Pause
                </>
              ) : (
                <>
                  <Play className="w-4 h-4" aria-hidden="true" />
                  Play
                </>
              )}
            </SignalButton>

            <div className="flex-1 min-w-0 space-y-1">
              <input
                type="range"
                min={0}
                max={Math.max(effectiveDurationMs, 1)}
                value={Math.min(playbackPosMs, Math.max(effectiveDurationMs, 1))}
                onChange={handleSeek}
                disabled={isBusy || effectiveDurationMs <= 0}
                aria-label="Audio playback position"
                className="w-full accent-[#6425A5] cursor-pointer disabled:opacity-45"
              />
              <div className="flex items-center justify-between font-mono text-[10px] text-[var(--ds-text-muted)] tabular-nums">
                <span>{formatDurationMs(playbackPosMs)}</span>
                <span>{formatDurationMs(effectiveDurationMs > 0 ? effectiveDurationMs : null)}</span>
              </div>
            </div>
          </div>

          {playbackError && (
            <p className="text-[11px] text-[var(--ds-crimson-soft-text)]">{playbackError}</p>
          )}

          <div className="pt-2 border-t border-[var(--ds-border)] space-y-2">
            <SignalButton
              variant="primary"
              onClick={handleAnalyzeVoice}
              disabled={isBusy}
              className="w-full"
            >
              <AudioLines className="w-4 h-4" aria-hidden="true" />
              {activePrepMeta
                ? `${activePrepMeta.userLabel}...`
                : stage.kind === 'running_inference'
                  ? 'Running AASIST Scan...'
                  : 'Analyze Voice'}
            </SignalButton>

            <SignalButton
              variant="ghost"
              onClick={handleClearSelection}
              disabled={isBusy}
              className="w-full min-h-[42px] text-xs"
            >
              <X className="w-4 h-4" aria-hidden="true" />
              Clear Selection
            </SignalButton>
          </div>
        </SignalCard>
      )}

      {/* Step 3: Signal Scan Active Visual State with Safe Cancel */}
      {stage.kind === 'importing' && (
        <SignalStateView
          kind="loading"
          title="Reading audio"
          supportingText="Checking format compatibility, readability, size, and duration limits."
        />
      )}

      {(activePrepMeta || stage.kind === 'running_inference') && (
        <SignalCard className="p-4 space-y-3.5 border-[#6425A5]/45 bg-[#6425A5]/8">
          <div className="flex items-center gap-3.5">
            <SignalCore isHighRisk={false} size={64} />
            <div className="min-w-0 space-y-0.5">
              <p className="text-sm font-bold text-[var(--ds-text-primary)]">
                {activePrepMeta ? activePrepMeta.userLabel : 'Signal Scan · Running Detection'}
              </p>
              <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
                {activePrepMeta
                  ? activePrepMeta.detailLabel
                  : 'Evaluating validated audio tensors locally with ONNX Runtime (AASIST).'}
              </p>
            </div>
          </div>

          <div className="grid grid-cols-6 gap-1">
            {[1, 2, 3, 4, 5, 6].map((idx) => {
              const activeStep = activePrepMeta ? activePrepMeta.stepNumber : 6;
              return (
                <span
                  key={idx}
                  className={`h-1.5 rounded-full transition-colors ${
                    idx <= activeStep ? 'bg-[#6425A5]' : 'bg-[var(--ds-container)]'
                  }`}
                />
              );
            })}
          </div>

          <VoicePulse mode="analyzing" />

          <SignalButton
            variant="ghost"
            onClick={handleCancelProcessing}
            className="w-full min-h-[42px] text-xs"
          >
            <XCircle className="w-4 h-4" aria-hidden="true" />
            Cancel Signal Scan
          </SignalButton>
        </SignalCard>
      )}

      {/* Step 4A: Completed Inference Result (when real aasist.onnx executes) */}
      {stage.kind === 'completed' && (
        <SignalCard
          className={`p-4 space-y-3 ${
            stage.output.riskTier === 'HIGH' ? 'border-[#A30D32]/50 bg-[#A30D32]/8' : ''
          }`}
        >
          <SignalSectionHeader
            title={
              stage.output.riskTier === 'HIGH'
                ? 'High Risk · Synthetic Speech Signals Detected'
                : stage.output.riskTier === 'ELEVATED'
                  ? 'Suspicious · Further Verification Recommended'
                  : stage.output.riskTier === 'INCONCLUSIVE'
                    ? 'Inconclusive · Could Not Confidently Classify'
                    : 'Low Risk · No Strong Synthetic Signal'
            }
            supportingText={
              stage.output.riskTier === 'HIGH'
                ? 'This audio shows signals associated with synthetic or spoofed speech. It does not prove fraud — hang up and call back using a trusted saved number.'
                : stage.output.riskTier === 'ELEVATED'
                  ? 'Some patterns leaned toward synthetic speech. Further verification is recommended before acting.'
                  : stage.output.riskTier === 'INCONCLUSIVE'
                    ? 'The model could not confidently separate synthetic and human speech for this clip. Verify the speaker independently.'
                    : 'Low Risk does not prove authenticity. Always verify urgent financial or security requests through a trusted channel.'
            }
          />

          <ThreatMeter
            tier={stage.output.riskTier}
            signalIndex={Math.round(stage.output.uncalibratedSpoofScore * 100)}
          />

          <p className="text-[11px] leading-relaxed text-[var(--ds-text-muted)]">
            {stage.output.calibrationDisclaimer}
          </p>

          {lastSavedRecordId && onOpenAnalysisResult && (
            <SignalButton
              variant="primary"
              onClick={() => onOpenAnalysisResult(lastSavedRecordId)}
              className="w-full min-h-[44px] text-xs"
            >
              <Shield className="w-4 h-4" aria-hidden="true" />
              Open Full Analysis Report
            </SignalButton>
          )}

          {onOpenHistory && (
            <SignalButton
              variant="secondary"
              onClick={onOpenHistory}
              className="w-full min-h-[44px] text-xs"
            >
              <History className="w-4 h-4" aria-hidden="true" />
              View History
            </SignalButton>
          )}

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
              <SignalKeyValueRow label="Model" value={stage.output.modelMetadata.modelName} />
              <SignalKeyValueRow label="License" value={stage.output.modelMetadata.license} />
              <SignalKeyValueRow
                label="Raw Logits [spoof, bona]"
                value={`[${stage.output.rawSpoofLogit.toFixed(2)}, ${stage.output.rawBonaFideLogit.toFixed(2)}]`}
                valueTone="purple"
              />
              <SignalKeyValueRow
                label="Peak Logit Margin"
                value={`${stage.output.peakLogitMargin >= 0 ? '+' : ''}${stage.output.peakLogitMargin.toFixed(2)}`}
              />
              <SignalKeyValueRow
                label="Segments / Tensor"
                value={`${stage.output.segmentOutputs.length}x ${stage.summary.tensorShapeDescription}`}
              />
              <SignalKeyValueRow
                label="Inference Latency"
                value={`${stage.output.inferenceLatencyMs} ms`}
              />
            </div>
          )}

          <SignalButton
            variant="ghost"
            onClick={handleOpenPicker}
            className="w-full min-h-[42px] text-xs"
          >
            <FileAudio className="w-4 h-4" aria-hidden="true" />
            Analyze Another Clip
          </SignalButton>
        </SignalCard>
      )}

      {/* Step 4B: Honest Model-Asset-Required State (Never Fabricates a Verdict) */}
      {stage.kind === 'model_asset_required' && (
        <SignalCard className="p-4 space-y-3">
          <SignalSectionHeader
            title="Inference Engine Ready · Model Asset Required"
            supportingText={`Your audio passed preprocessing and tensor checks, but ${stage.metadata.assetPath} is not bundled for this optional model profile.`}
          />
          <div className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-[var(--ds-warning-bg)] text-[var(--ds-warning)] font-mono text-[11px] font-medium">
            <AlertTriangle className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
            <span>No Fake Score Shown · Missing {stage.metadata.assetPath}</span>
          </div>

          <ThreatMeter tier="UNVERIFIED" signalIndex={null} />

          <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
            {stage.explanation}
          </p>

          <SignalButton
            variant="ghost"
            onClick={() => setShowTechnicalDetails((prev) => !prev)}
            className="w-full min-h-[40px] text-xs"
          >
            {showTechnicalDetails ? (
              <>
                <ChevronUp className="w-4 h-4" aria-hidden="true" />
                Hide Technical Pipeline Details
              </>
            ) : (
              <>
                <ChevronDown className="w-4 h-4" aria-hidden="true" />
                Show Technical Pipeline Details
              </>
            )}
          </SignalButton>

          {showTechnicalDetails && (
            <div>
              <SignalKeyValueRow label="Selected Model" value={stage.metadata.modelName} />
              <SignalKeyValueRow label="Expected Asset" value={stage.metadata.assetPath} valueTone="purple" />
              <SignalKeyValueRow label="Runtime" value={stage.metadata.runtimeName} />
              <SignalKeyValueRow
                label="Prepared Tensors"
                value={`${stage.summary.segmentCount}x ${stage.summary.tensorShapeDescription}`}
                valueTone="purple"
              />
              <SignalKeyValueRow
                label="Resampling"
                value={`${stage.summary.sourceSampleRateHz} Hz -> ${stage.summary.targetSampleRateHz} Hz`}
              />
              <SignalKeyValueRow
                label="Temporary Buffers"
                value={stage.summary.temporaryBuffersReleased ? 'Zeroed & Released' : 'Active'}
                valueTone="safe"
              />
            </div>
          )}

          <SignalButton
            variant="secondary"
            onClick={handleOpenPicker}
            className="w-full min-h-[44px] text-xs"
          >
            <Shield className="w-4 h-4" aria-hidden="true" />
            Choose Another Audio
          </SignalButton>
        </SignalCard>
      )}

      {stage.kind === 'failed' && (
        <SignalStateView
          kind="error"
          title={stage.title}
          supportingText={stage.message}
          actionLabel="Try Again"
          onAction={selectedAudio ? handleAnalyzeVoice : handleOpenPicker}
        />
      )}

      {/* Supported Audio & Privacy Notice (Technical Details Secondary) */}
      <SignalCard className="p-4 space-y-2.5">
        <SignalSectionHeader
          title="Supported Audio & Privacy"
          supportingText="On-device Signal Scan only — temporary buffers are cleared automatically after each check."
        />
        <div>
          <SignalKeyValueRow label="Formats" value="WAV, MP3, M4A, AAC, FLAC" />
          <SignalKeyValueRow label="Limits" value="Max 25 MB · Max 10 min" />
          <SignalKeyValueRow
            label="Detection Engine"
            value={inferenceEngine.modelMetadata.modelName}
            valueTone="purple"
          />
          <SignalKeyValueRow label="Buffer Privacy" value="Temporary RAM · Zeroed" valueTone="safe" />
        </div>
        <div className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-[var(--ds-container)] text-[var(--ds-text-secondary)] font-mono text-[11px]">
          <Lock className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
          <span>On-device Signal Scan · No cloud upload</span>
        </div>
      </SignalCard>
    </div>
  );
}
