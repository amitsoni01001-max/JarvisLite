# JarvisLite v6.0 — J.A.R.V.I.S Mark-85 Live Screen Cast

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` MIC source + mean-calibrated RMS hysteresis VAD + auto-gain -> Gemini multimodal WAV audio + live Screen Cast vision) with multi-model failover across Flash-Lite/Flash models.

## What's New in v6.0 (Live Screen Cast · Vision + Direct Tap)
- **Live Screen Cast (Gemini Vision + Full Screen Control)**:
  - Uses Android Accessibility `canTakeScreenshot="true"` (API 30+, downscaled JPEG) + normalized `0..1000` interactive UI element map sent multimodally to Gemini — **no disruptive MediaProjection "Start recording?" popup**.
  - Supports **direct on-screen actions**: `tap_id`, `tap_xy`, `long_press_xy`, `click_text` (with gesture fallback), `type_text` / `type_into` (with optional `|enter`), `scroll_down/up`, `swipe_left/right`, `go_back`, `go_home`, `open_recents`, `open_notifications`, and `open_quick_settings`.
  - Auto-collapses the Floating HUD right before `Speak` / `Scan` so Jarvis never blocks its own screenshot.
- **Holographic Cyan Stark Tap Reticle**:
  - Expanding ripple + contracting 4-corner targeting brackets + center lock dot flash live over every screen tap executed by Accessibility.
- **1-Tap Screen Cast Controls Everywhere**:
  - Toggle via Home `LIVE SCREEN CAST · VISION` card, Status badge (`Cast LIVE` / `Cast Off`), Settings, User Guide, Floating Orb/HUD (`Cast` & `Scan`), persistent notification, or voice (`"screen cast on karo"` / `"screen cast band karo"`).
- **18 Total Actions & Mark-85 Stark HUD**:
  - Adds **`screen_cast`** on top of v5.0's `open_camera`, `media_control`, `navigate_maps`, `quick_note`, `device_status`, `open_app`, `play_youtube`, `set_timer`, `set_alarm`, `adjust_volume`, `toggle_flashlight`, `search_web`, `make_call`, `send_whatsapp`, `open_settings`, `screen_action`, and `none`.
  - Keeps **Iron Man Mark-85 Stark HUD Dark Theme** (`#030914` + `#00E5FF` Arc-Reactor cyan) + 1-tap Light Mode switch + Smart Voice-Confidence Confirmation.

## Build APK via GitHub Actions
Push to `main` (or trigger `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps. ALL screenshots, UI reading, typing, taps, and gestures are **unconditionally hard-blocked** inside blocked apps — even when Screen Cast is ON.
- **Mandatory Confirmation Cards** (in-app and over-app): Sensitive target labels (`pay`, `buy now`, `place order`, `checkout`, `purchase`, `confirm payment`, `delete`, `uninstall`, `reset`, `factory reset`, `format`, `otp`, `password`, `pin`, etc.) and Gemini's `sensitive_target: true` flag **ALWAYS** ask confirmation even in Screen Cast mode. Calls, WhatsApp, opening sensitive apps, and `low` voice-confidence commands also always confirm.
- **Emergency Stop / Kill Switch**: Red stop button (or 0.75s long-press on Floating Orb / `KILL` in HUD) disables Screen Cast, clears cached snapshots, and cancels audio capture, HTTP calls, TTS, Auto-Listen, pending actions, AudioFocus, WakeLock, and flashlight.
- **Zero Hardcoded Secrets**: API keys are stored locally via `EncryptedSharedPreferences`.
