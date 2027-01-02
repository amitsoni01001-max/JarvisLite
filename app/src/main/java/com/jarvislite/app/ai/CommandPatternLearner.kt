package com.jarvislite.app.ai

import com.jarvislite.app.executor.TimerParser
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.LearnedCommandPattern
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin personal command pattern learner and screen-vision necessity classifier.
 * Learns frequently spoken Hindi/Hinglish/English phrasing habits so repeat commands execute
 * in <10 ms on-device (still routed through SafetyPolicy) without calling Gemini.
 */
object CommandPatternLearner {

    const val MAX_LEARNED_PATTERNS = 40
    const val MIN_AUTO_RECALL_HITS = 2
    const val FUZZY_MATCH_THRESHOLD = 0.88f

    private val OPPOSITE_PAIRS = listOf(
        "on" to "off",
        "up" to "down",
        "chalu" to "band",
        "kam" to "badhao",
        "kam" to "zyada",
        "mute" to "unmute",
        "back" to "home",
        "left" to "right",
        "start" to "stop",
        "shuru" to "band"
    )

    private val FILLER_TOKENS = setOf(
        "please", "plz", "zara", "jara", "bhai", "yaar", "sir", "boss",
        "hey", "ok", "okay", "jarvis", "jarvish", "jarves",
        "जार्विस", "जर्विस", "प्लीज", "ज़रा", "जरा"
    )

    private val DYNAMIC_SCREEN_PREFIXES = listOf(
        "tap_id:", "tap_xy:", "long_press_xy:", "type_into:"
    )

    private val NON_SCREEN_ACTIONS = setOf(
        ActionType.TOGGLE_FLASHLIGHT,
        ActionType.ADJUST_VOLUME,
        ActionType.SET_TIMER,
        ActionType.SET_ALARM,
        ActionType.OPEN_APP,
        ActionType.OPEN_CAMERA,
        ActionType.OPEN_SCANNER,
        ActionType.OPEN_SETTINGS,
        ActionType.DEVICE_STATUS,
        ActionType.MEDIA_CONTROL,
        ActionType.QUICK_NOTE,
        ActionType.MAKE_CALL,
        ActionType.SEND_WHATSAPP,
        ActionType.SEND_SMS,
        ActionType.NAVIGATE_MAPS,
        ActionType.SCREEN_CAST,
        ActionType.TAKE_SCREENSHOT,
        ActionType.SCREEN_RECORD
    )

    private val VISION_KEYWORDS = listOf(
        "screen", "tap", "click", "press", "button", "daba", "dabao", "type", "likho",
        "read", "padho", "dikhao", "dikh raha", "kya hai", "first", "second", "third",
        "pehla", "doosra", "dusra", "upar", "neeche", "niche", "scroll", "swipe",
        "select", "choose", "is par", "yeh", "ye ", "yahan", "wahan", "search bar",
        "back", "home", "recents", "notification", "स्क्रीन", "टैप", "क्लिक", "दबाओ"
    )

