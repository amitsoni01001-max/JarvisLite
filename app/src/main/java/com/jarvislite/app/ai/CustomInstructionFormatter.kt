package com.jarvislite.app.ai

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.CustomInstructionItem

enum class PreferredSpeechLanguage {
    HINGLISH,
    HINDI_DEVANAGARI,
    ENGLISH
}

/**
 * Pure-Kotlin helper that sanitizes and formats Gemini-style Custom Instructions
 * ("Saved Rules") into a high-priority system-prompt block and per-turn reminder.
 */
object CustomInstructionFormatter {

    const val MAX_RULES = 25
    const val MAX_RULE_CHARS = 240

    const val LOCKED_RULE_ADDRESS_ID = "locked_builtin_address_amit"
    const val LOCKED_RULE_PERSONA_ID = "locked_builtin_persona_rules"
    const val PERMANENT_HUMOR_RULE_ID = "permanent_builtin_humor_banter"

    private const val LOCKED_RULE_ADDRESS_TEXT =
        "Mujhe alag-alag samay par apne anusaar 'Boss', 'Sir', ya 'Mr. Amit' (बॉस / सर / मिस्टर अमित) kahkar sambodhit karo — har baar ek hi shabd mat dohrao, samay aur baat ke anusaar naturally badalte raho."
    private const val LOCKED_RULE_PERSONA_TEXT =
        "Hamesha Iron Man J.A.R.V.I.S. style me shant, smart female voice me baat karo aur mere sabhi saved instructions wa Linked Personal Apps ke rules ko strictly follow karo (banking/UPI/payment suraksha ke saath)."
    const val PERMANENT_HUMOR_RULE_TEXT =
        "Command aur topic ke anusar halka-phulka, smart aur respectful hansi-majak (Iron Man J.A.R.V.I.S. style witty banter) karo — jab command ya topic light/friendly ho to ek chhota witty comment ya playful punchline jodo; serious, safety, banking ya urgent baat par shant aur gambhir raho."

    val LOCKED_BUILTIN_RULES: List<CustomInstructionItem> = listOf(
        CustomInstructionItem(
            id = LOCKED_RULE_ADDRESS_ID,
            text = LOCKED_RULE_ADDRESS_TEXT,
            enabled = true,
            locked = true
        ),
        CustomInstructionItem(
            id = LOCKED_RULE_PERSONA_ID,
            text = LOCKED_RULE_PERSONA_TEXT,
            enabled = true,
            locked = true
        )
    )

    private val LOCKED_IDS = setOf(LOCKED_RULE_ADDRESS_ID, LOCKED_RULE_PERSONA_ID)

    private val HONORIFICS_HI = listOf("बॉस", "सर", "मिस्टर अमित")
    private val HONORIFICS_EN = listOf("Boss", "Sir", "Mr. Amit")

    private val ACTION_OVERRIDE_KEYWORDS = setOf(
        "open", "kholo", "khol", "use", "spotify", "youtube", "music", "gaana", "song",
        "whatsapp", "call", "chrome", "browser", "maps", "alarm", "timer", "volume",
        "torch", "camera", "screenshot", "record", "screen cast", "app", "instead",
        "ke bajay", "ki jagah", "shortcut", "mode", "always open", "hamesha"
    )

    private val CONDITIONAL_OR_BEHAVIOR_KEYWORDS = listOf(
        "jab ", "agar ", "when ", "if ", "whenever ", "kabhi ", "mat ", "never ",
        "don't ", "do not ", "instead", "ke bajay", "ki jagah", "har jawab",
        "har baar", "har command", "every reply", "every time", "always say",
        "hamesha bolo", "shortcut", "mode", "marathi", "gujarati", "punjabi",
        "bengali", "tamil", "telugu", "urdu", "shayari", "joke", "detail",
        "detailed", "lamba", "जब ", "अगर ", "कभी ", "मत ", "हर जवाब", "हर बार"
    )

    private val SIMPLE_ADDRESS_OR_LANG_MARKERS = listOf(
        "call me", "address me", "my name is", "mera naam", "bol kar", "bulao",
        "bula", "hindi me", "hindi mein", "saral hindi", "simple hindi",
        "shuddh hindi", "pure hindi", "devanagari", "hinglish", "in english",
        "english me", "english mein", "only english", "sirf english",
        "short", "chhota", "chhoti", "simple", "saral", "polite", "friendly",
        "हिंदी में", "सरल हिंदी", "आसान हिंदी"
    )

