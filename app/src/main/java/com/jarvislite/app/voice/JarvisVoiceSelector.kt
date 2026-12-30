package com.jarvislite.app.voice

/**
 * Detected gender classification for Android TextToSpeech voices.
 * Android does not expose a native gender field, so this classifier combines
 * explicit markers and verified Google Speech Services voice IDs.
 */
enum class VoiceGender {
    FEMALE,
    MALE,
    UNKNOWN
}

/**
 * Pure-Kotlin representation of an Android TTS Voice so ranking and filtering
 * can be unit-tested offline without Android framework classes.
 */
data class VoiceCandidate(
    val name: String,
    val language: String,
    val country: String,
    val quality: Int,
    val isNetwork: Boolean,
    val features: Set<String> = emptySet()
)

/**
 * Selects the clearest female voice available on Android TTS (for an Iron Man
 * J.A.R.V.I.S.-style refined female voice) and normalizes mixed Hinglish/English
 * replies so Hindi female TTS reads them fluidly without awkward stuttering.
 */
object JarvisVoiceSelector {

    private val EXPLICIT_MALE_REGEX = Regex("(?:^|[^a-z])male(?:[^a-z]|$)", RegexOption.IGNORE_CASE)

    private val KNOWN_MALE_VOICE_IDS = listOf(
        "hi-in-x-hib",
        "hi-in-x-hic",
        "hi-in-x-hie",
        "en-in-x-enb",
        "en-in-x-end",
        "en-in-x-ene",
        "en-gb-x-gbb",
        "en-gb-x-gbd",
        "en-gb-x-rjs",
        "en-us-x-iol",
        "en-us-x-iom",
        "en-us-x-tpd"
    )

    private val FEMALE_NAME_MARKERS = listOf(
        "female", "woman", "girl", "f00", "f01",
        "sangeeta", "lekha", "aditi", "raveena", "heera",
        "kalpana", "neerja", "swara", "kavya", "shruti",
        "ananya", "priya", "kajal"
    )

    private val KNOWN_FEMALE_VOICE_IDS = listOf(
        "hi-in-x-hia",
        "hi-in-x-hid",
        "hi-in-x-cfn",
        "hi-in-language",
        "en-in-x-ena",
        "en-in-x-ahp",
        "en-in-x-enc",
        "en-in-x-cxx",
        "en-in-language",
        "en-gb-x-gba",
        "en-gb-x-gbc",
        "en-gb-x-gbg",
        "en-gb-x-fis",
        "en-us-x-sfg",
        "en-us-x-iob",
        "en-us-x-tpc",
        "en-us-x-tpf"
    )

