# VoiceTrust AI — Anti-Spoofing Model Card & Evaluation Report

## 1. Candidate Model Evaluation

| Criterion | **AASIST / AASIST-L (Selected)** | **Wav2Vec2-Base / XLSR-53 Anti-Spoofing** |
| :--- | :--- | :--- |
| **Source** | `clovaai/aasist` (Jung et al., ICASSP 2022, NAVER Corp.) | Facebook `wav2vec2` / `xlsr-53` + downstream spoof head (e.g., Tak et al., Odyssey 2022) |
| **License** | **MIT License** (permissive, commercial-compatible with attribution) | Base encoder MIT/permissive; many fine-tuned ASVspoof checkpoints are **CC-BY-NC-SA-4.0** (non-commercial) |
| **Parameter Count** | **~297.9K** (AASIST) / **~85.3K** (AASIST-L) | ~95M (Base) / ~317M (XLSR-53) |
| **Mobile Footprint** | **~1.2 MB** FP32 ONNX (~0.35 MB for AASIST-L) | ~360 MB–1.2 GB FP32 (~95–350 MB INT8 quantized) |
| **Input Spec** | 16 kHz Mono float32 PCM `[-1, 1]`, `[1, 64600]` (~4.04s), repeat-padded | 16 kHz Mono float32, zero-mean/unit-variance, `[1, 64000]`, zero-padded |
| **Output Spec** | `[1, 2]` raw binary logits: `output[0][0]` = spoof logit, `output[0][1]` = bona fide logit | `[1, 2]` binary logits |
| **Android Runtime** | **ONNX Runtime Mobile** (`com.microsoft.onnxruntime:onnxruntime-android:1.22.0`) | ONNX Runtime Mobile (requires INT8/Q4 quantization & high RAM) |
| **Decision** | **Selected for on-device Android deployment** | **Deferred** (too large for default APK bundle; license varies per checkpoint) |

## 2. Selected Model Specification (`aasist-la-16k`)

- **Model Name:** AASIST (Audio Anti-Spoofing using Integrated Spectro-Temporal Graph Attention Networks)
- **Repository:** `https://github.com/clovaai/aasist`
- **License:** MIT License — Copyright (c) 2021-present NAVER Corp.
- **Training Dataset:** ASVspoof 2019 Logical Access (LA)
- **Android Asset Path:** `app/src/main/assets/models/aasist.onnx`
- **Inference Runtime:** ONNX Runtime Mobile (`onnxruntime-android:1.22.0`) executing off the main thread (`Dispatchers.Default`) with lazy, single-session `Mutex`-guarded initialization.
- **Required Input Tensor:** `float32`, shape `[1, 64600]` (16,000 Hz, Mono, PCM16 scaled to `[-1.0, 1.0]`, repeat-padded if shorter than 64,600 samples).
- **Raw Output Tensor:** `float32`, shape `[1, 2]`:
  - Index `0`: `spoofLogit`
  - Index `1`: `bonaFideLogit`
  - `logitMargin = spoofLogit - bonaFideLogit` (positive values indicate stronger synthetic/spoof activation relative to bona fide speech).

## 3. Exporting & Bundling the ONNX Asset

Because this build workspace does not contain PyTorch or the pretrained `.pth` checkpoint, the `.onnx` asset is not checked into `app/src/main/assets/models/aasist.onnx` yet. To bundle real weights on a workstation with Python + PyTorch:

1. Obtain the official `AASIST.pth` (or `AASIST-L.pth`) checkpoint from `clovaai/aasist` (MIT License).
2. Run `python3 tools/export_aasist_onnx.py --checkpoint path/to/AASIST.pth --output app/src/main/assets/models/aasist.onnx`.
3. Rebuild in Android Studio. `OnnxAasistVoiceInferenceEngine` automatically detects `models/aasist.onnx`, initializes the `OrtSession` once, and runs real on-device inference.

## 4. Known Limitations & Calibration Warning

- **Uncalibrated Raw Logits:** AASIST outputs raw neural network logits trained on ASVspoof 2019 LA. Neither the raw logit nor its softmax ratio is a calibrated real-world probability of fraud. VoiceTrust AI explicitly labels scores as uncalibrated acoustic model signals.
- **Domain Shift:** ASVspoof 2019 LA predates several modern zero-shot neural voice cloners and heavy VoIP/cellular codecs (AMR-NB, Opus, WhatsApp/Telegram re-encoding). Real-world accuracy can degrade on heavily compressed or noisy recordings.
- **Short or Silent Clips:** Clips shorter than 4.04 seconds are repeat-padded per AASIST documentation; silence or non-speech audio can trigger unpredictable logits.
- **Not Proof of Authenticity:** A low synthetic signal never guarantees a caller is genuine. Always verify urgent financial or personal requests out-of-band using a trusted saved number.

## 5. Risk Scoring Bands & Evaluation Evidence (Phase 10)

- **Benchmark Evidence (`clovaai/aasist` on ASVspoof 2019 LA):** Official evaluation reports **EER ≈ 0.83%** and **min t-DCF ≈ 0.0275** (AASIST-L: EER ≈ 0.99%, min t-DCF ≈ 0.0309). Importantly, ASVspoof evaluation computes *a posteriori* (oracle) operating thresholds on the benchmark test set and does **not** publish calibrated probabilities for out-of-domain real-world phone or messaging audio.
- **Conservative Operational Bands (Uncalibrated):** Rather than forcing a binary verdict near the 0.0 logit boundary, `RiskAssessmentEngine` maps `logitMargin = spoofLogit - bonaFideLogit` using explicit, conservative engineering bands (documented as uncalibrated operational thresholds, NOT scientifically validated fraud-probability cutoffs):
  - **Inconclusive:** Processed duration `< 1.0 s`, OR `|peakLogitMargin| < 0.75` (low-confidence ambiguity zone), OR multi-segment strong disagreement without clear high-risk dominance.
  - **Low Risk:** `peakLogitMargin <= -0.75` (bona-fide logit dominates; explicitly notes this does not prove authenticity).
  - **Suspicious:** `0.75 <= peakLogitMargin < 2.25` (moderate synthetic-speech signal; independent verification recommended).
  - **High Risk:** `peakLogitMargin >= 2.25` (strong synthetic-speech signal; explicitly notes this does not prove fraud).