    fun normalizePhrase(raw: String): String {
        val cleaned = TimerParser.normalizeDevanagariText(raw)
            .lowercase()
            .replace("hey jarvis", " ")
            .replace("ok jarvis", " ")
            .replace("okay jarvis", " ")
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isEmpty()) return ""
        return cleaned
            .split(' ')
            .filter { it.isNotBlank() && it !in FILLER_TOKENS }
            .joinToString(" ")
            .trim()
    }

    fun isLearnable(rawPhrase: String, action: AssistantAction): Boolean {
        val trimmed = rawPhrase.trim()
        if (trimmed.isEmpty() || trimmed.equals("(Voice command)", ignoreCase = true)) return false
        if (trimmed.length !in 2..90) return false
        if (action.action == ActionType.NONE) return false
        if (action.isLowConfidence || action.isSensitiveScreenTarget) return false

        val normalized = normalizePhrase(trimmed)
        if (normalized.length < 2) return false

        if (action.action == ActionType.SCREEN_ACTION) {
            val lowerTarget = action.target.trim().lowercase()
            if (DYNAMIC_SCREEN_PREFIXES.any { lowerTarget.startsWith(it) }) {
                return false
            }
        }

        val allowsBlankTarget = action.action in setOf(
            ActionType.OPEN_CAMERA,
            ActionType.OPEN_SCANNER,
            ActionType.DEVICE_STATUS,
            ActionType.SCREEN_CAST,
            ActionType.TAKE_SCREENSHOT
        )
        if (!allowsBlankTarget && action.target.isBlank()) {
            return false
        }
        return true
    }

    /**
     * Classifies whether a user utterance while Live Screen Cast is ON is asking to inspect,
     * explain, translate, summarize, solve, OCR, or fact-check the current screen (rather than
     * issuing a tap/click/scroll/type/app-control command).
     */
    fun isLiveScreenVisualQuestion(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        if (lower.isEmpty()) return false
        val actionVerbs = listOf(
            "tap ", "click ", "press ", "touch ", "select ", "long press", "hold ",
            "dabao", "davao", "daba do", "scroll", "swipe", "type ", "likho", "open ",
            "kholo", "torch", "volume", "alarm", "timer", "reminder", "screenshot",
            "record", "cast off", "cast on", "band karo", "chalu karo", "call ",
            "whatsapp", "sms ", "go back", "go home", "note "
        )
        if (actionVerbs.any { lower.contains(it) }) return false
        val questionSignals = listOf(
            "screen par kya", "is screen", "screen explain", "explain this", "explain screen",
            "ye kya hai", "yeh kya hai", "what is this", "what's on", "whats on",
            "iska matlab", "translate", "anuvad", "summarize", "summary", "saar",
            "solve", "hal karo", "read this", "ise padho", "padh kar batao", "padho",
            "who is this", "ye kaun hai", "yeh kaun hai", "iska price", "kitne ka",
            "kaisa hai", "ocr", "extract text", "text nikalo", "verify", "fact check",
            "samjhao", "batao kya likha", "kya likha hai", "is photo", "is image",
            "is article", "is video", "details batao", "aur detail"
        )
        return questionSignals.any { lower.contains(it) }
    }

    fun recordExecution(
        existing: List<LearnedCommandPattern>,
        rawPhrase: String,
        action: AssistantAction,
        nowMs: Long = System.currentTimeMillis()
    ): List<LearnedCommandPattern> {
        if (!isLearnable(rawPhrase, action)) return existing

        val normalized = normalizePhrase(rawPhrase)
        val cleanSample = rawPhrase.trim().take(80)
        val cleanTarget = action.target.trim()
        val cleanReply = action.spokenReply.trim().ifBlank { "Done, sir." }

        val mutable = existing.toMutableList()
        val matchIdx = mutable.indexOfFirst { it.normalizedPhrase == normalized }
        if (matchIdx >= 0) {
            val old = mutable[matchIdx]
            val sameIntent = old.action == action.action &&
                old.target.equals(cleanTarget, ignoreCase = true)
            mutable[matchIdx] = if (sameIntent) {
                old.copy(
                    samplePhrase = cleanSample,
                    spokenReply = cleanReply,
                    hitCount = old.hitCount + 1,
                    lastUsedMs = nowMs
                )
            } else {
                old.copy(
                    samplePhrase = cleanSample,
                    action = action.action,
                    target = cleanTarget,
                    spokenReply = cleanReply,
                    hitCount = 1,
                    lastUsedMs = nowMs
                )
            }
        } else {
            mutable.add(
                LearnedCommandPattern(
                    id = "pat_${nowMs}_${normalized.hashCode().toUInt()}",
                    normalizedPhrase = normalized,
                    samplePhrase = cleanSample,
                    action = action.action,
                    target = cleanTarget,
                    spokenReply = cleanReply,
                    hitCount = 1,
                    pinned = false,
                    lastUsedMs = nowMs
                )
            )
        }

        return mutable
            .sortedWith(
                compareByDescending<LearnedCommandPattern> { it.pinned }
                    .thenByDescending { it.hitCount }
                    .thenByDescending { it.lastUsedMs }
            )
            .take(MAX_LEARNED_PATTERNS)
    }

    fun findBestMatch(
        rawInput: String,
        patterns: List<LearnedCommandPattern>,
        requireEstablished: Boolean = true
    ): LearnedCommandPattern? {
        val query = normalizePhrase(rawInput)
        if (query.isEmpty() || patterns.isEmpty()) return null

        val candidates = if (requireEstablished) {
            patterns.filter { it.pinned || it.hitCount >= MIN_AUTO_RECALL_HITS }
        } else {
            patterns
        }
        if (candidates.isEmpty()) return null

        candidates.firstOrNull { it.normalizedPhrase == query }?.let { return it }

        val queryTokens = query.split(' ').filter { it.isNotBlank() }.toSet()
        val queryDigits = extractDigits(query)
        var bestPattern: LearnedCommandPattern? = null
        var bestScore = 0f

        for (candidate in candidates) {
            val candNorm = candidate.normalizedPhrase
            if (candNorm.isEmpty()) continue
            // Never fuzzy-match different numbers (e.g., "5 minute timer" vs "2 minute timer").
            if (extractDigits(candNorm) != queryDigits) continue
            val candTokens = candNorm.split(' ').filter { it.isNotBlank() }.toSet()
            // Never fuzzy-match opposite-polarity commands (e.g., "torch on" vs "torch off").
            if (hasPolarityConflict(queryTokens, candTokens)) continue

            if (queryTokens.size == 1 && candTokens.size == 1) {
                val dist = levenshteinDistance(query, candNorm)
                if (query.length >= 4 && dist <= 1) {
                    val sim = 1f - dist.toFloat() / max(query.length, candNorm.length).toFloat()
                    if (sim > bestScore) {
                        bestScore = sim
                        bestPattern = candidate
                    }
                }
                continue
            }

            val unionSize = (queryTokens union candTokens).size
            val jaccard = if (unionSize > 0) {
                (queryTokens intersect candTokens).size.toFloat() / unionSize.toFloat()
            } else {
                0f
            }
            val maxLen = max(query.length, candNorm.length)
            val editSim = if (maxLen > 0) {
                1f - (levenshteinDistance(query, candNorm).toFloat() / maxLen.toFloat())
            } else {
                0f
            }
            val combined = 0.65f * jaccard + 0.35f * editSim
            if (combined >= FUZZY_MATCH_THRESHOLD && combined > bestScore) {
                bestScore = combined
                bestPattern = candidate
            }
        }
        return bestPattern
    }

    private fun extractDigits(text: String): List<String> {
        return Regex("\\d+").findAll(text).map { it.value }.toList()
    }

    private fun hasPolarityConflict(queryTokens: Set<String>, candTokens: Set<String>): Boolean {
        for ((a, b) in OPPOSITE_PAIRS) {
            if ((a in queryTokens && b in candTokens) || (b in queryTokens && a in candTokens)) {
                return true
            }
        }
        return false
    }

    fun toAssistantAction(pattern: LearnedCommandPattern, originalInput: String): AssistantAction {
        val safeTarget = escapeJson(pattern.target)
        val safeReply = escapeJson(pattern.spokenReply)
        val rawJson = """{"source":"learned_pattern","action":"${pattern.action.wireName}","target":"$safeTarget","spoken_reply":"$safeReply","hits":${pattern.hitCount}}"""
        return AssistantAction(
            action = pattern.action,
            rawActionName = pattern.action.wireName,
            target = pattern.target,
            spokenReply = pattern.spokenReply,
            rawJson = rawJson,
            transcript = originalInput,
            isLowConfidence = false,
            isSensitiveScreenTarget = false
        )
    }

    fun formatForPrompt(
        patterns: List<LearnedCommandPattern>,
        enabled: Boolean
    ): String {
        if (!enabled || patterns.isEmpty()) return ""
        val top = patterns
            .sortedWith(
                compareByDescending<LearnedCommandPattern> { it.pinned }
                    .thenByDescending { it.hitCount }
                    .thenByDescending { it.lastUsedMs }
            )
            .take(12)

        return buildString {
            appendLine(
                "USER'S LEARNED COMMAND PATTERNS (The user frequently uses these phrasing habits; follow them accurately):"
            )
            top.forEachIndexed { idx, p ->
                val cleanPhrase = p.samplePhrase.replace("\"", "'").take(64)
                val cleanTarget = p.target.replace("\"", "'").take(64)
                append("- \"$cleanPhrase\" -> ${p.action.wireName}(\"$cleanTarget\") [${p.hitCount}x]")
                if (idx < top.lastIndex) appendLine()
            }
        }
    }

    /**
     * Speed optimizer: decides whether a command actually requires capturing a live screenshot
     * for Gemini Vision, saving 500–1800ms on pure device commands.
     */
    fun needsScreenVision(command: String): Boolean {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return false
        val local = LocalCommandParser.parse(trimmed)
        if (local != null && local.action in NON_SCREEN_ACTIONS) {
            return false
        }
        val lower = TimerParser.normalizeDevanagariText(trimmed).lowercase()

        if (VISION_KEYWORDS.any { lower.contains(it) }) {
            return true
        }

        return local == null || local.action !in NON_SCREEN_ACTIONS
    }

    private fun levenshteinDistance(a: String, b: String): Int {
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

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", " ")
            .replace("\r", " ")
    }
}
