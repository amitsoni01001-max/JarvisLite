package com.jarvislite.app.executor

import kotlin.math.max
import kotlin.math.min

data class InstalledApp(
    val label: String,
    val packageName: String
)

data class AppMatchResult(
    val app: InstalledApp,
    val score: Int
)

/**
 * Pure Kotlin fuzzy app matcher supporting:
 * - Hindi Devanagari app names (CRITICAL FIX: translated BEFORE punctuation stripping!)
 * - Hinglish & Indian shorthand aliases (yt, wa, insta, fb, gpay, etc.)
 * - Substring/token matching & normalized Levenshtein distance
 */
object AppMatcher {

    private val DEVANAGARI_ALIASES: Map<String, String> = linkedMapOf(
        "यूट्यूब" to "youtube",
        "यू ट्यूब" to "youtube",
        "व्हाट्सऐप" to "whatsapp",
        "व्हाट्सएप" to "whatsapp",
        "वाट्सऐप" to "whatsapp",
        "वाट्सएप" to "whatsapp",
        "व्हाटसअप" to "whatsapp",
        "इंस्टाग्राम" to "instagram",
        "इंस्टा" to "instagram",
        "फेसबुक" to "facebook",
        "कैमरा" to "camera",
        "कैलकुलेटर" to "calculator",
        "क्रोम" to "chrome",
        "गूगल मैप्स" to "google maps",
        "गूगल मैप" to "google maps",
        "गूगल पे" to "google pay",
        "गूगल" to "google",
        "मैप्स" to "maps",
        "मैप" to "maps",
        "सेटिंग्स" to "settings",
        "सेटिंग" to "settings",
        "स्पॉटिफाई" to "spotify",
        "स्पॉटीफाई" to "spotify",
        "गैलरी" to "gallery",
        "फोटोज" to "photos",
        "फोटो" to "photos",
        "घड़ी" to "clock",
        "अलार्म" to "clock",
        "टेलीग्राम" to "telegram",
        "अमेज़न" to "amazon",
        "अमेजन" to "amazon",
        "फ्लिपकार्ट" to "flipkart",
        "ज़ोमैटो" to "zomato",
        "जोमैटो" to "zomato",
        "स्विगी" to "swiggy",
        "फोनपे" to "phonepe",
        "पेटीएम" to "paytm",
        "भीम" to "bhim",
        "डायलर" to "phone",
        "फ़ोन" to "phone",
        "फोन" to "phone",
        "मैसेज" to "messages",
        "जीमेल" to "gmail",
        "प्ले स्टोर" to "play store",
        "प्लेस्टोर" to "play store",
        "ब्राउज़र" to "chrome",
        "ब्राउजर" to "chrome",
        "फाइल" to "files",
        "फ़ाइल" to "files"
    )

    private val LATIN_ALIASES: Map<String, List<String>> = mapOf(
        "yt" to listOf("youtube"),
        "you tube" to listOf("youtube"),
        "wa" to listOf("whatsapp"),
        "watsapp" to listOf("whatsapp"),
        "whatsap" to listOf("whatsapp"),
        "whats app" to listOf("whatsapp"),
        "insta" to listOf("instagram"),
        "ig" to listOf("instagram"),
        "fb" to listOf("facebook"),
        "maps" to listOf("maps", "google maps"),
        "gmaps" to listOf("maps", "google maps"),
        "cam" to listOf("camera"),
        "calc" to listOf("calculator"),
        "chrome" to listOf("chrome"),
        "browser" to listOf("chrome", "browser", "samsung internet", "brave", "firefox"),
        "spot" to listOf("spotify"),
        "gpay" to listOf("google pay", "gpay"),
        "googlepay" to listOf("google pay"),
        "phonepe" to listOf("phonepe"),
        "phone pe" to listOf("phonepe"),
        "paytm" to listOf("paytm"),
        "clock" to listOf("clock", "alarm"),
        "gallery" to listOf("gallery", "photos"),
        "playstore" to listOf("play store", "google play store"),
        "msg" to listOf("messages"),
        "sms" to listOf("messages"),
        "setting" to listOf("settings")
    )

