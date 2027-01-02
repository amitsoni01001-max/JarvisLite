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
    val areaPx: Int,
    val resourceIdHint: String = "",
    val centerYNorm: Int = 500
)

data class TapMatchResult(
    val index: Int,
    val matchedLabel: String,
    val score: Int
)

private data class OrdinalQualifier(
    val cleanedQuery: String,
    val ordinal: Int?,       // 1, 2, 3, ... or -1 for last
    val bias: SpatialBias
)

private enum class SpatialBias { NONE, TOP, BOTTOM }

/**
 * Pure Kotlin smart fuzzy UI element matcher for voice Tap commands.
 * Translates Hindi/Devanagari & Hinglish UI words ("सर्च", "दिल", "घंटी", "बंद", etc.),
 * supports resourceId hints for unlabeled icons, ordinal/spatial qualifiers ("second like",
 * "last follow", "top search"), and prioritizes visible/clickable/tight labels.
 */
object ScreenTextMatcher {

    const val MIN_MATCH_SCORE = 62

    private val UI_SYNONYM_MAP: Map<String, String> = linkedMapOf(
        "सब्सक्राइब" to "subscribe",
        "साइन इन" to "sign in",
        "लॉगआउट" to "logout",
        "लॉगिन" to "login",
        "वीडियो कॉल" to "video call",
        "तीन डॉट" to "more options",
        "खोजो" to "search",
        "सर्च" to "search",
        "लाइक" to "like",
        "हार्ट" to "like",
        "दिल" to "like",
        "शेयर" to "share",
        "फॉरवर्ड" to "forward",
        "कमेंट" to "comment",
        "रिप्लाई" to "reply",
        "जवाब" to "reply",
        "भेजो" to "send",
        "सेंड" to "send",
        "होम" to "home",
        "शॉर्ट्स" to "shorts",
        "लाइब्रेरी" to "library",
        "सेटिंग्स" to "settings",
        "सेटिंग" to "settings",
        "डाउनलोड" to "download",
        "इंस्टॉल" to "install",
        "अपडेट" to "update",
        "चलाओ" to "play",
        "प्ले" to "play",
        "पॉज" to "pause",
        "रोको" to "pause",
        "नेक्स्ट" to "next",
        "अगला" to "next",
        "पिछला" to "previous",
        "कैंसल" to "cancel",
        "सबमिट" to "submit",
        "ओके" to "ok",
        "हाँ" to "yes",
        "यस" to "yes",
        "नहीं" to "no",
        "नो" to "no",
        "डन" to "done",
        "सेव" to "save",
        "स्किप" to "skip",
        "फॉलो" to "follow",
        "चैट" to "chat",
        "कॉल्स" to "calls",
        "कॉल" to "call",
        "कैमरा" to "camera",
        "गैलरी" to "gallery",
        "फोटो" to "gallery",
        "अटैच" to "attach",
        "माइक" to "mic",
        "नोटिफिकेशन" to "notifications",
        "घंटी" to "notifications",
        "अकाउंट" to "account",
        "प्रोफाइल" to "profile",
        "मेन्यू" to "menu",
        "मोर" to "more",
        "ऐड" to "add",
        "वापस" to "back",
        "पीछे" to "back",
        "बैक" to "back",
        "खोलो" to "open",
        "बंद" to "close",
        "क्रॉस" to "close",
        "कट" to "close",
        "डिलीट" to "delete",
        "हटाओ" to "delete",
        "रीलोड" to "refresh",
        "रिफ्रेश" to "refresh",
        "फुलस्क्रीन" to "fullscreen",
        "म्यूट" to "mute",
        "मैसेज" to "message",
        "एडिट" to "edit",
        "कॉपी" to "copy",
        "पेस्ट" to "paste",
        "कंटिन्यू" to "continue",
        "अलाउ" to "allow",
        // Common Hinglish phonetic spellings
        "sarch" to "search",
        "subscraib" to "subscribe",
        "seting" to "settings",
        "shere" to "share",
        "koment" to "comment",
        "vidio" to "video"
    )

    private val FILLER_TOKENS = setOf(
        "button", "btn", "icon", "tab", "option", "par", "pe", "ko", "wala", "wali",
        "बटन", "आइकन", "टैब", "ऑप्शन", "वाला", "वाली", "पर", "पे", "को"
    )

