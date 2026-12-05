package com.voicetrust.ai.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.FileNotFoundException
import java.nio.FloatBuffer

/**
 * Abstraction over a loaded ONNX Runtime session for deterministic unit testing and safe cleanup.
 */
interface OnnxSessionRunner {
    fun runSingleSegment(inputValues: FloatArray, inputShape: LongArray): FloatArray
    fun close()
}

interface OnnxSessionFactory {
    /**
     * Loads the ONNX model asset from storage and creates a reusable inference session.
     * Throws [ModelAssetMissingException], [UnsupportedInferenceDeviceException], or [ModelInitializationException].
     */
    fun createSession(assetPath: String): OnnxSessionRunner
}

/**
 * Real Android ONNX Runtime Mobile session factory loading `assets/models/aasist.onnx`.
 */
class AndroidOrtSessionFactory(
    context: Context
) : OnnxSessionFactory {
    private val appContext = context.applicationContext

    override fun createSession(assetPath: String): OnnxSessionRunner {
        val modelBytes = try {
            appContext.assets.open(assetPath).use { stream -> stream.readBytes() }
        } catch (_: FileNotFoundException) {
            throw ModelAssetMissingException(
                assetPath = assetPath,
                message = "The AASIST ONNX model asset ($assetPath) is not bundled in this build yet. Export official clovaai/aasist weights using tools/export_aasist_onnx.py and rebuild."
            )
        } catch (error: Exception) {
            throw ModelInitializationException(
                message = "Unable to read model asset '$assetPath': ${error.message}",
                cause = error
            )
        }

        if (modelBytes.isEmpty()) {
            throw ModelAssetMissingException(
                assetPath = assetPath,
                message = "The bundled model asset '$assetPath' is empty (0 bytes)."
            )
        }

        return try {
            val env = OrtEnvironment.getEnvironment()
            val options = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(2)
            }
            val session = env.createSession(modelBytes, options)
            val inputName = session.inputNames.firstOrNull()
                ?: throw ModelInitializationException("ONNX model exposes no input tensor names.")
            AndroidOrtSessionRunner(env, session, options, inputName)
        } catch (linkError: UnsatisfiedLinkError) {
            throw UnsupportedInferenceDeviceException(
                message = "ONNX Runtime Mobile native library could not load on this device ABI.",
                cause = linkError
            )
        } catch (ortError: OrtException) {
            throw ModelInitializationException(
                message = "ONNX Runtime failed to initialize AASIST session: ${ortError.message}",
                cause = ortError
            )
        } catch (error: VoiceInferenceException) {
            throw error
        } catch (error: Exception) {
            throw ModelInitializationException(
                message = "Unexpected error while initializing ONNX Runtime session: ${error.message}",
                cause = error
            )
        }
    }
}

private class AndroidOrtSessionRunner(
    private val env: OrtEnvironment,
    private val session: OrtSession,
    private val options: OrtSession.SessionOptions,
    private val inputName: String
) : OnnxSessionRunner {

    override fun runSingleSegment(inputValues: FloatArray, inputShape: LongArray): FloatArray {
        val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(inputValues), inputShape)
        return tensor.use { inputTensor ->
            session.run(mapOf(inputName to inputTensor)).use { result ->
                if (result.size() <= 0) {
                    throw InferenceExecutionException("ONNX Runtime returned an empty output collection.")
                }
                val rawValue = result[0].value
                extractBinaryLogits(rawValue)
            }
        }
    }

    override fun close() {
        runCatching { session.close() }
        runCatching { options.close() }
    }

    private fun extractBinaryLogits(rawValue: Any?): FloatArray {
        return when (rawValue) {
            is Array<*> -> {
                val firstRow = rawValue.firstOrNull() as? FloatArray
                    ?: throw InferenceExecutionException("Expected 2D float output [1, 2] from AASIST model.")
                firstRow.copyOf()
            }
            is FloatArray -> rawValue.copyOf()
            else -> throw InferenceExecutionException(
                "Unsupported ONNX output tensor type: ${rawValue?.javaClass?.simpleName ?: "null"}."
            )
        }
    }
}

/**
 * Production ONNX Runtime Mobile anti-spoofing engine targeting official clovaai/aasist (MIT License).
 *
 * Key guarantees:
 * - Lazy single initialization guarded by [Mutex] (never reloads model weights per clip).
 * - Executes strictly off the main thread on [dispatchers.default] / [dispatchers.io].
 * - Validates input tensor dimensions against [inputSpec] before execution.
 * - Enforces a bounded [inferenceTimeoutMs] so stalled runs terminate cleanly.
 * - Never fabricates scores when the ONNX asset is absent or initialization fails.
 */