    private val FILLER_WORDS = setOf(
        "app", "application", "please", "jarvis", "kholo", "khol", "open", "chalu", "karo",
        "do", "launch", "start", "को", "खोलो", "खोल", "करो", "चालू", "ऐप", "एप्प", "प्लिज", "प्लीज़"
    )

    fun translateDevanagariAppName(input: String): String {
        var result = input.trim().lowercase()
        for ((hindi, english) in DEVANAGARI_ALIASES) {
            if (result.contains(hindi)) {
                result = result.replace(hindi, " $english ")
            }
        }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    fun findBestMatch(query: String, installedApps: List<InstalledApp>): AppMatchResult? {
        val rawLower = query.trim().lowercase()
        if (rawLower.isEmpty() || installedApps.isEmpty()) return null

        val translated = translateDevanagariAppName(rawLower)
        val cleanedQuery = stripFillers(normalize(translated))
        val fallbackQuery = normalize(translated)
        val primaryQuery = cleanedQuery.ifEmpty { fallbackQuery }
        if (primaryQuery.isEmpty()) return null

        val expandedQueries = linkedSetOf(primaryQuery)
        if (fallbackQuery.isNotEmpty()) expandedQueries.add(fallbackQuery)
        LATIN_ALIASES[primaryQuery]?.forEach { expandedQueries.add(normalize(it)) }
        LATIN_ALIASES[fallbackQuery]?.forEach { expandedQueries.add(normalize(it)) }

        var best: AppMatchResult? = null
        for (app in installedApps) {
            val labelNorm = normalize(translateDevanagariAppName(app.label))
            val labelRawMatch = app.label.trim().lowercase() == rawLower
            if (labelRawMatch) {
                return AppMatchResult(app, 100)
            }
            if (labelNorm.isEmpty()) continue
            val pkgTail = normalize(app.packageName.substringAfterLast('.'))

            var appBestScore = 0
            for ((index, candidateQuery) in expandedQueries.withIndex()) {
                val isOriginal = index == 0
                val score = scoreCandidate(candidateQuery, labelNorm, pkgTail, isOriginal)
                if (score > appBestScore) {
                    appBestScore = score
                }
            }

            if (appBestScore >= 55 && (best == null || appBestScore > best.score)) {
                best = AppMatchResult(app, appBestScore)
            }
        }
        return best
    }

    private fun stripFillers(normalized: String): String {
        val kept = normalized.split(' ')
            .filter { it.isNotEmpty() && it !in FILLER_WORDS }
        return kept.joinToString(" ").trim()
    }

    private fun scoreCandidate(
        query: String,
        label: String,
        packageTail: String,
        isOriginal: Boolean
    ): Int {
        if (label == query) {
            return if (isOriginal) 100 else 95
        }
        if (label.startsWith(query)) {
            return 85
        }
        val labelTokens = label.split(' ').filter { it.isNotEmpty() }
        if (labelTokens.any { it == query || it.startsWith(query) }) {
            return 80
        }
        if (label.contains(query) || (query.length >= 4 && query.contains(label))) {
            return 75
        }
        if (packageTail.isNotEmpty() && packageTail == query) {
            return 78
        }

        val similarity = max(
            similarityRatio(query, label),
            labelTokens.maxOfOrNull { similarityRatio(query, it) } ?: 0.0
        )
        return if (similarity >= 0.55) {
            (similarity * 74.0).toInt().coerceIn(55, 74)
        } else {
            0
        }
    }

    private fun normalize(text: String): String {
        return text.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun similarityRatio(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 0.0
        val dist = levenshtein(a, b)
        return (maxLen - dist).toDouble() / maxLen.toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
