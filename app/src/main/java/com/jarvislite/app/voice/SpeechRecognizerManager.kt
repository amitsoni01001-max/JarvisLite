package com.jarvislite.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.concurrent.atomic.AtomicLong

/**
 * Main-thread-safe Android SpeechRecognizer wrapper supporting hi-IN and en-IN.
 *
 * CRITICAL FIX (v2.0):
 * - Never calls cancel() immediately before startListening() (causes ERROR_CLIENT /
 *   ERROR_RECOGNIZER_BUSY on real Android phones).
 * - Creates a fresh SpeechRecognizer per session and uses sessionId gating so stale
 *   callbacks from previous sessions are cleanly ignored.
 * - Destroys the recognizer after onResults/onError so the next tap always starts cleanly.
 * - Reports shouldOfferSystemPopup=true on OEM/client errors so the user can 1-tap fall
 *   back to Android's native Google Voice Sheet popup.
 */
class SpeechRecognizerManager(
    context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (message: String, shouldOfferSystemPopup: Boolean) -> Unit
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionCounter = AtomicLong(0L)
    private var speechRecognizer: SpeechRecognizer? = null

    fun startListening(localeTag: String) {
        runOnMain {
            val mySessionId = sessionCounter.incrementAndGet()
            destroyCurrentRecognizer()

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onListeningChanged(false)
                onRmsChanged(0f)
                onError(
                    "Inline SpeechRecognizer unavailable on this device. Tap Google Mic popup below.",
                    true
                )
                return@runOnMain
            }

            val recognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            } catch (e: Exception) {
                onListeningChanged(false)
                onRmsChanged(0f)
                onError(
                    "Could not create SpeechRecognizer: ${e.message ?: e.javaClass.simpleName}",
                    true
                )
                return@runOnMain
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (mySessionId != sessionCounter.get()) return
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() = Unit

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
                    onRmsChanged(0f)
                    onListeningChanged(false)
                    destroyCurrentRecognizer()
                    val (msg, offerPopup) = mapError(error)
                    onError(msg, offerPopup)
                }

                override fun onResults(results: Bundle?) {
                    if (mySessionId != sessionCounter.get()) return
                    onRmsChanged(0f)
                    onListeningChanged(false)
                    destroyCurrentRecognizer()
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        onFinalResult(best)
                    } else {
                        onError("No speech text returned. Try speaking clearly or use Google Mic.", false)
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

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    1200L
                )
            }

            try {
                recognizer.startListening(intent)
                onListeningChanged(true)
            } catch (e: Exception) {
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
            destroyCurrentRecognizer()
            onRmsChanged(0f)
            onListeningChanged(false)
        }
    }

    fun destroy() {
        cancel()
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
                "ERROR_AUDIO: Microphone recording failed. Try Google Mic popup." to true
            SpeechRecognizer.ERROR_CLIENT ->
                "ERROR_CLIENT: Speech engine reset or busy. Try again or tap Google Mic popup." to true
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "ERROR_INSUFFICIENT_PERMISSIONS: Grant Microphone permission first." to false
            SpeechRecognizer.ERROR_NETWORK ->
                "ERROR_NETWORK: No internet for speech recognition." to false
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "ERROR_NETWORK_TIMEOUT: Speech network timeout. Try again." to false
            SpeechRecognizer.ERROR_NO_MATCH ->
                "ERROR_NO_MATCH: Could not understand speech. Try speaking closer to mic." to false
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                "ERROR_RECOGNIZER_BUSY: Recognizer busy. Try Google Mic popup." to true
            SpeechRecognizer.ERROR_SERVER ->
                "ERROR_SERVER: Speech server error. Try again or tap Google Mic popup." to true
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "ERROR_SPEECH_TIMEOUT: No speech detected." to false
            else ->
                "SpeechRecognizer error code: $errorCode. Try Google Mic popup." to true
        }
    }
}