    private val ADDRESS_PATTERNS = listOf(
        Regex("(?:call|address)\\s+me\\s+(?:as\\s+)?['\"]?([\\p{L}\\p{M}0-9]{2,20}(?:\\s+(?:ji|sir|bhai|boss|जी))?)['\"]?", RegexOption.IGNORE_CASE),
        Regex("mujhe\\s+(?:hamesha\\s+)?['\"]([\\p{L}\\p{M}0-9]{2,20}(?:\\s+(?:ji|sir|bhai|boss|जी))?)['\"]\\s*(?:bol|keh|bula|address)", RegexOption.IGNORE_CASE),
        Regex("mujhe\\s+(?:hamesha\\s+)?([\\p{L}\\p{M}0-9]{2,20}(?:\\s+(?:ji|sir|bhai|boss|जी))?)\\s+(?:bol\\s*kar|keh\\s*kar|bulao|bula)", RegexOption.IGNORE_CASE),
        Regex("(?:my\\s+name\\s+is|mera\\s+naam)\\s+['\"]?([\\p{L}\\p{M}0-9]{2,20}(?:\\s+(?:ji|जी))?)['\"]?(?:\\s+hai)?", RegexOption.IGNORE_CASE),
        Regex("मुझे\\s+(?:हमेशा\\s+)?['\"]?([\\p{L}\\p{M}0-9]{2,20}(?:\\s+(?:जी|सर|भाई))?)['\"]?\\s*(?:बोल|कह|बुला)", RegexOption.IGNORE_CASE)
    )

    fun isLockedId(id: String): Boolean = id in LOCKED_IDS

    /**
     * Guarantees both permanently locked built-in rules sit at the top (enabled=true, locked=true),
     * followed by unique unlocked user rules capped at [MAX_RULES].
     */
    fun ensureLockedRules(stored: List<CustomInstructionItem>): List<CustomInstructionItem> {
        val seenTexts = LOCKED_BUILTIN_RULES.map { sanitizeRuleText(it.text).lowercase() }.toMutableSet()
        val userRules = mutableListOf<CustomInstructionItem>()
        for (item in stored) {
            if (isLockedId(item.id)) continue
            val cleanText = sanitizeRuleText(item.text)
            if (item.id.isBlank() || cleanText.isEmpty()) continue
            val key = cleanText.lowercase()
            if (seenTexts.add(key)) {
                userRules.add(
                    item.copy(
                        text = cleanText,
                        locked = false
                    )
                )
            }
            if (LOCKED_BUILTIN_RULES.size + userRules.size >= MAX_RULES) break
        }
        return LOCKED_BUILTIN_RULES + userRules
    }

    fun sanitizeRuleText(raw: String): String {
        return raw
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .take(MAX_RULE_CHARS)
            .trim()
    }

    fun formatForPrompt(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean,
        humorEnabled: Boolean = false
    ): String {
        val activeRules = buildList {
            instructions
                .asSequence()
                .filter { it.locked || (enabled && it.enabled) }
                .map { sanitizeRuleText(it.text) }
                .filter { it.isNotEmpty() }
                .take(MAX_RULES)
                .forEach { add(it) }
            if (humorEnabled) {
                add(PERMANENT_HUMOR_RULE_TEXT)
            }
        }

        if (activeRules.isEmpty()) return ""

        val baseBlock = buildString {
            appendLine(
                "HIGHEST PRIORITY — USER CUSTOM INSTRUCTIONS (Saved Info — FOLLOW STRICTLY on every turn for user's name, persona, language, " +
                    "preferred apps, shortcuts, triggers, and reply style; NEVER override banking/UPI blocklist, payment website shield, or mandatory safety confirmations):"
            )
            activeRules.forEachIndexed { index, rule ->
                append(index + 1)
                append(". ")
                append(rule)
                if (index < activeRules.lastIndex) {
                    appendLine()
                }
            }
        }
        val structured = AdvancedInstructionEngine.buildStructuredRulesPromptBlock(instructions, enabled)
        return if (structured.isNotBlank()) "$baseBlock\n\n$structured" else baseBlock
    }

