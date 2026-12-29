# JarvisLite

Personal voice-controlled Native Android AI Assistant built with **Kotlin** and **Jetpack Compose (Material 3, light mode)**. JarvisLite listens to Hindi, Hinglish, and English voice commands, sends them to the online **Gemini REST API**, parses strict JSON actions, enforces hardcoded safety guardrails, speaks replies aloud with Android `TextToSpeech`, and executes actions directly on the device.

## Tech Stack
- **Language & Build**: Kotlin 2.0.21, Gradle 8.8, AGP 8.5.2, Java 17
- **UI**: Jetpack Compose (BOM `2024.06.00`, Material 3 light mode)
- **SDK Targets**: `compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`
- **Networking**: OkHttp 4.12.0 (`x-goog-api-key` header, no API key hardcoded anywhere)
- **Storage**: `EncryptedSharedPreferences` (`androidx.security:security-crypto:1.1.0-alpha06`)
- **Voice**: Android `SpeechRecognizer` (`hi-IN`, `en-IN`) + `TextToSpeech`

## Build APK via GitHub Actions
Push this repository to GitHub (branches `main` or `master`, or trigger **workflow_dispatch** from the Actions tab):
1. Workflow [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) runs `chmod +x gradlew`, `./gradlew testDebugUnitTest --stacktrace`, and `./gradlew assembleDebug --stacktrace` on `ubuntu-latest` with Temurin JDK 17.
2. Download **`JarvisLite-debug-apk`** from the workflow run's **Artifacts** section (`app/build/outputs/apk/debug/app-debug.apk`).

## First-Time Device Setup
1. Install `app-debug.apk` on Android 8.0+ (API 26+).
2. Open **Settings** (gear icon):
   - Paste your Gemini API key (saved locally via `EncryptedSharedPreferences`).
   - Edit the model name anytime (default: `gemini-2.5-flash`).
   - Tap **Test API** to verify connectivity immediately.
3. On the **Home** screen:
   - Grant **Microphone** permission (or tap **Settings** on the badge).
   - Enable **JarvisLite Screen Control** under Android **Accessibility Settings** to unlock `screen_action`.

## Supported Actions & Voice Examples
| Action | Target Example | Voice Command Example |
|---|---|---|
| `open_app` | `YouTube`, `yt`, `WhatsApp` | *"YouTube kholo"* / *"Open WhatsApp"* |
| `set_timer` | `300\|Chai`, `5m`, `1h 30m` | *"5 minute ka timer lagao chai ke liye"* |
| `adjust_volume` | `up`, `down`, `mute`, `unmute`, `set:50` | *"Volume thoda kam karo"* / *"Mute media"* |
| `toggle_flashlight` | `on`, `off`, `toggle` | *"Torch jalao"* / *"Flashlight off"* |
| `search_web` | `weather in Mumbai` | *"Google par Mumbai weather search karo"* |
| `screen_action` | `click_text:Play`, `scroll_down`, `scroll_up`, `go_back`, `go_home` | *"Neeche scroll karo"* / *"Go back"* |
| `none` | `""` | General Hindi / Hinglish / English Q&A |

## Safety Guardrails
- **Hardcoded Sensitive App Blocklist**: `PhonePe`, `Google Pay`, `Paytm`, `BHIM UPI`, `CRED`, `BharatPe`, `MobiKwik`, `Freecharge`, `Groww`, `Zerodha Kite`, and major Indian banking apps (`SBI YONO`, `HDFC`, `ICICI`, `Axis`, `Kotak`, `Bank of Baroda`, `PNB`, `Canara`, `Union Bank`, `IDFC FIRST`, `IndusInd`, `RBL`). When any blocked package is in the foreground, `MyControlAccessibilityService` immediately ignores all screen reading and click actions.
- **On-Screen Confirmation Dialog**: Required before executing any `screen_action`, opening sensitive/banking/system apps, or commands mentioning sensitive intents (`pay`, `transfer`, `upi`, `otp`, `delete`, etc.).
- **Emergency Stop / Kill Switch**: Instantly cancels active voice recognition, Gemini HTTP calls, TTS speech, pending confirmation dialogs, and turns off the flashlight if active.
- **Zero Hardcoded Secrets**: No API key is committed in source code.
