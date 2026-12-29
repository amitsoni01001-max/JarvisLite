# JarvisLite v3.0

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3, light mode)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` + adaptive VAD -> Gemini multimodal WAV audio), fixed Android `SpeechRecognizer`, a draggable **Floating Jarvis Orb**, and a **built-in interactive User Guide**.

## What's New in v3.0
- **Gemini Direct Audio (`DirectAudioRecorder` + `WavEncoder`)**: Captures 16kHz mono PCM WAV directly via `AudioRecord` with adaptive Voice Activity Detection (1.5s silence auto-stop) and sends it to Gemini `generateContent` (`inline_data` `audio/wav`). Works reliably in **both foreground AND background** (via `FOREGROUND_SERVICE_TYPE_MICROPHONE`), bypassing broken Android 12–14 `SpeechRecognizer` services!
- **Fixed `SpeechRecognizerManager`**: Explicitly prefers Google Speech Services (`com.google.android.tts` / `com.google.android.googlequicksearchbox`) over buggy `com.google.android.as`, removes premature silence extras, and adds a 4.5s readiness watchdog.
- **Background Floating Orb Stability Fixes**:
  - Replaced adaptive mipmap notification icon with pure monochrome vector [`ic_stat_jarvis.xml`](app/src/main/res/drawable/ic_stat_jarvis.xml) (prevents Android 14 `RemoteServiceException` crashes).
  - Added `"Speak"` and `"Stop Orb"` notification buttons.
  - Auto-starts Floating Orb immediately after granting `Display over other apps`.
  - Added `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + **BG OK / Battery Limit** pill so Xiaomi, Vivo, Oppo, Realme, and Samsung stop killing the background orb.
  - Red Floating Orb pill now surfaces exact errors in background (never fails silently).
- **Interactive In-App User Guide (`UserGuideScreen`)**: Tap the **Info (`i`)** icon on Home or **Guide** in Settings for a Hinglish/English toggle guide featuring a **Live 5-Step Setup Checklist**, 1-tap runnable commands, Android 13/14 `"Restricted setting"` help, voice/background troubleshooting, and safety guardrails.

## Build APK via GitHub Actions
Push to `main` / `master` (or run `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps (SBI YONO, HDFC, ICICI, Axis, Kotak, BoB, PNB, Canara, Union Bank, IDFC FIRST, IndusInd, RBL).
- **Mandatory Confirmation Cards** (in-app and over-app): Required for `screen_action`, `make_call`, `send_whatsapp`, opening sensitive apps, and sensitive intent keywords.
- **Emergency Stop / Kill Switch**: Red stop button (or 0.75s long-press on Floating Orb) cancels audio capture, speech recognition, HTTP calls, TTS, hands-free loop, pending confirmations, and turns off the flashlight.
- **Zero Hardcoded Secrets**: API keys are stored locally via `EncryptedSharedPreferences`.
