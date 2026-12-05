import * as ort from 'onnxruntime-web';
import {
  AntiSpoofingModelInputSpec,
  DOCUMENTED_MODEL_PROFILES,
} from './audioPreprocessingEngine';
import {
  AASIST_MODEL_METADATA,
  AasistInferenceEngine,
  InferenceExecutionError,
  InferenceModelMetadata,
  ModelAssetMissingError,
  ModelInitializationError,
  OnnxSessionFactory,
  OnnxSessionRunner,
  UnsupportedInferenceDeviceError,
} from './voiceInferenceEngine';

/**
 * Browser ONNX Runtime Web session factory loading real exported ONNX model assets
 * from `/models/<name>.onnx` (e.g., `/models/aasist.onnx`).
 *
 * Uses single-threaded WASM (`numThreads = 1`) served from `/ort/` so inference works
 * reliably inside sandboxed iframes without requiring SharedArrayBuffer / COOP / COEP.
 */
export function createBrowserOnnxSessionFactory(): OnnxSessionFactory {
  return {
    createSession: async (assetPath: string): Promise<OnnxSessionRunner> => {
      if (typeof WebAssembly === 'undefined') {
        throw new UnsupportedInferenceDeviceError(
          'WebAssembly is unavailable in this browser runtime, so ONNX Runtime Web cannot run.',
        );
      }

      const normalizedPath = assetPath.replace(/^\/+/, '');
      const url = `/${normalizedPath}`;

      let modelBytes: ArrayBuffer;
      try {
        const response = await fetch(url, { cache: 'force-cache' });
        if (!response.ok) {
          throw new ModelAssetMissingError(
            assetPath,
            `The ONNX model asset '${assetPath}' was not found at ${url} (HTTP ${response.status}).`,
          );
        }
        const contentType = response.headers.get('content-type') ?? '';
        // Guard against SPA HTML fallback responses being mistaken for binary ONNX graphs
        if (contentType.includes('text/html')) {
          throw new ModelAssetMissingError(
            assetPath,
            `The ONNX model asset '${assetPath}' is not bundled for this profile yet.`,
          );
        }
        modelBytes = await response.arrayBuffer();
      } catch (error) {
        if (error instanceof ModelAssetMissingError) throw error;
        throw new ModelInitializationError(
          `Unable to load ONNX model asset '${assetPath}': ${
            error instanceof Error ? error.message : String(error)
          }`,
        );
      }

      if (modelBytes.byteLength === 0) {
        throw new ModelAssetMissingError(
          assetPath,
          `The bundled model asset '${assetPath}' is empty (0 bytes).`,
        );
      }

      // Configure single-threaded WASM served from local /ort/ assets
      ort.env.wasm.numThreads = 1;
      ort.env.wasm.proxy = false;
      ort.env.wasm.wasmPaths = '/ort/';

      let session: ort.InferenceSession;
      try {
        session = await ort.InferenceSession.create(new Uint8Array(modelBytes), {
          executionProviders: ['wasm'],
          graphOptimizationLevel: 'all',
        });
      } catch (error) {
        throw new ModelInitializationError(
          `ONNX Runtime Web failed to initialize '${assetPath}': ${
            error instanceof Error ? error.message : String(error)
          }`,
        );
      }

      const inputName = session.inputNames[0];
      const outputName = session.outputNames[0];
      if (!inputName || !outputName) {
        await session.release().catch(() => {});
        throw new ModelInitializationError(
          'Loaded ONNX model does not expose valid input/output tensor names.',
        );
      }

      return {
        runSingleSegment: async (inputValues: Float32Array, inputShape: number[]) => {
          // Copy into a dedicated buffer slice so ORT owns an exact-sized view
          const tensorData = new Float32Array(inputValues);
          const inputTensor = new ort.Tensor('float32', tensorData, inputShape);
          try {
            const results = await session.run({ [inputName]: inputTensor });
            const outputTensor = results[outputName];
            if (!outputTensor || !outputTensor.data) {
              throw new InferenceExecutionError(
                `ONNX Runtime returned an empty output for tensor '${outputName}'.`,
              );
            }
            const raw = outputTensor.data as Float32Array;
            if (raw.length < 2) {
              throw new InferenceExecutionError(
                `Expected 2 binary logits [spoof, bona_fide], received ${raw.length} values.`,
              );
            }
            return new Float32Array([raw[0], raw[1]]);
          } catch (error) {
            if (error instanceof InferenceExecutionError) throw error;
            throw new InferenceExecutionError(
              `ONNX Runtime Web execution error: ${
                error instanceof Error ? error.message : String(error)
              }`,
            );
          } finally {
            tensorData.fill(0);
            if (typeof inputTensor.dispose === 'function') {
              inputTensor.dispose();
            }
          }
        },
        close: async () => {
          await session.release().catch(() => {});
        },
      };
    },
  };
}

export function createWebAasistInferenceEngine(
  inputSpec: AntiSpoofingModelInputSpec = DOCUMENTED_MODEL_PROFILES.aasist,
): AasistInferenceEngine {
  const isAasist = inputSpec.modelId === DOCUMENTED_MODEL_PROFILES.aasist.modelId;
  const metadata: InferenceModelMetadata = isAasist
    ? {
        ...AASIST_MODEL_METADATA,
        runtimeName: 'ONNX Runtime (AASIST · Bundled)',
      }
    : {
        ...AASIST_MODEL_METADATA,
        modelId: inputSpec.modelId,
        modelName: inputSpec.displayName,
        assetPath: `models/${inputSpec.modelId}.onnx`,
        knownLimitations:
          'Wav2Vec2-XLSR is documented as a secondary research profile; AASIST is the bundled on-device model.',
      };
  return new AasistInferenceEngine(createBrowserOnnxSessionFactory(), inputSpec, metadata);
}
