# JarvisLite v4.0

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3, light mode)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` MIC source + hysteresis VAD + soft-speech auto-gain -> Gemini multimodal WAV audio), fixed Android `SpeechRecognizer`, a magnetic edge-snapping **Floating Jarvis Command HUD**, and a **built-in interactive User Guide**.

## What's New in v4.0
- **2026 Gemini 404 Self-Healing & Model Upgrade**:
  - Updated default model from retired IDs to **`gemini-3.5-flash-lite`** (with **`gemini-3.8-flash`** and **`gemini-2.5-flash`** presets; removed retired `gemini-2.0-flash`).
  - Automatically detects HTTP 404 / `"no longer available"` responses, extracts the recommended replacement model ID, retries transparently, and persists the working model in `SecurePrefsManager`.
  - Sets `thinkingLevel: "minimal"` for `gemini-3.5-flash-lite*` / `3.1-flash-lite*`, `thinkingLevel: "low"` for `gemini-3.8-flash*` / `3.6-flash*`, and skips legacy `temperature` on Gemini 2.5 / 3.x models.
- **Voice Capture & VAD Fixes**:
  - Fixed start-beep poisoning mic noise-floor calibration (beep plays and settles 180ms *before* `AudioRecord` opens; skipped entirely on Auto-Listen retries).
  - Switched `DirectAudioRecorder` to prefer `AudioSource.MIC` first for stronger gain on Xiaomi HyperOS/MIUI, Realme, Vivo, and Samsung devices.
  - Added startup transient skip, minimum-floor ambient calibration, responsive hysteresis VAD, 250ms pre/post-roll trimming, gentle soft-speech auto-gain boost (`WavEncoder.normalizePcmForSpeech`), and immediate OS-zeroed background mic detection with 1-shot Android Speech fallback.
  - Smart local backup: if Gemini audio transcription returns `action: "none"` for a clear device command, `LocalCommandParser` executes it anyway.
- **Background Reliability & Floating Command HUD**:
  - Added `AudioFocusRequest` (pauses YouTube/music while recording, ducks during TTS) and short `PARTIAL_WAKE_LOCK` (`WAKE_LOCK` permission) during active voice/API calls.
  - Magnetic left/right edge-snapping Arc-Reactor orb (auto-dims to 45% inside JarvisLite Home) with persisted dock side and Y position.
  - Tap the **`HUD`** chip under the orb for an expandable 268dp dark-glass Command HUD: **Speak**, **Auto ON/OFF**, **Mute/Sound**, **KILL**, **Torch**, **Vol +**, **Vol -**, **Battery**, **Back**, **Home**, **Scroll ↓**, **Open App**, and **Hide Floating Orb**.
  - Live FGS microphone upgrade (`ACTION_REFRESH_FGS`), dynamic 3-action persistent notification (**Speak**, **Auto ON/OFF**, **Stop Orb**), **Background Health** chips in Settings, and a 1-tap **OEM Pop-up & Autostart Permissions** shortcut for Xiaomi/HyperOS/MIUI/other OEMs.
  - Compacted Home hero orb (`152dp`) and fixed TopAppBar badge spacing (`v4.0`).

## Build APK via GitHub Actions
Push to `main` / `master` (or run `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps (SBI YONO, HDFC, ICICI, Axis, Kotak, BoB, PNB, Canara, Union Bank, IDFC FIRST, IndusInd, RBL).
- **Mandatory Confirmation Cards** (in-app and over-app): Required for `screen_action`, `make_call`, `send_whatsapp`, opening sensitive apps, and sensitive intent keywords.
- **Emergency Stop / Kill Switch**: Red stop button (or 0.75s long-press on Floating Orb / `KILL` in HUD) cancels audio capture, speech recognition, HTTP calls, TTS, hands-free loop, pending confirmations, AudioFocus, WakeLock, and turns off the flashlight.
- **Zero Hardcoded Secrets**: API keys are stored locally via `EncryptedSharedPreferences`.
