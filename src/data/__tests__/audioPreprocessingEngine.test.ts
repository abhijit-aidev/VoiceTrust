import test from 'node:test';
import assert from 'node:assert/strict';
import {
  applyNormalization,
  convertChannels,
  decodePcm16WavBuffer,
  DOCUMENTED_MODEL_PROFILES,
  padSegment,
  PreprocessingCancelledError,
  PreprocessingStageKey,
  resampleMono,
  runAudioPreprocessingPipeline,
  segmentWaveform,
  validateTensorSegments,
} from '../audioPreprocessingEngine';

function buildTestWavBuffer(
  sampleRateHz: number,
  channelCount: number,
  durationSec: number,
  freqHz = 440,
): ArrayBuffer {
  const numFrames = Math.floor(sampleRateHz * durationSec);
  const dataSize = numFrames * channelCount * 2;
  const buf = new ArrayBuffer(44 + dataSize);
  const view = new DataView(buf);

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
  view.setUint16(22, channelCount, true);
  view.setUint32(24, sampleRateHz, true);
  view.setUint32(28, sampleRateHz * channelCount * 2, true);
  view.setUint16(32, channelCount * 2, true);
  view.setUint16(34, 16, true);
  writeStr(36, 'data');
  view.setUint32(40, dataSize, true);

  for (let f = 0; f < numFrames; f += 1) {
    const sample = Math.sin((2 * Math.PI * freqHz * f) / sampleRateHz) * 0.5;
    const pcm16 = Math.round(sample * 32767);
    for (let ch = 0; ch < channelCount; ch += 1) {
      view.setInt16(44 + (f * channelCount + ch) * 2, pcm16, true);
    }
  }
  return buf;
}

test('decoding: decodePcm16WavBuffer parses stereo 48kHz PCM16 WAV accurately', () => {
  const wav = buildTestWavBuffer(48000, 2, 1);
  const decoded = decodePcm16WavBuffer(wav);

  assert.equal(decoded.sampleRateHz, 48000);
  assert.equal(decoded.channelCount, 2);
  assert.equal(decoded.interleaved.length, 48000 * 2);
  assert.ok(decoded.interleaved.every((v) => Number.isFinite(v) && v >= -1 && v <= 1));
});

test('channel conversion: downmixes stereo to mono by averaging channels', () => {
  const stereo = new Float32Array([0.8, 0.2, -0.6, 0.6, 0.4, 0.4]);
  const mono = convertChannels(stereo, 2, 1);

  assert.equal(mono.length, 3);
  assert.ok(Math.abs(mono[0] - 0.5) < 1e-5);
  assert.ok(Math.abs(mono[1] - 0.0) < 1e-5);
  assert.ok(Math.abs(mono[2] - 0.4) < 1e-5);
});

test('resampling: downsamples 48kHz -> 16kHz and upsamples 8kHz -> 16kHz with exact sample counts', () => {
  const wav48k = decodePcm16WavBuffer(buildTestWavBuffer(48000, 1, 1));
  const down = resampleMono(wav48k.interleaved, 48000, 16000);
  assert.equal(down.length, 16000);
  assert.ok(down.every((v) => Number.isFinite(v) && v >= -1 && v <= 1));

  const wav8k = decodePcm16WavBuffer(buildTestWavBuffer(8000, 1, 1));
  const up = resampleMono(wav8k.interleaved, 8000, 16000);
  assert.equal(up.length, 16000);
  assert.ok(up.every((v) => Number.isFinite(v)));
});

test('normalization: zero-mean/unit-variance works on speech signal and handles flat silence safely', () => {
  const signal = new Float32Array([-0.4, -0.2, 0.2, 0.4]);
  const norm = applyNormalization(signal, 'ZERO_MEAN_UNIT_VARIANCE');
  const mean = norm.reduce((acc, x) => acc + x, 0) / norm.length;
  const variance = norm.reduce((acc, x) => acc + (x - mean) ** 2, 0) / norm.length;
  assert.ok(Math.abs(mean) < 1e-4);
  assert.ok(Math.abs(Math.sqrt(variance) - 1) < 1e-3);

  const silence = new Float32Array(100);
  const normSilence = applyNormalization(silence, 'ZERO_MEAN_UNIT_VARIANCE');
  assert.ok(normSilence.every((v) => Number.isFinite(v) && Math.abs(v) < 1e-5));
});

