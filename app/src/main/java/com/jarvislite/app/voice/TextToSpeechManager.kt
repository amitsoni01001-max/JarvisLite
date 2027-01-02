package com.jarvislite.app.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

/**
 * Android TextToSpeech wrapper supporting Hindi (Devanagari), Hinglish, and Indian English.
 * Prioritizes verified natural female voices with calibrated Iron Man J.A.R.V.I.S. cadence,
 * smooth Hinglish pronunciation polish, and an in-app female voice switcher.
 */
class TextToSpeechManager(
    context: Context,
    private val onStatus: (String) -> Unit
) {

    private var tts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var hindiVoices: List<Voice> = emptyList()
    private var englishVoices: List<Voice> = emptyList()
    private var bestHindiVoice: Voice? = null
    private var bestEnglishVoice: Voice? = null

    @Volatile
    private var isReady = false

    @Volatile
    private var hasActiveSpeech = false

    private val ttsControlExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "JarvisTtsCtrl").apply { isDaemon = true }
    }

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var preferredLocaleTag: String = "hi-IN"

    @Volatile
    var savedHindiVoiceName: String = ""

    @Volatile
    var savedEnglishVoiceName: String = ""

    @Volatile
    var onUtteranceStart: ((String) -> Unit)? = null

    @Volatile
    var onUtteranceDone: ((String) -> Unit)? = null

    @Volatile
    var onActiveVoiceChanged: ((String) -> Unit)? = null

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        isReady = true
                        val engine = tts
                        if (engine != null) {
                            hindiVoices = collectRankedVoices(engine, Locale("hi", "IN"))
                            englishVoices = collectRankedVoices(engine, Locale("en", "IN"))
                            bestHindiVoice = resolvePreferredVoice(hindiVoices, savedHindiVoiceName)
                            bestEnglishVoice = resolvePreferredVoice(englishVoices, savedEnglishVoiceName)
                            applyVoiceParameters(engine, bestHindiVoice ?: bestEnglishVoice)
                        }
                        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                val id = utteranceId.orEmpty()
                                hasActiveSpeech = true
                                mainHandler.post { onUtteranceStart?.invoke(id) }
                            }

                            override fun onDone(utteranceId: String?) {
                                val id = utteranceId.orEmpty()
                                hasActiveSpeech = false
                                mainHandler.post { onUtteranceDone?.invoke(id) }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                val id = utteranceId.orEmpty()
                                hasActiveSpeech = false
                                mainHandler.post { onUtteranceDone?.invoke(id) }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                val id = utteranceId.orEmpty()
                                hasActiveSpeech = false
                                mainHandler.post { onUtteranceDone?.invoke(id) }
                            }
                        })
                        val activeLabel = getActiveVoiceLabel(preferredLocaleTag.startsWith("hi", ignoreCase = true))
                        mainHandler.post { onActiveVoiceChanged?.invoke(activeLabel) }
                        onStatus(
                            "TextToSpeech ready (hiFemale=${bestHindiVoice?.name ?: "fallback"}, enFemale=${bestEnglishVoice?.name ?: "fallback"}, active=$activeLabel)."
                        )
                    }.onFailure { err ->
                        isReady = false
                        onStatus("TextToSpeech init warning: ${err.message ?: err.javaClass.simpleName}")
                    }
                } else {
                    isReady = false
                    onStatus("TextToSpeech initialization failed (status=$status).")
                }
            }
        }.onFailure { err ->
            isReady = false
            tts = null
            onStatus("TextToSpeech unavailable: ${err.message ?: err.javaClass.simpleName}")
        }
    }

    /**
     * Speaks the text aloud and returns the utterance ID if queued, or null if skipped.
     */
    fun speak(text: String): String? {
        val raw = text.trim()
        if (raw.isEmpty() || isMuted) return null
        val engine = tts
        if (!isReady || engine == null) {
            onStatus("TTS skipped (engine not ready): $raw")
            return null
        }

        val useHindi = containsDevanagari(raw) ||
            (preferredLocaleTag.startsWith("hi", ignoreCase = true) && looksHinglish(raw))
        val targetLocale = if (useHindi) Locale("hi", "IN") else Locale("en", "IN")
        val message = JarvisVoiceSelector.polishTextForSpeech(raw, isHindi = useHindi)
        if (message.isEmpty()) return null

        val cachedVoice = if (useHindi) bestHindiVoice else bestEnglishVoice
        if (cachedVoice != null) {
            val voiceApplied = runCatching { engine.setVoice(cachedVoice) }.getOrDefault(TextToSpeech.ERROR)
            if (voiceApplied != TextToSpeech.SUCCESS) {
                applyLocaleFallback(engine, targetLocale)
            }
        } else {
            applyLocaleFallback(engine, targetLocale)
        }
        applyVoiceParameters(engine, cachedVoice)

        val chunks = com.jarvislite.app.model.ConversationReplyHelper.splitForTtsChunks(message, 520)
        if (chunks.isEmpty()) return null

        val baseId = System.currentTimeMillis()
        var lastUtteranceId: String? = null
        hasActiveSpeech = true
        chunks.forEachIndexed { idx, chunk ->
            val utteranceId = "jarvislite-$baseId-$idx"
            val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, queueMode, null, utteranceId)
            lastUtteranceId = utteranceId
        }
        return lastUtteranceId
    }

    /**
     * Cycles through installed non-male voices for the active language (falling back
     * to all locale voices if the device exposes none). Returns (voiceName, friendlyLabel).
     */
    fun cycleFemaleVoice(isHindi: Boolean): Pair<String, String>? {
        val allVoices = if (isHindi) hindiVoices else englishVoices
        if (allVoices.isEmpty()) return null

        val pool = allVoices.filter { voice ->
            JarvisVoiceSelector.classifyVoiceGender(
                voice.name.orEmpty(),
                voice.features.orEmpty()
            ) != VoiceGender.MALE
        }.ifEmpty { allVoices }

        val currentVoice = if (isHindi) bestHindiVoice else bestEnglishVoice
        val currentIdx = pool.indexOfFirst { it.name == currentVoice?.name }
        val nextVoice = pool[(currentIdx + 1) % pool.size]

        if (isHindi) {
            bestHindiVoice = nextVoice
            savedHindiVoiceName = nextVoice.name.orEmpty()
        } else {
            bestEnglishVoice = nextVoice
            savedEnglishVoiceName = nextVoice.name.orEmpty()
        }

        val gender = JarvisVoiceSelector.classifyVoiceGender(
            nextVoice.name.orEmpty(),
            nextVoice.features.orEmpty()
        )
        val label = JarvisVoiceSelector.friendlyVoiceLabel(nextVoice.name.orEmpty(), gender, isHindi)
        tts?.let { applyVoiceParameters(it, nextVoice) }
        mainHandler.post { onActiveVoiceChanged?.invoke(label) }
        onStatus("Switched TTS voice -> ${nextVoice.name} ($label)")
        return nextVoice.name.orEmpty() to label
    }

    fun getActiveVoiceLabel(isHindi: Boolean): String {
        val active = if (isHindi) bestHindiVoice else bestEnglishVoice
        if (active == null) return "Auto Female"
        val gender = JarvisVoiceSelector.classifyVoiceGender(
            active.name.orEmpty(),
            active.features.orEmpty()
        )
        return JarvisVoiceSelector.friendlyVoiceLabel(active.name.orEmpty(), gender, isHindi)
    }

    fun stop() {
        if (!hasActiveSpeech) return
        hasActiveSpeech = false
        val engine = tts ?: return
        runCatching {
            ttsControlExecutor.execute {
                runCatching { engine.stop() }
            }
        }
    }

    fun shutdown() {
        hasActiveSpeech = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        runCatching { ttsControlExecutor.shutdownNow() }
        tts = null
        hindiVoices = emptyList()
        englishVoices = emptyList()
        bestHindiVoice = null
        bestEnglishVoice = null
        isReady = false
    }

    private fun applyLocaleFallback(engine: TextToSpeech, targetLocale: Locale) {
        val langStatus = engine.setLanguage(targetLocale)
        if (langStatus == TextToSpeech.LANG_MISSING_DATA ||
            langStatus == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.setLanguage(Locale.getDefault())
        }
    }

    private fun applyVoiceParameters(engine: TextToSpeech, voice: Voice?) {
        val gender = if (voice != null) {
            JarvisVoiceSelector.classifyVoiceGender(voice.name.orEmpty(), voice.features.orEmpty())
        } else {
            VoiceGender.FEMALE
        }
        val (pitch, rate) = JarvisVoiceSelector.recommendedPitchAndRate(gender)
        runCatching {
            engine.setPitch(pitch)
            engine.setSpeechRate(rate)
        }
    }

    private fun collectRankedVoices(engine: TextToSpeech, targetLocale: Locale): List<Voice> {
        return runCatching {
            val allVoices = engine.voices.orEmpty().toList()
            val byName = LinkedHashMap<String, Voice>()
            val candidates = allVoices.mapNotNull { voice ->
                val vName = voice.name ?: return@mapNotNull null
                val vLocale = voice.locale ?: return@mapNotNull null
                byName[vName] = voice
                VoiceCandidate(
                    name = vName,
                    language = vLocale.language.orEmpty(),
                    country = vLocale.country.orEmpty(),
                    quality = voice.quality,
                    isNetwork = voice.isNetworkConnectionRequired,
                    features = voice.features.orEmpty().toSet()
                )
            }
            JarvisVoiceSelector.rankFemaleVoices(
                candidates = candidates,
                targetLanguage = targetLocale.language.orEmpty(),
                targetCountry = targetLocale.country.orEmpty()
            ).mapNotNull { byName[it.name] }
        }.getOrDefault(emptyList())
    }

    private fun resolvePreferredVoice(ranked: List<Voice>, savedName: String): Voice? {
        if (ranked.isEmpty()) return null
        if (savedName.isNotBlank()) {
            ranked.firstOrNull { it.name.equals(savedName, ignoreCase = true) }?.let { return it }
        }
        return ranked.firstOrNull()
    }

    private fun containsDevanagari(text: String): Boolean {
        return text.any { ch -> ch in '\u0900'..'\u097F' }
    }

    private fun looksHinglish(text: String): Boolean {
        val lower = text.lowercase()
        return HINGLISH_MARKERS.any { marker ->
            Regex("\\b${Regex.escape(marker)}\\b").containsMatchIn(lower)
        }
    }

    companion object {
        private val HINGLISH_MARKERS = listOf(
            "hoon", "hai", "hain", "karo", "khol", "band", "chalu", "aap",
            "mera", "meri", "tum", "raha", "rahi", "gaya", "gayi", "nahi",
            "abhi", "pehle", "phir", "sirf", "batao", "sunao", "ji", "ho"
        )
    }
}
