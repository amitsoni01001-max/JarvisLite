# JarvisLite v9.4 — 3D Holographic Neural Core, 8 Processing Colors, Core Color Studio & Operating Manual

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3)**. Understands Hindi (Devanagari), Hinglish, and English voice commands in **both foreground and background** using direct microphone capture (`AudioRecord` + hardware `NoiseSuppressor`/`AcousticEchoCanceler` + DSP high-pass/FFT spectral subtraction -> on-device Voice Lock -> Gemini multimodal WAV audio + live Screen Cast vision).

## What's New in v9.4
- **3D Holographic Neural Sphere & Dual-Track Atomic Orbital Rings**: Replaced both the Home centerpiece (`StarkGiantArcReactor`) and the background floating mini orb (`JarvisMiniOrbView`) with a 3D Fibonacci neural sphere featuring curved glowing Bézier fibers, starburst synapse nodes, inner concentric shell, stardust, traveling synapse wave, and 3 tilted dual-track atomic orbital rings with orbiting photon beads (defaulting to Golden-Amber sphere + Coral-Red orbits matching the reference artwork).
- **8 Unmistakably Distinct Live Processing-Stage Colors**: `JarvisEngine` now tracks live `JarvisProcessingStage` (`NONE`, `AUDIO_DECODING`, `SCREEN_SCANNING`, `AI_THINKING`, `EXECUTING_ACTION`) so you can tell at a glance what Jarvis is doing: `Ready` (Gold+Coral), `Listening` (Emerald+Aqua), `Voice AI` (Cyan+Cobalt), `AI Thinking` (Royal Violet+Magenta), `Screen Scan` (Plasma Teal+Gold + scan beam), `Executing / Multi-Step` (Orange+Amber), `Speaking` (Sky Blue+Ice), and `Shield / Stopped` (Crimson+Rose).
- **Core Design & Phase Color Studio**: New `CoreColorStudioScreen` (Controls → `Core Design & Phase Colors` or Settings) with a live animated 3D preview, **5 1-tap theme presets**, independent **Core Sphere** and **Orbital Rings** 16-color swatch pickers for every single stage, an 8-stage Hinglish/English color legend, and `Reset` — persisted in `EncryptedSharedPreferences` and synced live to the Floating Mini Orb & HUD chips!

## Earlier Highlights (v9.3)
- **3–12 Step Multi-Step Voice Commands**: Expanded `MultiStepCommandParser` and `ActionParser` cap from 6 to **12 steps**, added multi-clause reversed Hindi `"se pehle"` ordering, numbered list splitting (`1. ... 2. ... 3. ...`), typing-submit clause merging, **35s** max audio recording, `maxOutputTokens = 2048`, and automatic 1-time `850ms` retry for `SCREEN_ACTION` after app launch transitions.
- **Actionable Jarvis Operating Manual (with ON/OFF Toggle)**: New `JarvisOperatingManual` (`Controls` → `Operating Manual`, `Settings`, and `Instructions → Operating Manual` tab) with 5 bilingual chapters + customizable notes. When ON, enables smooth full non-financial control while **unconditionally excluding ALL banking/UPI apps AND money/payment/checkout websites**.
- **Real-Time Money/Payment Website Shield**: `SensitiveAppBlocklist` + `MyControlAccessibilityService` + `SafetyPolicy` + `ScreenRecordService` now detect and hard-block Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, NPCI, bank portals, `/checkout`/`/payment`/`/upi` URLs, and UPI PIN / CVV / card input screens — without false positives on Google Search or YouTube!
- **Stronger `"Hey Jarvis"` Wake-Word Activation**: Instant cloud `SpeechRecognizer` fallback when on-device ASR fails, 14s hung-session watchdog, faster `250ms` restart, all-hypothesis partial matching, broader Indian ASR variants (`"Hai Jarvis"`, `"हाय जार्विस"`, `"Jervis"`, Levenshtein `<= 1` fuzzy match), and patient silence extras.
- **Much Stronger Saved Custom Instructions Following**: Injected at the **very top** of `SYSTEM_PROMPT` + per-turn inline reminder, preserves Gemini's rule-following spoken reply instead of overwriting with hardcoded strings, Devanagari/2-word address name + language extraction, and stricter conditional/behavioral rule routing.
- **Natural, Simple Spoken Language**: Upgraded `TextToSpeechManager` (best local `hi-IN`/`en-IN` voice selection, natural `0.96f` rate, Hinglish detection, abbreviation cleanup) and added natural simple conversational Hindi/English formatters in `ShortReplyFormatter`.

