import assert from 'node:assert/strict';
import test from 'node:test';
import {
  DOCUMENTED_MODEL_PROFILES,
  runAudioPreprocessingPipeline,
} from '../audioPreprocessingEngine';
import {
  AASIST_DEFAULT_ASSET_PATH,
  AasistInferenceEngine,
  createDefaultAasistInferenceEngine,
  InferenceExecutionError,
  ModelAssetMissingError,
  ModelInitializationError,
  OnnxSessionFactory,
  UnsupportedInferenceDeviceError,
} from '../voiceInferenceEngine';

async function createPreprocessedAasistBatch(durationSeconds = 4) {
  const sampleRateHz = 16000;
  const totalSamples = sampleRateHz * durationSeconds;
  const pcm = new Float32Array(totalSamples);
  for (let i = 0; i < totalSamples; i += 1) {
    pcm[i] = 0.25 * Math.sin((2 * Math.PI * 220 * i) / sampleRateHz);
  }
  return runAudioPreprocessingPipeline({
    displayName: 'voice_check.wav',
    sourceSampleRateHz: sampleRateHz,
    sourceChannels: 1,
    interleavedPcm: pcm,
    modelSpec: DOCUMENTED_MODEL_PROFILES.aasist,
  });
}

test('caches ONNX session across consecutive evaluations and releases cleanly', async () => {
  let createCalls = 0;
  let closeCalls = 0;

  const factory: OnnxSessionFactory = {
    createSession: () => {
      createCalls += 1;
      return {
        runSingleSegment: (values, shape) => {
          assert.equal(values.length, 64600);
          assert.deepEqual(shape, [1, 64600]);
          return [-2.4, 3.1]; // bona fide dominant
        },
        close: () => {
          closeCalls += 1;
        },
      };
    },
  };

  const engine = new AasistInferenceEngine(factory);
  assert.equal(engine.getReadinessState(), 'not_loaded');

  const firstBatch = await createPreprocessedAasistBatch(4);
  const firstOut = await engine.evaluate(firstBatch);
  firstBatch.release();

  assert.equal(engine.getReadinessState(), 'ready');
  assert.equal(firstOut.riskTier, 'LOW');
  assert.equal(firstOut.isCalibratedProbability, false);

  const secondBatch = await createPreprocessedAasistBatch(4);
  const secondOut = await engine.evaluate(secondBatch);
  secondBatch.release();

  assert.equal(secondOut.riskTier, 'LOW');
  assert.equal(createCalls, 1, 'Model session must initialize only once across analyses');

  engine.release();
  assert.equal(closeCalls, 1);
  assert.equal(engine.getReadinessState(), 'not_loaded');
});

test('aggregates multi-segment logits with peak logit margin and explicit uncalibrated disclaimer', async () => {
  let segmentCall = 0;
  const scripted = [
    [-1.8, 2.2], // margin -4.0 (LOW)
    [3.4, -0.6], // margin +4.0 (HIGH)
    [0.5, -0.2], // margin +0.7 (ELEVATED)
  ];

  const factory: OnnxSessionFactory = {
    createSession: () => ({
      runSingleSegment: () => scripted[segmentCall++ % scripted.length],
      close: () => {},
    }),
  };

  const engine = new AasistInferenceEngine(factory);
  // 8.5s at 16kHz -> 3 overlapping 4.0375s segments (hop 2.01875s)
  const batch = await createPreprocessedAasistBatch(8);
  assert.ok(batch.segments.length >= 3);

  const output = await engine.evaluate(batch);
  batch.release();

  assert.equal(output.riskTier, 'HIGH');
  assert.equal(output.rawSpoofLogit, 3.4);
  assert.equal(output.rawBonaFideLogit, -0.6);
  assert.equal(output.peakLogitMargin, 4.0);
  assert.ok(output.uncalibratedSpoofScore > 0.95);
  assert.equal(output.isCalibratedProbability, false);
  assert.match(output.calibrationDisclaimer, /not a calibrated probability/i);
});

