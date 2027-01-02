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
    private val onDiagnostic: (String) -> Unit = {}
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionCounter = AtomicLong(0L)
    private var speechRecognizer: SpeechRecognizer? = null
    private var watchdogRunnable: Runnable? = null

    fun startListening(localeTag: String, silenceMs: Long = 2200L) {
        runOnMain {
            val mySessionId = sessionCounter.incrementAndGet()
            cancelWatchdog()
            destroyCurrentRecognizer()

            try {
                if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                    onListeningChanged(false)
                    onRmsChanged(0f)
                    onError(
                        "Android SpeechRecognizer unavailable. Use Gemini Direct Audio or Google Mic popup.",
                        true
                    )
                    return@runOnMain
                }

                val chosenService = selectPreferredRecognitionService()
                onDiagnostic(
                    if (chosenService != null) {
                        "Android Speech service: ${chosenService.flattenToShortString()}"
                    } else {
                        "Android Speech service: system default"
                    }
                )

                val recognizer = try {
                    if (chosenService != null) {
                        SpeechRecognizer.createSpeechRecognizer(appContext, chosenService)
                    } else {
                        SpeechRecognizer.createSpeechRecognizer(appContext)
                    }
                } catch (e: Throwable) {
                    runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
                        ?: run {
                            onListeningChanged(false)
                            onRmsChanged(0f)
                            onError(
                                "Could not create SpeechRecognizer: ${e.message ?: e.javaClass.simpleName}",
                                true
                            )
                            return@runOnMain
                        }
                }

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        if (mySessionId != sessionCounter.get()) return
                        cancelWatchdog()
                        onListeningChanged(true)
                    }

                    override fun onBeginningOfSpeech() {
                        if (mySessionId != sessionCounter.get()) return
                        cancelWatchdog()
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        if (mySessionId != sessionCounter.get()) return
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        onRmsChanged(normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        if (mySessionId != sessionCounter.get()) return
                        onRmsChanged(0f)
                        onListeningChanged(false)
                    }

                    override fun onError(error: Int) {
                        if (mySessionId != sessionCounter.get()) return
                        cancelWatchdog()
                        onRmsChanged(0f)
                        onListeningChanged(false)
                        destroyCurrentRecognizer()
                        val (msg, offerPopup) = mapError(error)
                        onError(msg, offerPopup)
                    }

                    override fun onResults(results: Bundle?) {
                        if (mySessionId != sessionCounter.get()) return
                        cancelWatchdog()
                        onRmsChanged(0f)
                        onListeningChanged(false)
                        destroyCurrentRecognizer()
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val best = matches?.firstOrNull()?.trim().orEmpty()
                        if (best.isNotEmpty()) {
                            onFinalResult(best)
                        } else {
                            onError("No speech text returned. Try speaking clearly or use Gemini Audio.", false)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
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
                    destroyCurrentRecognizer()
                    onRmsChanged(0f)
                    onListeningChanged(false)
                    onError(
                        "Speech engine did not respond in 4.5s. Switch to Gemini Direct Audio in Settings or tap Google Mic.",
                        true
                    )
                }
                watchdogRunnable = watchdog
                mainHandler.postDelayed(watchdog, READY_WATCHDOG_MS)

                recognizer.startListening(intent)
                onListeningChanged(true)
            } catch (e: Throwable) {
                cancelWatchdog()
                destroyCurrentRecognizer()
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
        runOnMain {
            sessionCounter.incrementAndGet()
            cancelWatchdog()
            destroyCurrentRecognizer()
            onRmsChanged(0f)
            onListeningChanged(false)
        }
    }

    fun destroy() {
        cancel()
    }

    private fun selectPreferredRecognitionService(): ComponentName? {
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
            if (si.packageName.isNullOrBlank() || si.name.isNullOrBlank()) return@mapNotNull null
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
