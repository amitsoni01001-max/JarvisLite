# JarvisLite v4.1

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3, light mode)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` MIC source + mean-calibrated RMS hysteresis VAD + soft-speech auto-gain -> Gemini multimodal WAV audio), multi-model failover across Flash-Lite/Flash models, a magnetic edge-snapping **Floating Jarvis Command HUD**, and a **built-in interactive User Guide**.

## What's New in v4.1
- **Automatic Multi-Model Failover (HTTP 503 / 429 / 5xx / 404)**:
  - Fails over instantly across **`gemini-3.1-flash-lite`**, **`gemini-3.5-flash-lite`**, **`gemini-3.6-flash`**, **`gemini-3.8-flash`**, and **`gemini-2.5-flash-lite`** whenever a model returns `HTTP 503 (UNAVAILABLE: high demand)`, `429`, `500`, `502`, `504`, or `404`.
  - Retired `404` models migrate to Flash-Lite first (instead of heavy `gemini-3.8-flash`) so peak-hour traffic won't stall voice commands.
  - Sticky healthy session model avoids wasting time re-hitting an overloaded model on follow-up commands.
  - Snappier OkHttp timeouts (`10s` connect / `18s` read / `15s` write) and clear Hinglish speech on temporary server busy errors.
  - Enabled `thinkingLevel: "minimal"` on `gemini-3.6-flash` alongside `3.5/3.1 Flash-Lite`.
- **Cleaner RMS Voice VAD & Empty-Noise Filtering**:
  - Replaced spike-prone `peakSustain` with mean-calibrated pure RMS hysteresis VAD requiring 2 consecutive loud chunks (~128ms) before speech onset, 950ms silent tail cutoff, and 8s cap (eliminates 5.7s fan-noise captures).
  - Updated audio prompt & parser so silence/noise-only audio (`transcript: ""`, `action: "none"`, `spoken_reply: ""`) quietly retries Auto-Listen instead of polluting chat with `YOU: (Voice command)`.
- **UI & Overlay Polish**:
  - Fixed TopAppBar `"v..."` truncation by removing the cramped version pill from `HomeScreen` (version displayed cleanly as **`Settings · v4.1`**).
  - Hid the duplicate dark floating overlay status pill while JarvisLite's own UI is visible so it never overlaps the Home Arc-Reactor Orb.
  - Updated Settings model presets to `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`, `gemini-3.6-flash`, and `gemini-3.8-flash`.

## Build APK via GitHub Actions
Push to `main` / `master` (or run `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps (SBI YONO, HDFC, ICICI, Axis, Kotak, BoB, PNB, Canara, Union Bank, IDFC FIRST, IndusInd, RBL).
- **Mandatory Confirmation Cards** (in-app and over-app): Required for `screen_action`, `make_call`, `send_whatsapp`, opening sensitive apps, and sensitive intent keywords.
- **Emergency Stop / Kill Switch**: Red stop button (or 0.75s long-press on Floating Orb / `KILL` in HUD) cancels audio capture, speech recognition, HTTP calls, TTS, hands-free loop, pending confirmations, AudioFocus, WakeLock, and turns off the flashlight.
- **Zero Hardcoded Secrets**: API keys are stored locally via `EncryptedSharedPreferences`.
