package com.jarvislite.app.ai

import com.jarvislite.app.model.CustomInstructionItem

/**
 * Pure-Kotlin helper that sanitizes and formats Gemini-style Custom Instructions
 * ("Saved Rules") into a safe numbered system-prompt block.
 */
object CustomInstructionFormatter {

    const val MAX_RULES = 25
    const val MAX_RULE_CHARS = 240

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
}
