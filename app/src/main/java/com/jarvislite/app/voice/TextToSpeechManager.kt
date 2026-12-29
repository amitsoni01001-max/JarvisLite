package com.jarvislite.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Android TextToSpeech wrapper supporting Hindi (Devanagari) and Indian English replies.
 */
class TextToSpeechManager(
    context: Context,
    private val onStatus: (String) -> Unit
) {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                onStatus("TextToSpeech initialized.")
            } else {
                isReady = false
                onStatus("TextToSpeech initialization failed (status=$status).")
            }
        }
    }

    fun speak(text: String) {
        val message = text.trim()
        if (message.isEmpty()) return
        val engine = tts
        if (!isReady || engine == null) {
            onStatus("TTS skipped (engine not ready): $message")
            return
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