    private val GENERIC_RESOURCE_IDS = setOf(
        "root", "content", "container", "frame", "layout", "wrapper", "body",
        "main", "parent", "child", "item", "row", "list", "recycler", "scroll",
        "text", "text1", "text2", "title", "subtitle", "label", "icon", "image",
        "img", "view", "btn", "button", "action", "menu", "toolbar", "header",
        "footer", "divider", "spacer", "background", "bg", "overlay", "stub"
    )

    private val ORDINAL_WORDS: Map<String, Int> = mapOf(
        "first" to 1, "1st" to 1, "pehla" to 1, "pehli" to 1, "पहला" to 1, "पहली" to 1,
        "second" to 2, "2nd" to 2, "dusra" to 2, "doosra" to 2, "dusri" to 2, "दूसरा" to 2, "दूसरी" to 2,
        "third" to 3, "3rd" to 3, "teesra" to 3, "tisra" to 3, "तीसरा" to 3, "तीसरी" to 3,
        "fourth" to 4, "4th" to 4, "chautha" to 4, "चौथा" to 4,
        "last" to -1, "aakhri" to -1, "akhri" to -1, "आखिरी" to -1
    )

    private val TOP_WORDS = setOf("top", "upar", "ऊपर")
    private val BOTTOM_WORDS = setOf("bottom", "neeche", "niche", "नीचे")

