# JarvisLite v7.0 — J.A.R.V.I.S. Mark-85 Gold-Cyan Arc Reactor HUD

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` MIC source + mean-calibrated RMS hysteresis VAD + auto-gain -> Gemini multimodal WAV audio + live Screen Cast vision) with multi-model failover across Flash-Lite/Flash models.

## What's New in v7.0 (Full-Screen Gold-Cyan HUD & Minimized Command Deck)
- **Full-Screen Iron Man Arc Reactor HUD**:
  - Pure reference midnight-navy (`#020711`), electric ice-cyan (`#4CEEFF`), and brushed champagne-gold (`#F3CE7A` / `#D6A856`) HUD with live ticking clock, 10-layer notched **Giant Arc Reactor**, top Voice Link radar & mini triangular Vision Core, center `⏻` Kill Switch, bottom segmented Core Stability bar, live gold Energy Output chart, and Diagnostics radar.
- **Minimized On-Demand Command Deck**:
  - All controls, status badges, Screen Cast toggle, text command box, quick commands, chat history, and telemetry logs stay tucked inside a sleek slide-up **`▲ COMMAND DECK`** drawer (`CONTROLS` | `CHAT` | `TELEMETRY`).
- **Matching Background Orb, HUD, Tap Reticle & App Icon**:
  - Restyled `JarvisMiniOrbView` (60dp Gold-and-Cyan notched Arc Reactor floating icon), `buildHudPanel`, gold-bracketed `StarkTapReticleView`, and adaptive launcher icon (`ic_launcher_foreground.xml` / `ic_launcher_background.xml`).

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
