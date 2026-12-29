# JarvisLite v2.0

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3, light mode)**. Supports Hindi (Devanagari), Hinglish, and English voice commands with an **animated Jarvis Voice Orb**, **Floating Orb overlay over other apps**, **instant <20ms local fast-path commands**, and the online **Gemini REST API** (`thinkingBudget = 0` on `gemini-2.5-flash` for low latency).

## What's New in v2.0
- **Fixed Voice Recognition**: Fresh per-session `SpeechRecognizer` (eliminates `cancel()` + `startListening()` `ERROR_CLIENT`/`ERROR_RECOGNIZER_BUSY` races), live RMS audio level animation, and a 1-tap **Google Mic popup** fallback.
- **Fixed Hindi / Devanagari Execution**: Translates Hindi app names (`यूट्यूब`, `व्हाट्सएप`, `सेटिंग्स`, etc.), Hindi digits (`०-९`), and Hindi duration/time units (`मिनट`, `घंटा`, `सुबह 7 बजे`) before matching/parsing.
- **Floating Jarvis Orb Overlay (`JarvisOverlayService`)**: Draggable 58dp orb over other apps with auto-hiding status pill, over-app confirmation card, and Android 14 `specialUse|microphone` foreground service support.
- **Targeted Accessibility Control**: `MyControlAccessibilityService` inspects the topmost non-JarvisLite app window so `scroll_down`, `scroll_up`, and `click_text` operate on the real underlying app while keeping the hardcoded Banking/UPI Blocklist strictly enforced.
- **Hybrid Fast Brain**: Instant on-device parser (`LocalCommandParser`) handles common commands in <20ms (even offline or before adding an API key). Gemini REST API handles complex commands, Q&A, and 4-turn follow-up conversation memory.
- **12 Real Device Actions**: `open_app`, `play_youtube`, `set_timer`, `set_alarm`, `adjust_volume`, `toggle_flashlight`, `search_web`, `make_call`, `send_whatsapp`, `open_settings`, `device_status` (battery/time), and `screen_action`.
- **Upgraded UI**: Holographic animated `JarvisVoiceOrb`, compact interactive status pills (`Mic`, `A11y`, `Orb`, `Contacts`), **Auto-Listen** hands-free toggle, 1-tap quick action chips, scrollable stage, and expandable **Live Debug Console**.

## Build APK via GitHub Actions
Push to `main` / `master` (or run `workflow_dispatch`): [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs unit tests + `./gradlew assembleDebug` on Temurin JDK 17 and uploads **`JarvisLite-debug-apk`** (`app/build/outputs/apk/debug/app-debug.apk`).

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: PhonePe, Google Pay, Paytm, BHIM UPI, CRED, BharatPe, MobiKwik, Freecharge, Groww, Zerodha Kite, and major Indian banking apps (SBI YONO, HDFC, ICICI, Axis, Kotak, BoB, PNB, Canara, Union Bank, IDFC FIRST, IndusInd, RBL).
- **Mandatory Confirmation Dialogs** (in-app AND over-app floating card): Required before `screen_action`, `make_call`, `send_whatsapp`, opening sensitive apps, or sensitive intent keywords.
- **Emergency Stop / Kill Switch**: Red stop button (and long-press on the floating orb) cancels speech, HTTP calls, TTS, hands-free loop, pending confirmations, and turns off the flashlight.
- **Zero Hardcoded Secrets**: API keys are entered in Settings and stored via `EncryptedSharedPreferences`.
