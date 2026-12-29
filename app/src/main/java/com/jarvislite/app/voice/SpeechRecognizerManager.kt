package com.jarvislite.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Main-thread-safe wrapper around Android SpeechRecognizer supporting hi-IN and en-IN.
 */
class SpeechRecognizerManager(
    context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (String) -> Unit
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null

    fun startListening(localeTag: String) {
        runOnMain {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onListeningChanged(false)
                onError("Speech recognition service is not available on this device.")
                return@runOnMain
            }

            ensureRecognizer()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }

            try {
                speechRecognizer?.cancel()
                speechRecognizer?.startListening(intent)
                onListeningChanged(true)
            } catch (e: Exception) {
                onListeningChanged(false)
                onError("Failed to start SpeechRecognizer: ${e.message ?: e.javaClass.simpleName}")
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
            runCatching { speechRecognizer?.cancel() }
            onListeningChanged(false)
        }
    }

    fun destroy() {
        runOnMain {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            onListeningChanged(false)
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onListeningChanged(true)
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                onListeningChanged(false)
            }

            override fun onError(error: Int) {
                onListeningChanged(false)
                onError(mapErrorMessage(error))
            }

            override fun onResults(results: Bundle?) {
                onListeningChanged(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()?.trim().orEmpty()
                if (best.isNotEmpty()) {
                    onFinalResult(best)
                } else {
                    onError("Speech recognition returned an empty transcript.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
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
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun mapErrorMessage(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO: Audio recording error."
            SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT: Speech client error."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "ERROR_INSUFFICIENT_PERMISSIONS: Microphone permission is missing."
            SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK: Network error during speech recognition."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT: Speech network timeout."
            SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH: No matching speech detected."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY: Recognizer is busy."
            SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER: Speech server error."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT: No speech input detected."
            else -> "SpeechRecognizer error code: $errorCode"
        }
    }
}