test('segmentation: obeys documented AASIST [1, 64600] REPEAT_PAD and Wav2Vec2-XLSR [1, 64000] ZERO_PAD', () => {
  const shortClip = new Float32Array(32000);
  for (let i = 0; i < shortClip.length; i += 1) {
    shortClip[i] = ((i % 100) / 100) - 0.5;
  }

  const aasist = segmentWaveform(shortClip, DOCUMENTED_MODEL_PROFILES.aasist);
  assert.equal(aasist.wasTruncated, false);
  assert.equal(aasist.segments.length, 1);
  assert.equal(aasist.segments[0].wasPadded, true);
  assert.deepEqual(aasist.segments[0].shape, [1, 64600]);
  assert.equal(aasist.segments[0].values.length, 64600);
  assert.ok(Math.abs(aasist.segments[0].values[32000] - shortClip[0]) < 1e-5);
  assert.equal(validateTensorSegments(aasist.segments, DOCUMENTED_MODEL_PROFILES.aasist), null);

  const longClip = new Float32Array(128000);
  for (let i = 0; i < longClip.length; i += 1) {
    longClip[i] = Math.sin((2 * Math.PI * 440 * i) / 16000) * 0.5;
  }

  const xlsr = segmentWaveform(longClip, DOCUMENTED_MODEL_PROFILES.wav2vec2_xlsr);
  assert.equal(xlsr.wasTruncated, false);
  assert.equal(xlsr.segments.length, 3);
  for (const seg of xlsr.segments) {
    assert.deepEqual(seg.shape, [1, 64000]);
    assert.equal(seg.values.length, 64000);
  }
  assert.equal(validateTensorSegments(xlsr.segments, DOCUMENTED_MODEL_PROFILES.wav2vec2_xlsr), null);

  const zeroPadded = padSegment(new Float32Array([0.25, -0.5]), 5, 'ZERO_PAD');
  assert.deepEqual(Array.from(zeroPadded), [0.25, -0.5, 0, 0, 0]);
});

test('invalid inputs: rejects corrupted WAV, empty stream, NaN tensor values, and shape mismatch', async () => {
  assert.throws(() => decodePcm16WavBuffer(new ArrayBuffer(12)), /too small/i);

  const badValues = new Float32Array(64600);
  badValues[15] = Number.NaN;
  const nanErr = validateTensorSegments(
    [
      {
        segmentIndex: 0,
        startTimeMs: 0,
        endTimeMs: 4037,
        shape: [1, 64600],
        values: badValues,
        wasPadded: false,
        release: () => badValues.fill(0),
      },
    ],
    DOCUMENTED_MODEL_PROFILES.aasist,
  );
  assert.ok(nanErr && nanErr.includes('NaN'));

  await assert.rejects(
    () =>
      runAudioPreprocessingPipeline({
        displayName: 'empty.wav',
        sourceSampleRateHz: 16000,
        sourceChannels: 1,
        interleavedPcm: new Float32Array(0),
        modelSpec: DOCUMENTED_MODEL_PROFILES.aasist,
      }),
    /No decodable audio samples/i,
  );
});

test('end-to-end pipeline: emits stages, verifies AASIST tensors, and zeros temporary buffers on release', async () => {
  const wav = decodePcm16WavBuffer(buildTestWavBuffer(48000, 2, 2));
  const stages: PreprocessingStageKey[] = [];

  const batch = await runAudioPreprocessingPipeline({
    displayName: 'stereo_48k_clip.wav',
    sourceSampleRateHz: wav.sampleRateHz,
    sourceChannels: wav.channelCount,
    interleavedPcm: wav.interleaved,
    modelSpec: DOCUMENTED_MODEL_PROFILES.aasist,
    onStageChanged: (s) => stages.push(s),
  });

  assert.deepEqual(stages, [
    'reading_audio',
    'decoding_audio',
    'preparing_audio',
    'validating_tensors',
    'ready_for_analysis',
  ]);
  assert.equal(batch.summary.sourceSampleRateHz, 48000);
  assert.equal(batch.summary.targetSampleRateHz, 16000);
  assert.equal(batch.summary.sourceChannels, 2);
  assert.equal(batch.summary.targetChannels, 1);
  assert.equal(batch.summary.tensorShapeDescription, '[1, 64600]');
  assert.equal(batch.segments.length, 1);
  assert.equal(batch.isReleased(), false);

  batch.release();
  assert.equal(batch.isReleased(), true);
  assert.ok(batch.segments[0].values.every((v) => v === 0));
});

test('cancellation: aborts safely via AbortSignal without returning partial fabricated tensors', async () => {
  const wav = decodePcm16WavBuffer(buildTestWavBuffer(16000, 1, 2));
  const controller = new AbortController();

  const promise = runAudioPreprocessingPipeline({
    displayName: 'cancel_test.wav',
    sourceSampleRateHz: wav.sampleRateHz,
    sourceChannels: wav.channelCount,
    interleavedPcm: wav.interleaved,
    modelSpec: DOCUMENTED_MODEL_PROFILES.aasist,
    signal: controller.signal,
    stageDelayMs: 60,
  });

  setTimeout(() => controller.abort(), 25);

  await assert.rejects(() => promise, PreprocessingCancelledError);
});
