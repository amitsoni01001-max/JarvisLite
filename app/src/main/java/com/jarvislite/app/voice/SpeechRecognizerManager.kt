package com.jarvislite.app.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.concurrent.atomic.AtomicLong

/**
 * Main-thread-safe Android SpeechRecognizer wrapper supporting hi-IN and en-IN.
 *
 * v3.0 FIXES:
 * - Queries installed RecognitionService providers and prefers Google Speech Services
 *   (`com.google.android.tts` or `com.google.android.googlequicksearchbox`), avoiding
 *   buggy Android System Intelligence (`com.google.android.as`) whenever another exists.
 * - Removes premature silence extras that cut off Hindi/Hinglish commands on Android 12–14.
 * - Adds a 4.5-second readiness watchdog so a hung recognizer never freezes the Orb.
 * - Never calls cancel() immediately before startListening().
 */
class SpeechRecognizerManager(
    context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (message: String, shouldOfferSystemPopup: Boolean) -> Unit,
    private val onDiagnostic: (String) -> Unit = {},
    private val onNativeAttemptStart: (String) -> Unit = {},
    private val onNativeAttemptClear: () -> Unit = {},
    private val onBeginningOfSpeech: () -> Unit = {}
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionCounter = AtomicLong(0L)
    private var speechRecognizer: SpeechRecognizer? = null
    private var watchdogRunnable: Runnable? = null
    private var preferSystemDefault: Boolean = false
    private var lastRmsEmitMs: Long = 0L

    @Volatile
    private var cachedRecognitionAvailable: Boolean? = null

    @Volatile
    private var cachedPreferredComponent: ComponentName? = null

    @Volatile
    private var componentResolved: Boolean = false

    init {
        Thread({
            runCatching {
                cachedRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
                cachedPreferredComponent = resolvePreferredRecognitionServiceUncached()
                componentResolved = true
            }
        }, "JarvisSpeechProbe").apply { isDaemon = true }.start()
    }

    fun startListening(localeTag: String, silenceMs: Long = 2200L) {
        runOnMain {
            val mySessionId = sessionCounter.incrementAndGet()
            lastRmsEmitMs = 0L
            cancelWatchdog()
            destroyCurrentRecognizer()

            try {
                val available = cachedRecognitionAvailable ?: runCatching {
                    SpeechRecognizer.isRecognitionAvailable(appContext)
                }.getOrDefault(false).also { cachedRecognitionAvailable = it }
                if (!available) {
                    onListeningChanged(false)
                    onRmsChanged(0f)
                    onError(
                        "Android SpeechRecognizer unavailable. Use Gemini Direct Audio or Google Mic popup.",
                        true
                    )
                    return@runOnMain
                }

                // Prefer exported Google Speech first (avoids flaky com.google.android.as);
                // alternates cleanly with system default after any hard provider failure.
                val preferExplicitGoogle = MicStabilityPolicy.shouldUseExplicitGoogleRecognizerFirst(preferSystemDefault)
                val recognizer = if (preferExplicitGoogle) {
                    val chosen = selectPreferredRecognitionService()
                    val primary = if (chosen != null) {
                        onDiagnostic("Android Speech service: ${chosen.flattenToShortString()}")
                        runCatching { SpeechRecognizer.createSpeechRecognizer(appContext, chosen) }.getOrNull()
                    } else {
                        null
                    }
                    primary ?: run {
                        onDiagnostic("Android Speech service fallback: system default")
                        runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
                    }
                } else {
                    val primary = run {
                        onDiagnostic("Android Speech service: system default")
                        runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
                    }
                    primary ?: run {
                        val chosen = selectPreferredRecognitionService()
                        if (chosen != null) {
                            onDiagnostic("Android Speech service fallback: ${chosen.flattenToShortString()}")
                            runCatching { SpeechRecognizer.createSpeechRecognizer(appContext, chosen) }.getOrNull()
                        } else {
                            null
                        }
                    }
                } ?: run {
                    onListeningChanged(false)
                    onRmsChanged(0f)
                    onError(
                        "Could not create SpeechRecognizer. Use Google Mic popup or Direct Audio.",
                        true
                    )
                    return@runOnMain
                }

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        runCatching {
                            if (mySessionId != sessionCounter.get()) return
                            runCatching { onNativeAttemptClear() }
                            cancelWatchdog()
                            onListeningChanged(true)
                        }
                    }

                    override fun onBeginningOfSpeech() {
                        runCatching {
                            if (mySessionId != sessionCounter.get()) return
                            runCatching { onNativeAttemptClear() }
                            cancelWatchdog()
                            onBeginningOfSpeech()
                        }
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        runCatching {
                            if (mySessionId != sessionCounter.get()) return
                            val nowMs = System.currentTimeMillis()
                            if (!MicStabilityPolicy.shouldEmitRms(nowMs, lastRmsEmitMs, MicStabilityPolicy.SPEECH_RMS_EMIT_INTERVAL_MS)) {
                                return
                            }
                            lastRmsEmitMs = nowMs
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            onRmsChanged(normalized)
                        }
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        runCatching {
                            if (mySessionId != sessionCounter.get()) return
                            onRmsChanged(0f)
                            onListeningChanged(false)
                        }
                    }

                    override fun onError(error: Int) {
                        runCatching {
                            if (mySessionId != sessionCounter.get()) return
                            runCatching { onNativeAttemptClear() }
                            cancelWatchdog()
                            onRmsChanged(0f)
                            onListeningChanged(false)
                            if (error == SpeechRecognizer.ERROR_CLIENT ||
                                error == SpeechRecognizer.ERROR_SERVER ||
                                error == SpeechRecognizer.ERROR_AUDIO ||
                                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                            ) {
                                preferSystemDefault = !preferSystemDefault
                            }
                            scheduleDestroyRecognizer(recognizer)
                            val (msg, offerPopup) = mapError(error)
                            onError(msg, offerPopup)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        runCatching {
                            if (mySessionId != sessionCounter.get()) return
                            runCatching { onNativeAttemptClear() }
                            cancelWatchdog()
                            onRmsChanged(0f)
                            onListeningChanged(false)
                            scheduleDestroyRecognizer(recognizer)
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = matches?.firstOrNull()?.trim().orEmpty()
                            if (best.isNotEmpty()) {
                                onFinalResult(best)
                            } else {
                                onError("No speech text returned. Try speaking clearly or use Gemini Audio.", false)
                            }
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        runCatching {
                            if (mySessionId != sessionCounter.get()) return
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                ?.trim()
                                .orEmpty()
                            if (partial.isNotEmpty()) {
                                onPartialResult(partial)
                            }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                speechRecognizer = recognizer

                val safeSilenceMs = silenceMs.coerceIn(1100L, 4000L)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, safeSilenceMs)
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                        (safeSilenceMs - 400L).coerceAtLeast(1000L)
                    )
                }

                val watchdog = Runnable {
                    if (mySessionId != sessionCounter.get()) return@Runnable
                    preferSystemDefault = !preferSystemDefault
                    runCatching { onNativeAttemptClear() }
                    scheduleDestroyRecognizer(speechRecognizer)
                    onRmsChanged(0f)
                    onListeningChanged(false)
                    onError(
                        "Speech engine did not respond in 4.5s. Switch to Gemini Direct Audio in Settings or tap Google Mic.",
                        true
                    )
                }
                watchdogRunnable = watchdog
                mainHandler.postDelayed(watchdog, READY_WATCHDOG_MS)

                runCatching { onNativeAttemptStart(MicStabilityPolicy.STAGE_SPEECH_RECOGNIZER) }
                recognizer.startListening(intent)
                onListeningChanged(true)
            } catch (e: Throwable) {
                preferSystemDefault = !preferSystemDefault
                runCatching { onNativeAttemptClear() }
                cancelWatchdog()
                scheduleDestroyRecognizer(speechRecognizer)
                onListeningChanged(false)
                onRmsChanged(0f)
                onError(
                    "Failed to start listening: ${e.message ?: e.javaClass.simpleName}",
                    true
                )
            }
        }
    }

    fun stopListening() {
        runOnMain {
            runCatching { speechRecognizer?.stopListening() }
        }
    }

    fun cancel() {
        if (speechRecognizer == null && watchdogRunnable == null) return
        runOnMain {
            val current = speechRecognizer
            val hadWork = current != null || watchdogRunnable != null
            if (!hadWork) return@runOnMain
            sessionCounter.incrementAndGet()
            runCatching { onNativeAttemptClear() }
            cancelWatchdog()
            scheduleDestroyRecognizer(current)
            onRmsChanged(0f)
            onListeningChanged(false)
        }
    }

    fun destroy() {
        cancel()
    }

    private fun selectPreferredRecognitionService(): ComponentName? {
        if (componentResolved) return cachedPreferredComponent
        return resolvePreferredRecognitionServiceUncached().also {
            cachedPreferredComponent = it
            componentResolved = true
        }
    }

    private fun resolvePreferredRecognitionServiceUncached(): ComponentName? {
        val pm = appContext.packageManager
        val intent = Intent(RecognitionService.SERVICE_INTERFACE)
        val services = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(intent, 0)
            }
        }.getOrNull().orEmpty()

        if (services.isEmpty()) return null

        val components = services.mapNotNull { info ->
            val si = info.serviceInfo ?: return@mapNotNull null
            if (!si.exported || si.packageName.isNullOrBlank() || si.name.isNullOrBlank()) return@mapNotNull null
            ComponentName(si.packageName, si.name)
        }

        // Priority: Google Speech Recognition & Synthesis > Google Quick Search > anything non-AiAi
        components.firstOrNull { it.packageName == "com.google.android.tts" }?.let { return it }
        components.firstOrNull { it.packageName == "com.google.android.googlequicksearchbox" }?.let { return it }
        components.firstOrNull { it.packageName != "com.google.android.as" }?.let { return it }
        return components.firstOrNull()
    }

    private fun cancelWatchdog() {
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }

    private fun scheduleDestroyRecognizer(target: SpeechRecognizer?) {
        if (target == null) return
        if (speechRecognizer === target) {
            speechRecognizer = null
        }
        mainHandler.post {
            runCatching { target.cancel() }
            runCatching { target.destroy() }
        }
    }

    private fun destroyCurrentRecognizer() {
        val current = speechRecognizer
        speechRecognizer = null
        if (current != null) {
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun mapError(errorCode: Int): Pair<String, Boolean> {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO ->
                "ERROR_AUDIO: Microphone recording failed. Try Gemini Direct Audio or Google Mic." to true
            SpeechRecognizer.ERROR_CLIENT ->
                "ERROR_CLIENT: Speech service reset/busy. Use Gemini Direct Audio or Google Mic." to true
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "ERROR_INSUFFICIENT_PERMISSIONS: Grant Microphone permission first." to false
            SpeechRecognizer.ERROR_NETWORK ->
                "ERROR_NETWORK: No internet for speech recognition." to false
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "ERROR_NETWORK_TIMEOUT: Speech network timeout. Try again." to false
            SpeechRecognizer.ERROR_NO_MATCH ->
                "ERROR_NO_MATCH: Could not understand speech. Try speaking closer to mic." to false
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                "ERROR_RECOGNIZER_BUSY: Recognizer busy. Use Gemini Direct Audio or Google Mic." to true
            SpeechRecognizer.ERROR_SERVER ->
                "ERROR_SERVER: Speech server error. Try Gemini Direct Audio or Google Mic." to true
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "ERROR_SPEECH_TIMEOUT: No speech detected." to false
            else ->
                "SpeechRecognizer error code: $errorCode. Try Gemini Direct Audio." to true
        }
    }

    companion object {
        private const val READY_WATCHDOG_MS = 4500L
    }
}