    private val HINDI_TECH_REPLACEMENTS: List<Pair<Regex, String>> = listOf(
        Regex("\\bJ\\.A\\.R\\.V\\.I\\.S\\.?\\b", RegexOption.IGNORE_CASE) to "जार्विस",
        Regex("\\bJarvis\\b", RegexOption.IGNORE_CASE) to "जार्विस",
        Regex("\\bScreen\\s+Cast\\b", RegexOption.IGNORE_CASE) to "स्क्रीन कास्ट",
        Regex("\\bStart\\s+Now\\b", RegexOption.IGNORE_CASE) to "स्टार्ट नाउ",
        Regex("\\bWi-?Fi\\b", RegexOption.IGNORE_CASE) to "वाई-फाई",
        Regex("\\bYouTube\\b", RegexOption.IGNORE_CASE) to "यूट्यूब",
        Regex("\\bWhatsApp\\b", RegexOption.IGNORE_CASE) to "व्हाट्सएप",
        Regex("\\bInstagram\\b", RegexOption.IGNORE_CASE) to "इंस्टाग्राम",
        Regex("\\bChrome\\b", RegexOption.IGNORE_CASE) to "क्रोम",
        Regex("\\bGoogle\\b", RegexOption.IGNORE_CASE) to "गूगल",
        Regex("\\bMaps\\b", RegexOption.IGNORE_CASE) to "मैप्स",
        Regex("\\bCamera\\b", RegexOption.IGNORE_CASE) to "कैमरा",
        Regex("\\bSettings\\b", RegexOption.IGNORE_CASE) to "सेटिंग्स",
        Regex("\\bSpotify\\b", RegexOption.IGNORE_CASE) to "स्पॉटिफाई",
        Regex("\\bTelegram\\b", RegexOption.IGNORE_CASE) to "टेलीग्राम",
        Regex("\\bGallery\\b", RegexOption.IGNORE_CASE) to "गैलरी",
        Regex("\\bTorch\\b", RegexOption.IGNORE_CASE) to "टॉर्च",
        Regex("\\bVolume\\b", RegexOption.IGNORE_CASE) to "आवाज़",
        Regex("\\bScreenshot\\b", RegexOption.IGNORE_CASE) to "स्क्रीनशॉट",
        Regex("\\bRecording\\b", RegexOption.IGNORE_CASE) to "रिकॉर्डिंग",
        Regex("\\bBattery\\b", RegexOption.IGNORE_CASE) to "बैटरी",
        Regex("\\bTimer\\b", RegexOption.IGNORE_CASE) to "टाइमर",
        Regex("\\bAlarm\\b", RegexOption.IGNORE_CASE) to "अलार्म",
        Regex("\\bBluetooth\\b", RegexOption.IGNORE_CASE) to "ब्लूटूथ",
        Regex("\\bSir\\b", RegexOption.IGNORE_CASE) to "सर",
        Regex("(\\d+)\\s*%") to "$1 प्रतिशत",
        Regex("\\bON\\b") to "चालू",
        Regex("\\bOFF\\b") to "बंद"
    )

    fun classifyVoiceGender(name: String, features: Set<String> = emptySet()): VoiceGender {
        val lowerName = name.trim().lowercase()
        val combined = buildString {
            append(lowerName)
            if (features.isNotEmpty()) {
                append(' ')
                append(features.joinToString(" ") { it.lowercase() })
            }
        }

        // Check explicit male markers using word/delimiter boundary so "female" NEVER matches.
        if (EXPLICIT_MALE_REGEX.containsMatchIn(combined) ||
            KNOWN_MALE_VOICE_IDS.any { lowerName.contains(it) }
        ) {
            return VoiceGender.MALE
        }

        if (FEMALE_NAME_MARKERS.any { combined.contains(it) } ||
            KNOWN_FEMALE_VOICE_IDS.any { lowerName.contains(it) }
        ) {
            return VoiceGender.FEMALE
        }

        return VoiceGender.UNKNOWN
    }

    fun scoreFemaleVoice(
        candidate: VoiceCandidate,
        targetLanguage: String,
        targetCountry: String
    ): Int {
        if (candidate.features.any { it.equals("notInstalled", ignoreCase = true) }) {
            return Int.MIN_VALUE
        }
        if (!candidate.language.equals(targetLanguage, ignoreCase = true)) {
            return Int.MIN_VALUE
        }

        val gender = classifyVoiceGender(candidate.name, candidate.features)
        var score = when (gender) {
            VoiceGender.FEMALE -> 10_000
            VoiceGender.UNKNOWN -> 2_000
            VoiceGender.MALE -> -10_000
        }

        if (candidate.country.equals(targetCountry, ignoreCase = true)) {
            score += 1_500
        }

        val lowerName = candidate.name.lowercase()
        if (targetLanguage.equals("hi", ignoreCase = true)) {
            when {
                lowerName.contains("hi-in-x-hia") -> score += 600
                lowerName.contains("hi-in-x-hid") -> score += 480
                lowerName.contains("hi-in-x-cfn") && gender != VoiceGender.MALE -> score += 420
                lowerName.contains("hi-in-language") -> score += 250
            }
        } else {
            when {
                lowerName.contains("en-in-x-ena") -> score += 600
                lowerName.contains("en-in-x-ahp") -> score += 520
                lowerName.contains("en-in-x-enc") -> score += 480
                lowerName.contains("en-gb-x-gba") -> score += 320
                lowerName.contains("en-gb-x-gbc") -> score += 280
                lowerName.contains("en-in-language") -> score += 250
            }
        }

        if (!candidate.isNetwork) {
            score += 350
        }
        score += candidate.quality.coerceIn(0, 600)
        return score
    }

