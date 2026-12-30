package com.jarvislite.app.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Android TextToSpeech wrapper supporting Hindi (Devanagari), Indian English,
 * mute toggle, and utterance completion callbacks for hands-free listening.
 */
class TextToSpeechManager(
    context: Context,
    private val onStatus: (String) -> Unit
) {

    private var tts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var isReady = false

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var onUtteranceStart: ((String) -> Unit)? = null

    @Volatile
    var onUtteranceDone: ((String) -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val id = utteranceId.orEmpty()
                        mainHandler.post { onUtteranceStart?.invoke(id) }
                    }

                    override fun onDone(utteranceId: String?) {
                        val id = utteranceId.orEmpty()
                        mainHandler.post { onUtteranceDone?.invoke(id) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        val id = utteranceId.orEmpty()
                        mainHandler.post { onUtteranceDone?.invoke(id) }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        val id = utteranceId.orEmpty()
                        mainHandler.post { onUtteranceDone?.invoke(id) }
                    }
                })
                onStatus("TextToSpeech initialized.")
            } else {
                isReady = false
                onStatus("TextToSpeech initialization failed (status=$status).")
            }
        }
    }

    /**
     * Speaks the text aloud and returns the utterance ID if queued, or null if skipped.
     */
    fun speak(text: String): String? {
        val message = text.trim()
        if (message.isEmpty() || isMuted) return null
        val engine = tts
        if (!isReady || engine == null) {
            onStatus("TTS skipped (engine not ready): $message")
            return null
        }

        val targetLocale = if (containsDevanagari(message)) {
            Locale("hi", "IN")
        } else {
            Locale("en", "IN")
        }

        val langStatus = engine.setLanguage(targetLocale)
        if (langStatus == TextToSpeech.LANG_MISSING_DATA ||
            langStatus == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.setLanguage(Locale.getDefault())
        }

        val utteranceId = "jarvislite-${System.currentTimeMillis()}"
        engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        return utteranceId
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }

    private fun containsDevanagari(text: String): Boolean {
        return text.any { ch -> ch in '\u0900'..'\u097F' }
    }
}