## Earlier Highlights (v9.2)
- **Toggleable "Cancel Command" Button ON/OFF**: Flip **`Cancel Button`** in Controls or Settings (`Show "Cancel Command" Button`). When OFF, Cancel Command buttons are completely hidden across Home, Floating Orb, expanded HUD, and Notification.
- **Patient Long-Speech Capture (Up to 35s in v9.3)**: Fixed premature cutoff with configurable **`Speech Pause Patience`** (`Quick 1.1s` / `Normal 1.5s` / **`Long Speech 2.2s`** default, 2.5s start grace, live elapsed timer) so full multi-clause Hindi/Hinglish sentences are heard completely.
- **Multi-Step Sequential Command Queue & Smart Ordering**: Splits compound sentences (`"pehle ... phir ..."`, reversed `"YouTube kholne se pehle volume kam karo"`, and app-launch-before-tap timing) via `MultiStepCommandParser` and Gemini `"steps"` JSON schema, executing step-by-step with per-step `SafetyPolicy` checks and confirmation pause/resume.
- **`"Hey Jarvis"` Always-Ready Wake-Word**: Toggle **`Hey Jarvis`** ON to wake Jarvis automatically (in-app & over other apps) via API 31+ `OnDeviceSpeechRecognizer` standby (with instant cloud fallback, Voice Lock PCM handoff, and Direct Audio fallback).
- **Continuous Auto-Listen Overhaul**: Eliminated the 5-silent-try cutoff, stopped stealing exclusive AudioFocus on quiet retries (no repeated music pausing!), added automatic error recovery, Banking/UPI & Payment-site shield pause/resume, and automatic Floating Orb startup when overlay permission is granted.
- **Upgraded In-App Tap & Type System**: 900-node BFS + pure-Kotlin fuzzy & Devanagari UI synonym matcher (`ScreenTextMatcher`), clickable-ancestor priority, gesture fallback, `ACTION_FOCUS`/`ACTION_CLICK`/`ACTION_SET_TEXT` + **Clipboard `ACTION_PASTE` fallback**, auto-tap Search/Message box, Enter/Send button fallback, `type_into_label`, and Hindi verb-at-end commands (`"Subscribe dabao"`, `"Search me Arijit likho"`).
- **Zero Repeated Popups**: Monotonic `latestReplyId` shows each new result once (2.8s) on the Floating Orb.

## Earlier Highlights (v9.1)
- **Voice Screenshot (Zero-Popup via Accessibility)**:
  - Say `"screenshot lo"`, `"take a screenshot"`, or `"स्क्रीनशॉट लो"` (or tap **Screenshot** in Controls / Floating HUD). Captures full-resolution PNG directly to **`Pictures/JarvisLite`** in Gallery (API 30+; system screenshot fallback on API 28–29).
- **Voice Screen Recording (Android 14 Compliant + Auto-Stop Shield)**:
  - Say `"screen recording start karo"` / `"start screen recording"` to begin HD video-only MP4 recording saved to **`Movies/JarvisLite`** (keeps mic free so you can say `"screen recording band karo"` / `"stop recording"` anytime!).
  - Dedicated `ScreenRecordService` (`foregroundServiceType="mediaProjection"`) + transparent `ScreenRecordConsentActivity` + live **`● REC MM:SS`** badge on Home Dynamic Island, Floating Orb, HUD, and Notification.
  - **Banking/UPI Auto-Stop Shield**: Immediately stops & protects recording if PhonePe, GPay, Paytm, BHIM, or any blocked banking app opens. Hard-blocks screenshots and recording starts inside sensitive apps.

## What's New in v9.0
- **Fingerprint & Multi-User Passcode App Lock**:
  - Native Android `BiometricPrompt` fingerprint unlock (`USE_BIOMETRIC`, zero extra dependencies) + salted SHA-256 **Owner Passcode** + **Allowed People Passcodes** (add/pause/delete individual 4–8 digit passcodes for family or trusted users).
  - Guest unlocks restrict edits to App Lock/Voice Lock until Owner verifies via Fingerprint or Owner Passcode.
