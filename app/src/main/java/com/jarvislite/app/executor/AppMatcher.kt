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
 * Pure Kotlin fuzzy app matcher supporting exact labels, Indian/Hinglish shorthand aliases,
 * substring/token matching, and normalized Levenshtein distance.
 */
object AppMatcher {

    private val ALIASES: Map<String, List<String>> = mapOf(
        "yt" to listOf("youtube"),
        "you tube" to listOf("youtube"),
        "wa" to listOf("whatsapp"),
        "watsapp" to listOf("whatsapp"),
        "whatsap" to listOf("whatsapp"),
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
        "paytm" to listOf("paytm"),
        "clock" to listOf("clock", "alarm"),
        "gallery" to listOf("gallery", "photos")
    )

    fun findBestMatch(query: String, installedApps: List<InstalledApp>): AppMatchResult? {
        val rawQuery = normalize(query)
        if (rawQuery.isEmpty() || installedApps.isEmpty()) return null

        val expandedQueries = linkedSetOf(rawQuery)
        ALIASES[rawQuery]?.forEach { expandedQueries.add(normalize(it)) }

        var best: AppMatchResult? = null
        for (app in installedApps) {
            val labelNorm = normalize(app.label)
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
