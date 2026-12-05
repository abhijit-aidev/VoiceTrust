# VoiceTrust AI — Release Preparation & Audit Summary

**Application:** VoiceTrust AI (`DARK SIGNAL — VOICE SECURITY`)  
**Tagline:** *Don't Trust Every Voice. Verify It.*  
**Application ID:** `com.voicetrust.ai` (debug suffix: `.debug`)  
**Version:** `1.0.0` (`versionCode = 1`)  
**SDK Targets:** `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35` (Android 15)

---

## 1. Concise Google Play Store Listing (Truthful Copy)

### Short Description (80 chars max)
Verify suspicious audio on-device & spot voice-cloning scams calmly.

### Full Description
VoiceTrust AI helps you pause, verify, and make safer decisions when you receive an unexpected or urgent voice message or phone call.

**Key Capabilities**
- **On-Device Voice Lab:** Import supported audio recordings (WAV, MP3, M4A, AAC, FLAC) via Android's system file picker without broad storage permissions, preview playback, and run local ONNX Runtime anti-spoofing analysis using the AASIST architecture.
- **Explainable Risk Results:** Translates model scores into clear Low Risk, Suspicious, High Risk, or Inconclusive guidance with a visual Threat Meter and explicit model limitations.
- **Human Firewall & Family Safety:** Easy-to-read scam guides covering 6 common voice-cloning tactics, an interactive 5-step Emergency Action Checklist, and an optional Family Safe Word stored locally using Android Keystore encryption (AES-256-GCM).
- **Supported Call-State Awareness:** Optional, lifecycle-bound Android call-state detection that notifies you of call state while transparently respecting Android's security rules (third-party apps cannot capture live cellular call audio).
- **Quick Settings Tile & Local History:** User-added Quick Settings shortcut to Voice Lab and metadata-only local analysis history with search, filters, and one-tap data deletion.

**Important Limitations**
- VoiceTrust AI cannot prevent every scam and cannot record or analyze live cellular phone call audio.
- AI voice detection is only one signal and may produce false positives or false negatives—especially on compressed, short, or noisy recordings.
- Never make money transfers, banking changes, or OTP decisions based solely on an AI score. Always verify urgent requests by calling the person back on a saved trusted number.

---

## 2. Permission Declarations & Play Console Justifications

VoiceTrust AI declares **only two optional permissions** in `app/src/main/AndroidManifest.xml`:

| Permission | Required? | Justification | How Users Revoke |
| :--- | :--- | :--- | :--- |
| `android.permission.POST_NOTIFICATIONS` | Optional (Android 13+ / API 33+) | Displays privacy-safe notifications (`VISIBILITY_PRIVATE`, no filenames or sensitive audio content) when audio analysis finishes or protection state changes. | Android Settings → Apps → VoiceTrust AI → Notifications |
| `android.permission.READ_PHONE_STATE` | Optional (opt-in on Home) | Lifecycle-bound (`ON_START`/`ON_STOP`) call-state awareness (`IDLE`, `RINGING`, `OFFHOOK`) while the app is open. Never reads phone numbers, call logs, contacts, or live cellular call audio. | Android Settings → Apps → VoiceTrust AI → Permissions → Phone |

### Explicitly Excluded Permissions
- `INTERNET` — **Not declared** by VoiceTrust AI.
- `RECORD_AUDIO` — **Not declared** (Voice Lab uses Storage Access Framework file import).
- `READ_EXTERNAL_STORAGE` / `READ_MEDIA_AUDIO` — **Not declared** (uses Android SAF document picker).
- `READ_CALL_LOG`, `READ_CONTACTS`, `BIND_ACCESSIBILITY_SERVICE` — **Never requested**.

---

## 3. Privacy & Data Safety Disclosures

- **Audio Processing:** Selected audio files are decoded, resampled to 16 kHz mono, and evaluated locally on-device. Temporary PCM and float tensor arrays are zeroed and released in `finally` blocks after analysis completes, fails, or is cancelled. Raw audio files are not stored in history.
- **Local Persistence:**
  - Analysis report metadata (timestamp, privacy-safe label, risk tier, model score, status) is stored locally in AndroidX Room (`voicetrust_history.db`).
  - App preferences (theme, onboarding status, opt-in flags) are stored locally in AndroidX DataStore (`voicetrust_preferences`).
  - Optional Family Safe Word is encrypted at rest using Android Keystore (`AES/GCM/NoPadding`, 256-bit key) and stored in `voicetrust_safe_word`. Plaintext is masked by default and cleared when leaving Safety or backgrounding the app.
- **Backup & Transfer Exclusion:** `android:allowBackup="false"`, `res/xml/data_extraction_rules.xml` (API 31+), and `res/xml/backup_rules.xml` (API 26–30) exclude all local databases, DataStore preferences, and caches from cloud backups and device-to-device transfers.
- **Downloadable Fonts Disclosure:** Typography uses `androidx.compose.ui:ui-text-google-fonts` via Google Play Services (`com.google.android.gms.fonts`), which may fetch font files through Play Services if not already cached on the device.
- **User Deletion Controls:** Privacy Center provides confirmed deletion for Analysis History, Family Safe Word (including Android Keystore key removal), and Delete All Local App Data.

---

## 4. Model Attribution & Third-Party Licenses

| Component | License | Attribution / Notes |
| :--- | :--- | :--- |
| **AASIST** (`clovaai/aasist`) | MIT License | Copyright (c) 2021-present NAVER Corp. See `docs/AI_MODEL_CARD.md` and `tools/export_aasist_onnx.py`. |
| **ONNX Runtime Mobile** (`com.microsoft.onnxruntime:onnxruntime-android:1.22.0`) | MIT License | Copyright (c) Microsoft Corporation. |
| **AndroidX Jetpack** (Compose, Navigation, Room, DataStore, WorkManager, Lifecycle) | Apache License 2.0 | Copyright (c) The Android Open Source Project. |
| **Kotlin & Kotlinx Coroutines** | Apache License 2.0 | Copyright (c) JetBrains s.r.o. |

---

## 5. Release Build & Signing Checklist (Before Publishing)

1. **Bundled Model Asset Verified:** Official `clovaai/aasist` ASVspoof 2019 LA checkpoint (MIT License, 1.6 MB) is bundled at `app/src/main/assets/models/aasist.onnx` (SHA-256: `130e536266b7c537f9a13029e1612a9f392fd1cc827783683b6d1c062a3db5e1`). Re-export anytime via `python tools/export_aasist_onnx.py` if upgrading checkpoints.
2. **Configure Release Signing:** Provide keystore path and credentials via local environment variables or `keystore.properties` (never commit `.jks` files or passwords into version control).
3. **Verify Minified Release Build:** Run `./gradlew assembleRelease` and `./gradlew bundleRelease` in Android Studio / JDK 17+ to verify `app/proguard-rules.pro` keeps ONNX Runtime JNI classes, Room entities/DAOs, WorkManager worker, and Quick Settings `TileService`.
4. **Physical Device QA Matrix:** Test across Android 8.0 (API 26), Android 12 (API 31), Android 13 (API 33 `POST_NOTIFICATIONS`), and Android 14/15 (API 34–35 `TileService` `PendingIntent`) covering Dark/Light themes, TalkBack, 200% font scaling, permission revocation, and real AASIST ONNX inference latency.