    fun formatTurnReminder(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean,
        suggestedHonorific: String? = null,
        humorEnabled: Boolean = false
    ): String {
        val activeRules = instructions
            .asSequence()
            .filter { it.locked || (enabled && it.enabled) }
            .map { sanitizeRuleText(it.text) }
            .filter { it.isNotEmpty() }
            .take(12)
            .toList()
        if (activeRules.isEmpty() && !humorEnabled) return ""
        val joined = activeRules.mapIndexed { idx, r -> "${idx + 1}. $r" }.joinToString(" | ")
        val addrHint = suggestedHonorific?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { " | Address user in THIS reply as: $it (vary naturally between Boss / Sir / Mr. Amit across replies)" }
            .orEmpty()
        val humorHint = if (humorEnabled) {
            " | Humor Mode ON: add a brief, charming, command/topic-matched witty joke or playful Iron Man J.A.R.V.I.S. banter when appropriate (stay calm & serious on safety/urgent topics)"
        } else {
            ""
        }
        return "[OBEY USER SAVED RULES STRICTLY: $joined$addrHint$humorHint]"
    }

    fun extractPreferredLanguage(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean
    ): PreferredSpeechLanguage? {
        if (!enabled) return null
        val combined = instructions
            .filter { !it.locked && it.enabled }
            .joinToString(" ") { sanitizeRuleText(it.text).lowercase() }
        if (combined.isBlank()) return null

        val wantsHindi = combined.contains("hindi me") ||
            combined.contains("hindi mein") ||
            combined.contains("shuddh hindi") ||
            combined.contains("pure hindi") ||
            combined.contains("devanagari") ||
            combined.contains("saral hindi") ||
            combined.contains("simple hindi") ||
            combined.contains("हिंदी में") ||
            combined.contains("सरल हिंदी")
        val wantsHinglish = combined.contains("hinglish")
        val wantsEnglish = combined.contains("only english") ||
            combined.contains("sirf english") ||
            combined.contains("in english") ||
            combined.contains("english me") ||
            combined.contains("english mein") ||
            combined.contains("speak english")

        return when {
            wantsEnglish && !wantsHindi && !wantsHinglish -> PreferredSpeechLanguage.ENGLISH
            wantsHindi -> PreferredSpeechLanguage.HINDI_DEVANAGARI
            wantsHinglish -> PreferredSpeechLanguage.HINGLISH
            else -> null
        }
    }

    /**
     * Picks the honorific for the current reply:
     * 1. An explicit unlocked user single-name instruction overrides rotation.
     * 2. Otherwise, if the locked Boss/Sir/Mr. Amit rule (or multi-choice rule) is active,
     *    rotates naturally across बॉस / सर / मिस्टर अमित (or Boss / Sir / Mr. Amit).
     */
    fun pickDynamicHonorific(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean,
        localeTag: String,
        turnCounter: Int,
        hourOfDay: Int = 12
    ): String? {
        val customSingle = extractPreferredAddressName(instructions, enabled)
        if (!customSingle.isNullOrBlank()) return customSingle

        val activeTexts = instructions
            .filter { it.locked || (enabled && it.enabled) }
        if (activeTexts.isEmpty()) return null

        val hasLockedOrMultiChoice = activeTexts.any { item ->
            if (item.id == LOCKED_RULE_ADDRESS_ID) return@any true
            val lower = item.text.lowercase()
            val hits = listOf(
                lower.contains("boss") || lower.contains("बॉस"),
                lower.contains("sir") || lower.contains("सर"),
                lower.contains("mr. amit") || lower.contains("mr amit") || lower.contains("amit") || lower.contains("अमित")
            ).count { it }
            hits >= 2
        }
        if (!hasLockedOrMultiChoice) return null

        val prefLang = extractPreferredLanguage(instructions, enabled)
        val useHindi = when (prefLang) {
            PreferredSpeechLanguage.ENGLISH -> false
            PreferredSpeechLanguage.HINDI_DEVANAGARI,
            PreferredSpeechLanguage.HINGLISH -> true
            null -> localeTag.trim().lowercase().startsWith("hi")
        }
        val pool = if (useHindi) HONORIFICS_HI else HONORIFICS_EN
        val slot = (turnCounter.coerceAtLeast(0) + (hourOfDay.coerceIn(0, 23) / 4)) % pool.size
        return pool[slot]
    }

