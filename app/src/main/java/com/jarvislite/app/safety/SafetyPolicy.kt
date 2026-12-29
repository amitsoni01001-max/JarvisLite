package com.jarvislite.app.safety

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction

sealed class SafetyDecision {
    data object Allow : SafetyDecision()
    data class RequireConfirmation(val reason: String) : SafetyDecision()
    data class HardBlock(val reason: String) : SafetyDecision()
}

/**
 * Evaluates whether a parsed AssistantAction can run immediately, requires
 * visible on-screen confirmation, or must be hard-blocked for safety.
 */
object SafetyPolicy {

    private val SENSITIVE_INTENT_KEYWORDS = listOf(
        "pay",
        "transfer",
        "upi",
        "otp",
        "password",
        "pin",
        "delete",
        "uninstall",
        "reset",
        "send money",
        "bhejo paise",
        "paisa"
    )

    private val SAFE_NAVIGATION_TARGETS = setOf(
        "scroll_down",
        "scroll_up",
        "go_back",
        "go_home"
    )

    fun evaluate(
        action: AssistantAction,
        foregroundPackage: String?,
        confirmAllActions: Boolean
    ): SafetyDecision {
        // Hard block: never inspect or automate screen actions inside sensitive financial apps.
        if (action.action == ActionType.SCREEN_ACTION &&
            SensitiveAppBlocklist.isBlockedPackage(foregroundPackage)
        ) {
            val label = SensitiveAppBlocklist.describeBlockedPackage(foregroundPackage)
            return SafetyDecision.HardBlock(
                "Blocked for your safety: $label is on the Sensitive App Blocklist. " +
                    "All screen reading and click actions are disabled."
            )
        }

        // Outside blocked apps, confirm direct clicks while allowing harmless scroll/back/home gestures.
        if (action.action == ActionType.SCREEN_ACTION) {
            val normalizedTarget = action.target.trim().lowercase()
            if (normalizedTarget !in SAFE_NAVIGATION_TARGETS) {
                return SafetyDecision.RequireConfirmation(
                    "Screen click interacts directly with the active app's UI."
                )
            }
        }

        // Always confirm phone calls and WhatsApp messages before leaving the assistant.
        if (action.action == ActionType.MAKE_CALL) {
            return SafetyDecision.RequireConfirmation(
                "Calling '${action.target}' requires your confirmation."
            )
        }

        if (action.action == ActionType.SEND_WHATSAPP) {
            return SafetyDecision.RequireConfirmation(
                "Sending a WhatsApp message requires your confirmation."
            )
        }

        // Confirm opening payment, banking, or sensitive system apps.
        if (action.action == ActionType.OPEN_APP &&
            SensitiveAppBlocklist.isSensitiveAppName(action.target)
        ) {
            return SafetyDecision.RequireConfirmation(
                "Opening a banking, payment, or sensitive system app ('${action.target}') requires confirmation."
            )
        }

        // Confirm commands mentioning sensitive intents anywhere in target/rawAction.
        val haystack = "${action.rawActionName} ${action.target}".lowercase()
        val matchedKeyword = SENSITIVE_INTENT_KEYWORDS.firstOrNull { keyword ->
            containsKeyword(haystack, keyword)
        }
        if (matchedKeyword != null && action.action != ActionType.NONE) {
            return SafetyDecision.RequireConfirmation(
                "Sensitive intent keyword ('$matchedKeyword') detected in command target."
            )
        }

        // Ask confirmation when Gemini reports the spoken command was unclear/low-confidence.
        if (action.isLowConfidence && action.action != ActionType.NONE) {
            val preview = action.target.ifBlank { action.transcript.ifBlank { action.rawActionName } }
            return SafetyDecision.RequireConfirmation(
                "Voice command was slightly unclear — please confirm '${action.rawActionName}: $preview'."
            )
        }

        // Optional strict mode from Settings screen.
        if (confirmAllActions && action.action != ActionType.NONE) {
            return SafetyDecision.RequireConfirmation(
                "Confirm-all-actions safety mode is enabled in Settings."
            )
        }

        return SafetyDecision.Allow
    }

    private fun containsKeyword(text: String, keyword: String): Boolean {
        return if (keyword.contains(' ')) {
            text.contains(keyword)
        } else {
            Regex("\\b${Regex.escape(keyword)}\\b").containsMatchIn(text)
        }
    }
}
