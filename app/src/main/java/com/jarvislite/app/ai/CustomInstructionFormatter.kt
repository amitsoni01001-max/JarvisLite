package com.jarvislite.app.ai

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.CustomInstructionItem

/**
 * Pure-Kotlin helper that sanitizes and formats Gemini-style Custom Instructions
 * ("Saved Rules") into a safe numbered system-prompt block.
 */
object CustomInstructionFormatter {

    const val MAX_RULES = 25
    const val MAX_RULE_CHARS = 240

    private val ACTION_OVERRIDE_KEYWORDS = setOf(
        "open", "kholo", "khol", "use", "spotify", "youtube", "music", "gaana", "song",
        "whatsapp", "call", "chrome", "browser", "maps", "alarm", "timer", "volume",
        "torch", "camera", "app", "instead", "always open", "hamesha"
    )

    private val ADDRESS_PATTERNS = listOf(
        Regex("(?:call|address)\\s+me\\s+(?:as\\s+)?['\"]?([\\p{L}0-9]{2,20})['\"]?", RegexOption.IGNORE_CASE),
        Regex("mujhe\\s+(?:hamesha\\s+)?['\"]([\\p{L}0-9]{2,20})['\"]\\s*(?:bol|keh|bula)", RegexOption.IGNORE_CASE),
        Regex("mujhe\\s+(?:hamesha\\s+)?([\\p{L}0-9]{2,20})\\s+bol\\s*kar", RegexOption.IGNORE_CASE)
    )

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
        enabled: Boolean
    ): String {
        if (!enabled) return ""
        val activeRules = instructions
            .asSequence()
            .filter { it.enabled }
            .map { sanitizeRuleText(it.text) }
            .filter { it.isNotEmpty() }
            .take(MAX_RULES)
            .toList()

        if (activeRules.isEmpty()) return ""

        return buildString {
            appendLine(
                "USER CUSTOM INSTRUCTIONS (Saved Info — FOLLOW STRICTLY for user's name, persona, language, " +
                    "preferred apps, shortcuts, and reply style; NEVER override banking/UPI blocklist or mandatory safety confirmations):"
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
    }

    /**
     * Checks whether active Custom Instructions could change how a deterministic local command
     * executes (e.g., "Music ke liye Spotify kholo"). Pure persona/tone rules return false so
     * fast-path commands execute in <20 ms!
     */
    fun ruleMayAffectCommand(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean,
        command: String,
        localAction: AssistantAction?
    ): Boolean {
        if (!enabled) return false
        val activeRules = instructions
            .filter { it.enabled }
            .map { sanitizeRuleText(it.text).lowercase() }
            .filter { it.isNotEmpty() }
        if (activeRules.isEmpty()) return false
        if (localAction == null) return true
        if (localAction.action in setOf(
                ActionType.SCREEN_CAST,
                ActionType.TAKE_SCREENSHOT,
                ActionType.SCREEN_RECORD
            )
        ) {
            return false
        }

        val commandWords = command.lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .split(' ')
            .filter { it.length >= 4 }

        val targetLower = localAction.target.lowercase()
        val actionHints = when (localAction.action) {
            ActionType.PLAY_YOUTUBE, ActionType.MEDIA_CONTROL -> listOf("music", "gaana", "song", "spotify", "youtube")
            ActionType.OPEN_APP -> listOf("open", "kholo", "khol", "app", "use", "instead", targetLower)
            ActionType.SEARCH_WEB -> listOf("chrome", "browser", "search", "google")
            ActionType.MAKE_CALL -> listOf("call")
            ActionType.SEND_WHATSAPP -> listOf("whatsapp", "message")
            ActionType.NAVIGATE_MAPS -> listOf("maps", "route", "navigation")
            ActionType.SET_ALARM -> listOf("alarm")
            ActionType.SET_TIMER -> listOf("timer")
            ActionType.ADJUST_VOLUME -> listOf("volume", "sound")
            ActionType.TOGGLE_FLASHLIGHT -> listOf("torch", "flashlight")
            ActionType.OPEN_CAMERA -> listOf("camera", "photo", "selfie")
            else -> emptyList()
        }.filter { it.isNotBlank() }

        for (rule in activeRules) {
            val hasActionOverride = ACTION_OVERRIDE_KEYWORDS.any { kw -> rule.contains(kw) }
            if (!hasActionOverride) continue
            if (actionHints.any { hint -> rule.contains(hint) }) return true
            if (commandWords.any { word -> rule.contains(word) }) return true
        }
        return false
    }

    /**
     * Extracts preferred user address title (e.g., "Boss" from "Mujhe hamesha 'Boss' bol kar address karo")
     * so even <20 ms local fast-path replies honor the user's saved greeting.
     */
    fun extractPreferredAddressName(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean
    ): String? {
        if (!enabled) return null
        for (item in instructions) {
            if (!item.enabled) continue
            val text = sanitizeRuleText(item.text)
            for (regex in ADDRESS_PATTERNS) {
                val candidate = regex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                if (candidate.isNotEmpty() && !candidate.equals("hamesha", ignoreCase = true)) {
                    return candidate
                }
            }
        }
        return null
    }
}