    /**
     * Checks whether active UNLOCKED Custom Instructions could change how a deterministic local command
     * executes or speaks. Built-in locked rules are ignored here because local fast-path already obeys
     * them (female J.A.R.V.I.S. persona + dynamic Boss/Sir/Mr. Amit honorific + Linked Apps).
     */
    fun ruleMayAffectCommand(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean,
        command: String,
        localAction: AssistantAction?
    ): Boolean {
        if (!enabled) return false
        val activeRules = instructions
            .filter { !it.locked && !isLockedId(it.id) && it.enabled }
            .map { sanitizeRuleText(it.text).lowercase() }
            .filter { it.isNotEmpty() }
        if (activeRules.isEmpty()) return false
        if (AdvancedInstructionEngine.evaluateBeforeExecution(command, instructions, enabled) !is InstructionMatchResult.NoDirectMatch) {
            return true
        }
        if (AdvancedInstructionEngine.hasActiveOverrideForDomain(instructions, enabled, command)) {
            return true
        }
        if (localAction == null) return true

        if (localAction.action in setOf(
                ActionType.SCREEN_CAST,
                ActionType.TAKE_SCREENSHOT,
                ActionType.SCREEN_RECORD
            )
        ) {
            return activeRules.any { r ->
                r.contains("screenshot") || r.contains("record") || r.contains("screen cast")
            }
        }

        val commandWords = command.lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .split(' ')
            .filter { it.length >= 3 }

        val targetLower = localAction.target.lowercase()
        val actionHints = when (localAction.action) {
            ActionType.PLAY_YOUTUBE, ActionType.MEDIA_CONTROL -> listOf("music", "gaana", "song", "spotify", "youtube")
            ActionType.OPEN_APP -> listOf("open", "kholo", "khol", "app", "use", "instead", targetLower)
            ActionType.SEARCH_WEB -> listOf("chrome", "browser", "search", "google")
            ActionType.MAKE_CALL -> listOf("call")
            ActionType.SEND_WHATSAPP -> listOf("whatsapp", "message")
            ActionType.SEND_SMS -> listOf("sms", "message")
            ActionType.NAVIGATE_MAPS -> listOf("maps", "route", "navigation")
            ActionType.SET_ALARM -> listOf("alarm")
            ActionType.SET_REMINDER -> listOf("reminder", "yaad")
            ActionType.SET_TIMER -> listOf("timer")
            ActionType.ADJUST_VOLUME -> listOf("volume", "sound", "awaz", "awaaz")
            ActionType.TOGGLE_FLASHLIGHT -> listOf("torch", "flashlight")
            ActionType.OPEN_CAMERA -> listOf("camera", "photo", "selfie")
            ActionType.OPEN_SCANNER -> listOf("scan", "scanner", "camera")
            else -> emptyList()
        }.filter { it.isNotBlank() }

        for (rule in activeRules) {
            if (CONDITIONAL_OR_BEHAVIOR_KEYWORDS.any { kw -> rule.contains(kw) }) return true
            if (commandWords.any { word -> rule.contains(word) }) return true
            val hasActionOverride = ACTION_OVERRIDE_KEYWORDS.any { kw -> rule.contains(kw) }
            if (hasActionOverride && actionHints.any { hint -> rule.contains(hint) }) return true
            if (!isPureSimpleNameOrLanguageRule(rule)) return true
        }
        return false
    }

    private fun isPureSimpleNameOrLanguageRule(ruleLower: String): Boolean {
        val hasActionOrBehavior = ACTION_OVERRIDE_KEYWORDS.any { it != "hamesha" && ruleLower.contains(it) } ||
            CONDITIONAL_OR_BEHAVIOR_KEYWORDS.any { ruleLower.contains(it) }
        if (hasActionOrBehavior) return false
        return SIMPLE_ADDRESS_OR_LANG_MARKERS.any { marker -> ruleLower.contains(marker) }
    }

    /**
     * Extracts preferred user address title from unlocked custom rules (e.g., "Boss", "Amit ji", "अमित जी")
     * so even local fast-path and fallback replies honor the user's saved greeting.
     */
    fun extractPreferredAddressName(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean
    ): String? {
        if (!enabled) return null
        val rejected = setOf("hamesha", "always", "sirf", "only", "short", "simple", "polite", "hindi", "english", "hinglish")
        for (item in instructions) {
            if (item.locked || isLockedId(item.id) || !item.enabled) continue
            val text = sanitizeRuleText(item.text)
            // Skip multi-choice rules ("Boss, Sir ya Mr. Amit") so pickDynamicHonorific handles rotation.
            val lower = text.lowercase()
            val choiceCount = listOf(
                lower.contains("boss") || lower.contains("बॉस"),
                lower.contains("sir") || lower.contains("सर"),
                lower.contains("amit") || lower.contains("अमित")
            ).count { it }
            if (choiceCount >= 2) continue

            for (regex in ADDRESS_PATTERNS) {
                val candidate = regex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val firstWord = candidate.substringBefore(' ').lowercase()
                if (candidate.isNotEmpty() && firstWord !in rejected) {
                    return candidate
                }
            }
        }
        return null
    }
}