    fun rankFemaleVoices(
        candidates: List<VoiceCandidate>,
        targetLanguage: String,
        targetCountry: String,
        nonMaleOnly: Boolean = false
    ): List<VoiceCandidate> {
        val scored = candidates.mapNotNull { candidate ->
            val score = scoreFemaleVoice(candidate, targetLanguage, targetCountry)
            if (score == Int.MIN_VALUE) null else candidate to score
        }
        val filtered = if (nonMaleOnly) {
            scored.filter { (cand, _) ->
                classifyVoiceGender(cand.name, cand.features) != VoiceGender.MALE
            }.ifEmpty { scored }
        } else {
            scored
        }
        return filtered
            .sortedWith(
                compareByDescending<Pair<VoiceCandidate, Int>> { it.second }
                    .thenBy { it.first.name.lowercase() }
            )
            .map { it.first }
    }

    fun friendlyVoiceLabel(name: String, gender: VoiceGender, isHindi: Boolean): String {
        val clean = name.trim()
        if (clean.isEmpty()) return "Auto Female"
        val langLabel = if (isHindi) "Hindi" else "English"
        val genderLabel = when (gender) {
            VoiceGender.FEMALE -> "Female"
            VoiceGender.UNKNOWN -> "Voice"
            VoiceGender.MALE -> "Alt"
        }
        val shortCode = Regex("-x-([a-z0-9]{3,5})", RegexOption.IGNORE_CASE)
            .find(clean)
            ?.groupValues
            ?.getOrNull(1)
            ?.lowercase()
            ?: clean.substringBefore('#').substringAfterLast('-').lowercase().take(6)
        return if (shortCode.isNotBlank() && shortCode != "local" && shortCode != "network") {
            "$langLabel $genderLabel · $shortCode"
        } else {
            "$langLabel $genderLabel"
        }
    }

    fun recommendedPitchAndRate(gender: VoiceGender): Pair<Float, Float> {
        return when (gender) {
            VoiceGender.FEMALE -> 1.04f to 0.95f
            VoiceGender.UNKNOWN -> 1.12f to 0.95f
            VoiceGender.MALE -> 1.22f to 0.96f
        }
    }

    fun polishTextForSpeech(raw: String, isHindi: Boolean): String {
        var s = raw
            .replace(Regex("[*_`#]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (s.isEmpty()) return ""

        s = s.replace("Vol+", if (isHindi) "आवाज़ बढ़ा दी है" else "volume up")
        s = s.replace("Vol-", if (isHindi) "आवाज़ कम कर दी है" else "volume down")
        s = s.replace("Rec Stop", if (isHindi) "रिकॉर्डिंग सेव कर दी है" else "recording stopped")
        s = s.replace("Cast ON", if (isHindi) "स्क्रीन कास्ट चालू है" else "screen cast on")
        s = s.replace("Cast OFF", if (isHindi) "स्क्रीन कास्ट बंद है" else "screen cast off")
        s = Regex("\\((\\d+)\\s*/\\s*(\\d+)\\)").replace(s) { m ->
            if (isHindi) {
                "${m.groupValues[2]} में से ${m.groupValues[1]}"
            } else {
                "${m.groupValues[1]} of ${m.groupValues[2]}"
            }
        }

        if (isHindi) {
            for ((regex, replacement) in HINDI_TECH_REPLACEMENTS) {
                s = regex.replace(s, replacement)
            }
        }
        return s.replace(Regex("\\s+"), " ").trim()
    }
}
