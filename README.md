# JarvisLite v5.0 — J.A.R.V.I.S Mark-85 HUD

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` MIC source + mean-calibrated RMS hysteresis VAD + auto-gain -> Gemini multimodal WAV audio) with multi-model failover across Flash-Lite/Flash models.

## What's New in v5.0
- **Iron Man Mark-85 Stark Holographic HUD**:
  - Default **Stark HUD Dark Theme** (`#030914` obsidian + `#00E5FF` Arc-Reactor neon cyan) with animated blueprint grid, sweeping scan-line, corner targeting brackets, 6-coil mechanical `172.dp` Arc-Reactor core, live `BAT XX%` telemetry, and **`J.A.R.V.I.S TELEMETRY`** console.
  - 1-tap **Light / Stark HUD** theme switch in the TopAppBar and Settings (`Settings · v5.0`).
  - Upgraded **Floating Mark-85 Orb** (6-coil Arc-Reactor canvas) & **`J.A.R.V.I.S · MK-85`** dark-glass Command HUD with `Play/‖` and `Next ⏭` controls.
- **Smart Voice-Confidence Confirmation (No Repeated Popups)**:
  - One-time migration resets strict `confirm_all_actions` mode to `false` so safe apps (`Camera`, `YouTube`, `Torch`, `Media`, `Notes`, `scroll_down`/`go_back`/`go_home` outside blocked apps) execute immediately without repeated Allow dialogs.
  - Gemini now returns `"confidence": "high" | "low"` so confirmation prompts appear ONLY when voice input is muffled/unclear OR when an action is genuinely sensitive (calls, WhatsApp, `click_text:`, banking/UPI apps, sensitive keywords).
  - Strict-mode confirmation cards include a 1-tap **`Allow & Stop Asking for Safe Apps`** / **`Allow Safe`** button.
- **4 New Advanced Device Actions (17 Total)**:
  - **`open_camera`**: Launch `photo`, `selfie` (front camera extras), or `video` mode.
  - **`media_control`**: Hardware media key events (`play_pause`, `play`, `pause`, `next`, `previous`, `stop`).
  - **`navigate_maps`**: Turn-by-turn Google Maps navigation (`google.navigation:` -> `geo:` -> web fallback).
  - **`quick_note`**: Local Stark Notes Vault (add/read/clear up to 20 voice notes) plus upgraded **`device_status`** (`date` and `system` Iron Man status briefing).

## Build APK via GitHub Actions
Push to `main` (or trigger `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps. ALL `screen_action` gestures (including scroll/back/home) are **hard-blocked** inside blocked apps.
- **Mandatory Confirmation Cards** (in-app and over-app): Required for `click_text:`, `make_call`, `send_whatsapp`, opening sensitive apps, sensitive intent keywords, and `low` voice-confidence commands.
- **Emergency Stop / Kill Switch**: Red stop button (or 0.75s long-press on Floating Orb / `KILL` in HUD) cancels audio capture, HTTP calls, TTS, Auto-Listen, pending actions, AudioFocus, WakeLock, and flashlight.
- **Zero Hardcoded Secrets**: API keys are stored locally via `EncryptedSharedPreferences`.