    /**
     * Converts Android viewIdResourceName like "com.whatsapp:id/ic_send_button" into "send".
     */
    fun sanitizeResourceIdHint(viewIdResourceName: String?): String {
        if (viewIdResourceName.isNullOrBlank()) return ""
        val afterPkg = viewIdResourceName.substringAfter(":id/", viewIdResourceName.substringAfterLast('/'))
        var clean = afterPkg.trim().lowercase()
        if (clean.isEmpty()) return ""
        for (prefix in listOf("ic_", "iv_", "btn_", "tv_", "img_", "action_", "menu_", "fab_", "ib_")) {
            if (clean.startsWith(prefix)) {
                clean = clean.removePrefix(prefix)
            }
        }
        for (suffix in listOf("_btn", "_button", "_icon", "_view", "_container", "_layout", "_img", "_iv", "_tv")) {
            if (clean.endsWith(suffix)) {
                clean = clean.removeSuffix(suffix)
            }
        }
        clean = clean
            .replace(Regex("[_\\-.]+"), " ")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.length < 2) return ""
        val words = clean.split(' ').filter { it.isNotBlank() && it !in GENERIC_RESOURCE_IDS && !it.all(Char::isDigit) }
        val result = words.joinToString(" ").trim()
        return if (result.length < 2 || result in GENERIC_RESOURCE_IDS) "" else result
    }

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

    private fun parseOrdinalAndPosition(raw: String): OrdinalQualifier {
        val tokens = raw.trim().lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.size <= 1) {
            return OrdinalQualifier(raw.trim(), ordinal = null, bias = SpatialBias.NONE)
        }
        var ordinal: Int? = null
        var bias = SpatialBias.NONE
        val kept = mutableListOf<String>()
        for (tok in tokens) {
            when {
                ordinal == null && tok in ORDINAL_WORDS -> ordinal = ORDINAL_WORDS[tok]
                bias == SpatialBias.NONE && tok in TOP_WORDS -> bias = SpatialBias.TOP
                bias == SpatialBias.NONE && tok in BOTTOM_WORDS -> bias = SpatialBias.BOTTOM
                else -> kept.add(tok)
            }
        }
        val cleaned = kept.joinToString(" ").trim()
        return if (cleaned.isEmpty()) {
            OrdinalQualifier(raw.trim(), ordinal = null, bias = SpatialBias.NONE)
        } else {
            OrdinalQualifier(cleaned, ordinal = ordinal, bias = bias)
        }
    }

    fun findBestMatch(rawQuery: String, candidates: List<TapCandidate>): TapMatchResult? {
        if (rawQuery.isBlank() || candidates.isEmpty()) return null
        val qualifier = parseOrdinalAndPosition(rawQuery)
        val effectiveQuery = qualifier.cleanedQuery
        val queryRaw = effectiveQuery.trim().lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val queryNorm = normalizeQuery(effectiveQuery)
        if (queryNorm.isEmpty()) return null

        val queryTokens = queryNorm.split(' ').filter { it.isNotBlank() }.toSet()
        val qualifying = mutableListOf<Triple<TapMatchResult, Int, Int>>() // result, area, centerYNorm

        for (candidate in candidates) {
            val primaryFields = listOf(candidate.text, candidate.contentDescription, candidate.hintText)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val resHint = candidate.resourceIdHint.trim()
            if (primaryFields.isEmpty() && resHint.isEmpty()) continue

            var candidateBestScore = -1
            var candidateBestLabel = primaryFields.firstOrNull() ?: resHint

            fun evaluateField(rawField: String, penalty: Int) {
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
                if (baseScore <= 0) return

                var adjusted = baseScore - penalty
                if (candidate.clickableOrHasClickableAncestor) adjusted += 12
                if (!candidate.visibleAndOnScreen) adjusted -= 30
                // Prefer tight UI labels ("Home") over long sentences containing the word.
                if (fieldTranslated.length <= queryNorm.length + 6) {
                    adjusted += 4
                } else if (fieldTranslated.length > queryNorm.length + 28) {
                    adjusted -= 6
                }
                if (qualifier.bias == SpatialBias.TOP && candidate.centerYNorm < 380) {
                    adjusted += 8
                } else if (qualifier.bias == SpatialBias.BOTTOM && candidate.centerYNorm > 620) {
                    adjusted += 8
                }

                if (adjusted > candidateBestScore) {
                    candidateBestScore = adjusted
                    candidateBestLabel = rawField
                }
            }

            for (field in primaryFields) {
                evaluateField(field, penalty = 0)
            }
            if (resHint.isNotEmpty()) {
                evaluateField(resHint, penalty = 3)
            }

            if (candidateBestScore >= MIN_MATCH_SCORE) {
                val area = if (candidate.areaPx > 0) candidate.areaPx else Int.MAX_VALUE
                qualifying.add(
                    Triple(
                        TapMatchResult(
                            index = candidate.index,
                            matchedLabel = candidateBestLabel,
                            score = candidateBestScore
                        ),
                        area,
                        candidate.centerYNorm
                    )
                )
            }
        }

        if (qualifying.isEmpty()) return null

        val requestedOrdinal = qualifier.ordinal
        if (requestedOrdinal != null && qualifying.size >= 2) {
            val topScore = qualifying.maxOf { it.first.score }
            val strong = qualifying
                .filter { it.first.score >= max(MIN_MATCH_SCORE, topScore - 16) }
                .sortedWith(compareBy<Triple<TapMatchResult, Int, Int>> { it.third }.thenBy { it.second })
            if (strong.size >= 2) {
                val chosen = if (requestedOrdinal == -1) {
                    strong.last()
                } else {
                    strong[(requestedOrdinal - 1).coerceIn(0, strong.lastIndex)]
                }
                return chosen.first
            }
        }

        var best = qualifying.first()
        for (i in 1 until qualifying.size) {
            val item = qualifying[i]
            if (item.first.score > best.first.score ||
                (item.first.score == best.first.score && item.second < best.second)
            ) {
                best = item
            }
        }
        return best.first
    }

    private fun scorePair(query: String, label: String, queryTokens: Set<String>): Int {
        if (query.isEmpty() || label.isEmpty()) return 0
        if (label == query) return 100
        if (label.startsWith("$query ") || label.startsWith(query)) return 90
        if (hasWholeWordMatch(label, query)) return 84
        if (query.length >= 3 && label.contains(query)) return 76

        val labelTokens = label.split(' ').filter { it.isNotBlank() }.toSet()
        if (queryTokens.size >= 2 && labelTokens.isNotEmpty()) {
            val hits = queryTokens.count { qt ->
                qt in labelTokens ||
                    labelTokens.any { lt ->
                        (lt.contains(qt) && qt.length >= 3) ||
                            (lt.startsWith(qt) && qt.length >= 2) ||
                            (qt.length >= 3 && lt.length >= 3 && similarity(qt, lt) >= 0.72f)
                    }
            }
            val ratio = hits.toFloat() / queryTokens.size.toFloat()
            if (ratio >= 0.6f) {
                return (ratio * 84f).toInt()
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