class OnnxAasistVoiceInferenceEngine(
    private val sessionFactory: OnnxSessionFactory,
    private val dispatchers: DispatcherProvider,
    override val inputSpec: AntiSpoofingModelInputSpec = DocumentedModelProfiles.AASIST_LA_16KHZ,
    override val modelMetadata: InferenceModelMetadata = AASIST_DEFAULT_METADATA,
    private val inferenceTimeoutMs: Long = DEFAULT_INFERENCE_TIMEOUT_MS
) : VoiceInferenceEngine {

    private val sessionMutex = Mutex()

    @Volatile
    private var cachedSession: OnnxSessionRunner? = null

    private val _readinessState = MutableStateFlow(ModelReadinessState.NOT_LOADED)
    override val readinessState: StateFlow<ModelReadinessState> = _readinessState.asStateFlow()

    override suspend fun initialize() {
        ensureSessionLoaded()
    }

    override suspend fun evaluate(input: VoiceInferenceInput): VoiceInferenceOutput =
        withContext(dispatchers.default) {
            currentCoroutineContext().ensureActive()

            val batch = input.tensorBatch
            if (batch.isReleased) {
                throw InferenceExecutionException("Cannot run inference on already-released temporary audio buffers.")
            }
            if (batch.modelSpec.modelId != inputSpec.modelId) {
                throw InferenceExecutionException(
                    "Preprocessed tensors were prepared for '${batch.modelSpec.modelId}', but engine expects '${inputSpec.modelId}'."
                )
            }
            if (batch.segments.isEmpty()) {
                throw InferenceExecutionException("No preprocessed audio segments were provided for inference.")
            }

            try {
                withTimeout(inferenceTimeoutMs) {
                    val session = ensureSessionLoaded()
                    val expectedShape = inputSpec.expectedSegmentShape
                    val expectedLongShape = LongArray(expectedShape.size) { idx -> expectedShape[idx].toLong() }
                    val startNanos = System.nanoTime()

                    val segmentLogits = ArrayList<FloatArray>(batch.segments.size)
                    for (segment in batch.segments) {
                        currentCoroutineContext().ensureActive()
                        if (!segment.shape.contentEquals(expectedShape)) {
                            throw InferenceExecutionException(
                                "Segment ${segment.segmentIndex} shape ${segment.shape.contentToString()} does not match required ${expectedShape.contentToString()}."
                            )
                        }
                        val rawLogits = try {
                            session.runSingleSegment(segment.values, expectedLongShape)
                        } catch (timeout: TimeoutCancellationException) {
                            throw timeout
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (known: VoiceInferenceException) {
                            throw known
                        } catch (error: Exception) {
                            throw InferenceExecutionException(
                                message = "ONNX Runtime inference failed on segment ${segment.segmentIndex}: ${error.message}",
                                cause = error
                            )
                        }
                        segmentLogits.add(rawLogits)
                    }

                    val latencyMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
                    AasistOutputInterpreter.interpretBatch(
                        segments = batch.segments,
                        rawLogitsPerSegment = segmentLogits,
                        modelMetadata = modelMetadata,
                        inferenceLatencyMs = latencyMs
                    )
                }
            } catch (timeout: TimeoutCancellationException) {
                throw InferenceExecutionException(
                    message = "Voice analysis timed out after ${inferenceTimeoutMs / 1_000L} seconds. Try a shorter audio clip or retry.",
                    cause = timeout
                )
            }
        }

    override fun release() {
        val toClose = cachedSession
        cachedSession = null
        runCatching { toClose?.close() }
        _readinessState.value = ModelReadinessState.NOT_LOADED
    }

    private suspend fun ensureSessionLoaded(): OnnxSessionRunner {
        cachedSession?.let { return it }

        return sessionMutex.withLock {
            cachedSession?.let { return@withLock it }
            _readinessState.value = ModelReadinessState.LOADING

            withContext(dispatchers.io) {
                try {
                    val created = sessionFactory.createSession(modelMetadata.assetPath)
                    cachedSession = created
                    _readinessState.value = ModelReadinessState.READY
                    created
                } catch (missing: ModelAssetMissingException) {
                    _readinessState.value = ModelReadinessState.ASSET_MISSING
                    throw missing
                } catch (unsupported: UnsupportedInferenceDeviceException) {
                    _readinessState.value = ModelReadinessState.UNSUPPORTED_DEVICE
                    throw unsupported
                } catch (initFailed: ModelInitializationException) {
                    _readinessState.value = ModelReadinessState.INITIALIZATION_FAILED
                    throw initFailed
                } catch (cancel: CancellationException) {
                    _readinessState.value = ModelReadinessState.NOT_LOADED
                    throw cancel
                } catch (error: Exception) {
                    _readinessState.value = ModelReadinessState.INITIALIZATION_FAILED
                    throw ModelInitializationException(
                        message = error.message ?: "Failed to initialize anti-spoofing model.",
                        cause = error
                    )
                }
            }
        }
    }

    companion object {
        const val DEFAULT_ASSET_PATH = "models/aasist.onnx"
        const val DEFAULT_INFERENCE_TIMEOUT_MS = 45_000L

        val AASIST_DEFAULT_METADATA = InferenceModelMetadata(
            modelId = DocumentedModelProfiles.AASIST_LA_16KHZ.modelId,
            modelName = "AASIST (ASVspoof 2019 LA)",
            sourceRepository = "github.com/clovaai/aasist",
            license = "MIT License (NAVER Corp.)",
            runtimeName = "ONNX Runtime Mobile (1.22.0)",
            assetPath = DEFAULT_ASSET_PATH,
            trainingDataset = "ASVspoof 2019 Logical Access (LA)",
            knownLimitations = "Trained on ASVspoof 2019 LA; raw logits are uncalibrated and accuracy may shift on modern neural TTS, heavy VoIP/cellular compression, or noisy audio."
        )
    }
}
