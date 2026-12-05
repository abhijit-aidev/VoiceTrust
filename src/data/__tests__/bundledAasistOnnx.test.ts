import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import * as ort from 'onnxruntime-web';
import {
  DOCUMENTED_MODEL_PROFILES,
  runAudioPreprocessingPipeline,
} from '../audioPreprocessingEngine';
import {
  AASIST_MODEL_METADATA,
  AasistInferenceEngine,
  OnnxSessionFactory,
} from '../voiceInferenceEngine';

const EXPECTED_AASIST_SHA256 =
  '130e536266b7c537f9a13029e1612a9f392fd1cc827783683b6d1c062a3db5e1';

function sha256File(filePath: string): string {
  const bytes = fs.readFileSync(filePath);
  return crypto.createHash('sha256').update(bytes).digest('hex');
}

test('bundled aasist.onnx exists for both Android assets and Web Preview with matching SHA-256', () => {
  const androidModelPath = path.resolve(
    process.cwd(),
    'app/src/main/assets/models/aasist.onnx',
  );
  const webModelPath = path.resolve(process.cwd(), 'public/models/aasist.onnx');

  assert.ok(fs.existsSync(androidModelPath), 'Android assets/models/aasist.onnx must exist');
  assert.ok(fs.existsSync(webModelPath), 'Web public/models/aasist.onnx must exist');

  const androidStats = fs.statSync(androidModelPath);
  const webStats = fs.statSync(webModelPath);
  assert.ok(androidStats.size > 1_000_000, 'Android aasist.onnx must be > 1 MB');
  assert.equal(androidStats.size, webStats.size, 'Android and Web ONNX binaries must match');

  assert.equal(sha256File(androidModelPath), EXPECTED_AASIST_SHA256);
  assert.equal(sha256File(webModelPath), EXPECTED_AASIST_SHA256);
});

test('real bundled aasist.onnx executes via ONNX Runtime Web and returns finite binary logits', async () => {
  const webModelPath = path.resolve(process.cwd(), 'public/models/aasist.onnx');
  const modelBytes = new Uint8Array(fs.readFileSync(webModelPath));

  const nodeOrtSessionFactory: OnnxSessionFactory = {
    createSession: async () => {
      ort.env.wasm.numThreads = 1;
      ort.env.wasm.proxy = false;
      const session = await ort.InferenceSession.create(modelBytes, {
        executionProviders: ['wasm'],
      });
      const inputName = session.inputNames[0];
      const outputName = session.outputNames[0];
      assert.equal(inputName, 'wav');
      assert.equal(outputName, 'logits');

      return {
        runSingleSegment: async (inputValues, inputShape) => {
          const tensorData = new Float32Array(inputValues);
          const inputTensor = new ort.Tensor('float32', tensorData, inputShape);
          try {
            const outputs = await session.run({ [inputName]: inputTensor });
            const raw = outputs[outputName].data as Float32Array;
            return new Float32Array([raw[0], raw[1]]);
          } finally {
            tensorData.fill(0);
            if (typeof inputTensor.dispose === 'function') {
              inputTensor.dispose();
            }
          }
        },
        close: async () => {
          await session.release();
        },
      };
    },
  };

  // Generate 2 seconds of 16 kHz synthetic 440 Hz tone and preprocess through real DSP pipeline
  const sampleRateHz = 16000;
  const pcm = new Float32Array(sampleRateHz * 2);
  for (let i = 0; i < pcm.length; i++) {
    pcm[i] = 0.25 * Math.sin((2 * Math.PI * 440 * i) / sampleRateHz);
  }

  const batch = await runAudioPreprocessingPipeline({
    displayName: 'synthetic_440hz_check.wav',
    sourceSampleRateHz: sampleRateHz,
    sourceChannels: 1,
    interleavedPcm: pcm,
    modelSpec: DOCUMENTED_MODEL_PROFILES.aasist,
  });

  const engine = new AasistInferenceEngine(
    nodeOrtSessionFactory,
    DOCUMENTED_MODEL_PROFILES.aasist,
    AASIST_MODEL_METADATA,
  );

  try {
    const result = await engine.evaluate(batch);
    assert.equal(result.isCalibratedProbability, false);
    assert.equal(result.segmentOutputs.length, 1);
    assert.ok(Number.isFinite(result.rawSpoofLogit), 'rawSpoofLogit must be finite');
    assert.ok(Number.isFinite(result.rawBonaFideLogit), 'rawBonaFideLogit must be finite');
    assert.ok(
      result.uncalibratedSpoofScore >= 0 && result.uncalibratedSpoofScore <= 1,
      'uncalibratedSpoofScore must be within [0, 1]',
    );
    // Pure synthetic sine wave should yield strong spoof margin on pretrained AASIST
    assert.ok(
      result.rawSpoofLogit > result.rawBonaFideLogit,
      `Expected spoof logit > bona fide logit on pure synthetic tone, got [${result.rawSpoofLogit}, ${result.rawBonaFideLogit}]`,
    );
    assert.equal(result.riskTier, 'HIGH');
  } finally {
    batch.release();
    engine.release();
  }
});
