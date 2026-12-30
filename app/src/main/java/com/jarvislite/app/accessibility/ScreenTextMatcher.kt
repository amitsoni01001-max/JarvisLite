package com.jarvislite.app.accessibility

import kotlin.math.max
import kotlin.math.min

data class TapCandidate(
    val index: Int,
    val text: String,
    val contentDescription: String,
    val hintText: String,
    val clickableOrHasClickableAncestor: Boolean,
    val visibleAndOnScreen: Boolean,
    val areaPx: Int
)

data class TapMatchResult(
    val index: Int,
    val matchedLabel: String,
    val score: Int
)

/**
 * Pure Kotlin smart fuzzy UI element matcher for voice Tap commands.
 * Translates Hindi/Devanagari UI words ("सर्च", "सब्सक्राइब", "लाइक", "सेंड", etc.),
 * prioritizes exact/prefix/word/clickable/visible/short-label matches, and avoids off-screen hits.
 */
object ScreenTextMatcher {

    const val MIN_MATCH_SCORE = 62

    private val UI_SYNONYM_MAP: Map<String, String> = linkedMapOf(
        "सब्सक्राइब" to "subscribe",
        "साइन इन" to "sign in",
        "लॉगिन" to "login",
        "खोजो" to "search",
        "सर्च" to "search",
        "लाइक" to "like",
        "शेयर" to "share",
        "कमेंट" to "comment",
        "भेजो" to "send",
        "सेंड" to "send",
        "होम" to "home",
        "शॉर्ट्स" to "shorts",
        "लाइब्रेरी" to "library",
        "सेटिंग्स" to "settings",
        "सेटिंग" to "settings",
        "डाउनलोड" to "download",
        "चलाओ" to "play",
        "प्ले" to "play",
        "पॉज" to "pause",
        "रोको" to "pause",
        "नेक्स्ट" to "next",
        "अगला" to "next",
        "कैंसल" to "cancel",
        "ओके" to "ok",
        "डन" to "done",
        "सेव" to "save",
        "स्किप" to "skip",
        "फॉलो" to "follow",
        "चैट" to "chat",
        "कॉल्स" to "calls",
        "प्रोफाइल" to "profile",
        "मेन्यू" to "menu",
        "मोर" to "more",
        "ऐड" to "add",
        "बैक" to "back",
        "मैसेज" to "message",
        "एडिट" to "edit",
        "कॉपी" to "copy",
        "पेस्ट" to "paste",
        "कंटिन्यू" to "continue",
        "अलाउ" to "allow"
    )

    private val FILLER_TOKENS = setOf(
        "button", "icon", "tab", "option", "par", "pe", "wala", "wali",
        "बटन", "आइकन", "टैब", "ऑप्शन", "वाला", "वाली", "पर", "पे"
    )

    fun normalizeQuery(raw: String): String {
        val translated = translateUiWords(raw.trim().lowercase())
        val cleaned = translated
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return ""
        val filtered = cleaned.split(' ')
            .filter { it.isNotBlank() && it !in FILLER_TOKENS }
            .joinToString(" ")
            .trim()
        return filtered.ifEmpty { cleaned }
    }

    fun findBestMatch(rawQuery: String, candidates: List<TapCandidate>): TapMatchResult? {
        val queryRaw = rawQuery.trim().lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val queryNorm = normalizeQuery(rawQuery)
        if (queryNorm.isEmpty() || candidates.isEmpty()) return null

        val queryTokens = queryNorm.split(' ').filter { it.isNotBlank() }.toSet()

        var bestResult: TapMatchResult? = null
        var bestArea = Int.MAX_VALUE

        for (candidate in candidates) {
            val fields = listOf(candidate.text, candidate.contentDescription, candidate.hintText)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (fields.isEmpty()) continue

            var candidateBestScore = -1
            var candidateBestLabel = fields.first()

            for (rawField in fields) {
                val fieldClean = rawField.lowercase()
                    .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                val fieldTranslated = translateUiWords(fieldClean)
                    .replace(Regex("\\s+"), " ")
                    .trim()

                val baseScore = max(
                    scorePair(queryNorm, fieldTranslated, queryTokens),
                    if (queryRaw.isNotEmpty()) scorePair(queryRaw, fieldClean, queryTokens) else 0
                )
                if (baseScore <= 0) continue

                var adjusted = baseScore
                if (candidate.clickableOrHasClickableAncestor) adjusted += 12
                if (!candidate.visibleAndOnScreen) adjusted -= 30
                // Prefer tight UI labels ("Home") over long sentences containing the word.
                if (fieldTranslated.length <= queryNorm.length + 6) {
                    adjusted += 4
                } else if (fieldTranslated.length > queryNorm.length + 28) {
                    adjusted -= 6
                }

                if (adjusted > candidateBestScore) {
                    candidateBestScore = adjusted
                    candidateBestLabel = rawField
                }
            }

            if (candidateBestScore >= MIN_MATCH_SCORE) {
                val currentBest = bestResult
                val area = if (candidate.areaPx > 0) candidate.areaPx else Int.MAX_VALUE
                if (currentBest == null ||
                    candidateBestScore > currentBest.score ||
                    (candidateBestScore == currentBest.score && area < bestArea)
                ) {
                    bestResult = TapMatchResult(
                        index = candidate.index,
                        matchedLabel = candidateBestLabel,
                        score = candidateBestScore
                    )
                    bestArea = area
                }
            }
        }
        return bestResult
    }

    private fun scorePair(query: String, label: String, queryTokens: Set<String>): Int {
        if (query.isEmpty() || label.isEmpty()) return 0
        if (label == query) return 100
        if (label.startsWith("$query ") || label.startsWith(query)) return 90
        if (hasWholeWordMatch(label, query)) return 84
        if (query.length >= 3 && label.contains(query)) return 76

        val labelTokens = label.split(' ').filter { it.isNotBlank() }.toSet()
        if (queryTokens.size >= 2 && labelTokens.isNotEmpty()) {
            val hits = queryTokens.count { qt -> qt in labelTokens || labelTokens.any { it.contains(qt) && qt.length >= 3 } }
            val ratio = hits.toFloat() / queryTokens.size.toFloat()
            if (ratio >= 0.6f) {
                return (ratio * 82f).toInt()
            }
        }

        if (query.length >= 3 && label.length <= max(24, query.length * 2)) {
            val sim = similarity(query, label)
            if (sim >= 0.72f) {
                return (sim * 80f).toInt()
            }
            // Check single-word token fuzzy match for phrases like "Subscribe button" vs "Subsribe"
            for (tok in labelTokens) {
                if (tok.length >= 3) {
                    val tokSim = similarity(query, tok)
                    if (tokSim >= 0.75f) {
                        return (tokSim * 78f).toInt()
                    }
                }
            }
        }
        return 0
    }

    private fun hasWholeWordMatch(label: String, query: String): Boolean {
        val pattern = Regex("(?<![\\p{L}\\p{M}\\p{N}])${Regex.escape(query)}(?![\\p{L}\\p{M}\\p{N}])")
        return pattern.containsMatchIn(label)
    }

    private fun translateUiWords(input: String): String {
        var result = input
        for ((hi, en) in UI_SYNONYM_MAP) {
            if (result.contains(hi)) {
                result = result.replace(hi, " $en ")
            }
        }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    private fun similarity(a: String, b: String): Float {
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1f
        return 1f - (levenshtein(a, b).toFloat() / maxLen.toFloat())
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