- **On-Device Voice Lock (Approved Speakers Only)**:
  - 3-sample voice enrollment extracts a 30-dim L2-normalized **MFCC + pitch (log-F0) + spectral centroid/rolloff** voiceprint stored locally in `EncryptedSharedPreferences`.
  - Rejects unrecognized speakers on-device **before** calling Gemini. Supports multiple approved speakers and `Relaxed` / `Balanced` / `Strict` sensitivity.
- **Hardware + DSP Noise Cancellation & Stray-Voice Rejection**:
  - Attaches Android `NoiseSuppressor` and `AcousticEchoCanceler`, runs a **120 Hz high-pass filter**, **512-pt FFT speech-band/ZCR VAD**, **overlap-add spectral subtraction**, and **near-field-only gain** (never amplifies distant TV/room chatter).
  - Optional **`"Jarvis"` Wake-Word Guard** for background Hands-Free Auto-Listen.
- **Personal Command Pattern Learning**:
  - Automatically learns repeated Hindi/Hinglish/English phrasing habits and recalls them in **<10 ms on-device** (still routed through `SafetyPolicy`). Includes Pin/Delete/Clear + manual **"+ Teach Pattern"**.
- **Turbo Speed Mode**:
  - Faster 32ms VAD chunk loop, 160ms calibration, 580ms end-of-speech cutoff, smart Screen Cast vision skipping on non-screen commands, downscaled 480px/Q55 screenshots, `maxOutputTokens = 1024` (prevents truncation on Gemini thinking models), OkHttp keep-alive pooling, and persona-safe `<20 ms` fast-path even when non-conflicting Custom Instructions are ON.
- **1-Tap Single-Command Cancel (`✕ Cancel Command` / Floating `✕ STOP`)**:
  - Stops ONLY the currently running, listening, thinking, or speaking command (leaving Screen Cast, Auto-Listen, Floating Orb & Flashlight active). Available on Home Screen, Control Center, Floating Orb chip, expanded HUD, and notification (`Cancel Cmd`).

## Earlier Highlights (v8.0)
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

## Live Screen Cast & Capture (Gemini Vision + Full Screen Control, 20 Actions)
- Uses Android Accessibility `canTakeScreenshot="true"` (API 30+, downscaled JPEG) + normalized `0..1000` interactive UI element map sent multimodally to Gemini — **no disruptive MediaProjection "Start recording?" popup** for Screen Cast vision or API 30+ screenshots.
- Supports **direct on-screen actions**: `tap_id`, `tap_xy`, `long_press_xy`, `click_text` (with gesture fallback), `type_text` / `type_into` (with optional `|enter`), `scroll_down/up`, `swipe_left/right`, `go_back`, `go_home`, `open_recents`, `open_notifications`, and `open_quick_settings`.
- Auto-collapses the Floating HUD right before `Speak` / `Scan` / `Screenshot` so Jarvis never blocks its own capture.
- **20 Total Actions**: `screen_cast`, `take_screenshot`, `screen_record`, `open_camera`, `media_control`, `navigate_maps`, `quick_note`, `device_status`, `open_app`, `play_youtube`, `set_timer`, `set_alarm`, `adjust_volume`, `toggle_flashlight`, `search_web`, `make_call`, `send_whatsapp`, `open_settings`, `screen_action`, and `none`.

## Build APK via GitHub Actions
Push to `main` (or trigger `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps. ALL screenshots, UI reading, typing, taps, and gestures are **unconditionally hard-blocked** inside blocked apps — even when Screen Cast is ON.
- **Mandatory Confirmation Cards** (in-app and over-app): Sensitive target labels (`pay`, `buy now`, `place order`, `checkout`, `purchase`, `confirm payment`, `delete`, `uninstall`, `reset`, `factory reset`, `format`, `otp`, `password`, `pin`, etc.) and Gemini's `sensitive_target: true` flag **ALWAYS** ask confirmation even in Screen Cast mode. Calls, WhatsApp, opening sensitive apps, and `low` voice-confidence commands also always confirm.
- **Emergency Stop / Kill Switch**: Center `⏻` power icon, red stop button inside Command Deck (or 0.75s long-press on Floating Orb / `KILL` in HUD) disables Screen Cast, clears cached snapshots, and cancels audio capture, HTTP calls, TTS, Auto-Listen, pending actions, AudioFocus, WakeLock, and flashlight.
- **Zero Hardcoded Secrets**: API keys are stored locally via `EncryptedSharedPreferences`.
