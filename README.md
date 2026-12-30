# JarvisLite v8.0 — Apple-Clean J.A.R.V.I.S. HUD + Custom Rules + 5-Color Live Orb

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` MIC source + mean-calibrated RMS hysteresis VAD + auto-gain -> Gemini multimodal WAV audio + live Screen Cast vision) with multi-model failover across Flash-Lite/Flash models.

## What's New in v8.0
- **Apple-Clean Home Screen + Exact Central Arc Reactor**:
  - Preserves the **exact 10-layer Gold-and-Cyan Arc Reactor** as the clean sole centerpiece with a minimal Apple Dynamic Island status pill at top and a single **`⌃ Controls`** pill at bottom.
  - Tap **`⌃ Controls`** to open the frosted-glass **Apple iOS Control Center + Google Gemini Ask Pill** sheet (`Screen Cast`, `Background Orb`, `Auto-Listen`, `Voice Sound`, `Custom Instructions`, `Permissions`, `Chat & Telemetry`, `Settings`, `Guide`, `Kill Switch`), and tap **`Minimize ⌄`** anytime.
- **Unmistakable 5-Color Live Background Orb & HUD Status**:
  - **Cyan / Gold**: Ready (`IDLE`)
  - **Neon Green**: Listening / Hearing your voice (`LISTENING` / `HEARING`)
  - **Vibrant Orange**: Thinking / Processing with Gemini (`PROCESSING`)
  - **Electric Purple**: Speaking / Outputting reply (`SPEAKING`)
  - **Crimson Red**: Stopped / Banking Shield / Error (`STOPPED` / `ALERT`)
- **Gemini-Style Custom Instructions ("Saved Rules")**:
  - Dedicated **`Custom Instructions`** screen (`Controls → Custom Instructions` or `Settings → Custom Instructions`) to add, edit, toggle, delete, and persist personal rules inside `EncryptedSharedPreferences`. Rules actively guide Gemini on every voice, text, and Screen Cast command while preserving safety guardrails.

## Live Screen Cast (Gemini Vision + Full Screen Control, 18 Actions)
- Uses Android Accessibility `canTakeScreenshot="true"` (API 30+, downscaled JPEG) + normalized `0..1000` interactive UI element map sent multimodally to Gemini — **no disruptive MediaProjection "Start recording?" popup**.
- Supports **direct on-screen actions**: `tap_id`, `tap_xy`, `long_press_xy`, `click_text` (with gesture fallback), `type_text` / `type_into` (with optional `|enter`), `scroll_down/up`, `swipe_left/right`, `go_back`, `go_home`, `open_recents`, `open_notifications`, and `open_quick_settings`.
- Auto-collapses the Floating HUD right before `Speak` / `Scan` so Jarvis never blocks its own screenshot.
- **18 Total Actions**: `screen_cast`, `open_camera`, `media_control`, `navigate_maps`, `quick_note`, `device_status`, `open_app`, `play_youtube`, `set_timer`, `set_alarm`, `adjust_volume`, `toggle_flashlight`, `search_web`, `make_call`, `send_whatsapp`, `open_settings`, `screen_action`, and `none`.

## Build APK via GitHub Actions
Push to `main` (or trigger `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps. ALL screenshots, UI reading, typing, taps, and gestures are **unconditionally hard-blocked** inside blocked apps — even when Screen Cast is ON.
- **Mandatory Confirmation Cards** (in-app and over-app): Sensitive target labels (`pay`, `buy now`, `place order`, `checkout`, `purchase`, `confirm payment`, `delete`, `uninstall`, `reset`, `factory reset`, `format`, `otp`, `password`, `pin`, etc.) and Gemini's `sensitive_target: true` flag **ALWAYS** ask confirmation even in Screen Cast mode. Calls, WhatsApp, opening sensitive apps, and `low` voice-confidence commands also always confirm.
- **Emergency Stop / Kill Switch**: Center `⏻` power icon, red stop button inside Command Deck (or 0.75s long-press on Floating Orb / `KILL` in HUD) disables Screen Cast, clears cached snapshots, and cancels audio capture, HTTP calls, TTS, Auto-Listen, pending actions, AudioFocus, WakeLock, and flashlight.
- **Zero Hardcoded Secrets**: API keys are stored locally via `EncryptedSharedPreferences`.