test('reports INCONCLUSIVE for ambiguous margin (+0.6) and ELEVATED for Suspicious margin (+1.2)', async () => {
  const ambiguousEngine = new AasistInferenceEngine({
    createSession: () => ({
      runSingleSegment: () => [0.8, 0.2], // margin +0.6 (< 0.75 ambiguity band)
      close: () => {},
    }),
  });
  const batch1 = await createPreprocessedAasistBatch(4);
  const ambiguousOut = await ambiguousEngine.evaluate(batch1);
  batch1.release();

  assert.equal(ambiguousOut.riskTier, 'INCONCLUSIVE');
  assert.ok(Math.abs(ambiguousOut.peakLogitMargin - 0.6) < 1e-6);
  assert.equal(ambiguousOut.isCalibratedProbability, false);

  const suspiciousEngine = new AasistInferenceEngine({
    createSession: () => ({
      runSingleSegment: () => [1.4, 0.2], // margin +1.2 (Suspicious)
      close: () => {},
    }),
  });
  const batch2 = await createPreprocessedAasistBatch(4);
  const suspiciousOut = await suspiciousEngine.evaluate(batch2);
  batch2.release();

  assert.equal(suspiciousOut.riskTier, 'ELEVATED');
  assert.ok(Math.abs(suspiciousOut.peakLogitMargin - 1.2) < 1e-6);
});

test('default unbundled engine throws ModelAssetMissingError and never fabricates verdicts', async () => {
  const engine = createDefaultAasistInferenceEngine();
  const batch = await createPreprocessedAasistBatch(4);

  await assert.rejects(
    async () => engine.evaluate(batch),
    (err: unknown) => {
      assert.ok(err instanceof ModelAssetMissingError);
      assert.equal(err.assetPath, AASIST_DEFAULT_ASSET_PATH);
      return true;
    },
  );
  batch.release();
  assert.equal(engine.getReadinessState(), 'asset_missing');
});

test('reports unsupported_device state when native runtime cannot load', async () => {
  const factory: OnnxSessionFactory = {
    createSession: () => {
      throw new UnsupportedInferenceDeviceError('ABI unsupported');
    },
  };

  const engine = new AasistInferenceEngine(factory);
  const batch = await createPreprocessedAasistBatch(4);

  await assert.rejects(() => engine.evaluate(batch), UnsupportedInferenceDeviceError);
  batch.release();
  assert.equal(engine.getReadinessState(), 'unsupported_device');
});

test('reports initialization_failed state on corrupted ONNX graph', async () => {
  const factory: OnnxSessionFactory = {
    createSession: () => {
      throw new ModelInitializationError('Corrupted ONNX file');
    },
  };

  const engine = new AasistInferenceEngine(factory);
  const batch = await createPreprocessedAasistBatch(4);

  await assert.rejects(() => engine.evaluate(batch), ModelInitializationError);
  batch.release();
  assert.equal(engine.getReadinessState(), 'initialization_failed');
});

test('rejects malformed output lengths and NaN/Infinity logits', async () => {
  const badLogits: number[][] = [[0.5], [Number.NaN, 1.0], [1.0, Number.POSITIVE_INFINITY]];

  for (const output of badLogits) {
    const engine = new AasistInferenceEngine({
      createSession: () => ({
        runSingleSegment: () => output,
        close: () => {},
      }),
    });
    const batch = await createPreprocessedAasistBatch(4);
    await assert.rejects(() => engine.evaluate(batch), InferenceExecutionError);
    batch.release();
  }
});

test('rejects inference on already-released temporary audio tensor buffers', async () => {
  const engine = new AasistInferenceEngine({
    createSession: () => ({
      runSingleSegment: () => [0, 1],
      close: () => {},
    }),
  });
  const batch = await createPreprocessedAasistBatch(4);
  batch.release();

  await assert.rejects(() => engine.evaluate(batch), InferenceExecutionError);
});
