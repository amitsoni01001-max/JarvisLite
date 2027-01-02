package com.jarvislite.app.safety

import com.jarvislite.app.accessibility.ScreenActionTargetParser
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
 *
 * v6.0 Live Screen Cast rules:
 * - Banking/UPI apps remain HARD-BLOCKED for all screen reading, screenshots, taps, and gestures.
 * - Sensitive target labels (pay, buy now, checkout, delete, otp, etc.) and Gemini's
 *   `sensitive_target: true` flag ALWAYS require explicit confirmation even in Screen Cast mode.
 * - Non-sensitive taps/typing run immediately when Screen Cast is ON; when OFF, they ask confirmation.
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
        "paisa",
        "buy now",
        "place order",
        "checkout",
        "purchase",
        "confirm payment",
        "netbanking",
        "cvv",
        "debit card",
        "credit card",
        "withdraw",
        "recharge",
        "bill pay",
        "factory reset",
        "format"
    )

    fun evaluate(
        action: AssistantAction,
        foregroundPackage: String?,
        confirmAllActions: Boolean,
        screenCastEnabled: Boolean = false,
        targetElementLabel: String? = null,
        operatingManualFullControl: Boolean = false,
        blockedPaymentSiteLabel: String? = null
    ): SafetyDecision {
        // 1. Hard block: never inspect, screenshot, record, tap, or gesture inside sensitive financial apps OR payment websites.
        val isStopScreenRecord = action.action == ActionType.SCREEN_RECORD &&
            action.target.trim().equals("stop", ignoreCase = true)
        val isCaptureOrControlAction = action.action == ActionType.SCREEN_ACTION ||
            action.action == ActionType.TAKE_SCREENSHOT ||
            (action.action == ActionType.SCREEN_RECORD && !isStopScreenRecord)
        if (isCaptureOrControlAction && SensitiveAppBlocklist.isBlockedPackage(foregroundPackage)) {
            val label = SensitiveAppBlocklist.describeBlockedPackage(foregroundPackage)
            return SafetyDecision.HardBlock(
                "Blocked for your safety: $label is on the Sensitive App Blocklist. " +
                    "All screen reading, screenshots, screen recording, and tap actions are disabled."
            )
        }
        if (isCaptureOrControlAction && !blockedPaymentSiteLabel.isNullOrBlank()) {
            return SafetyDecision.HardBlock(
                "Blocked for your safety: $blockedPaymentSiteLabel is protected by the Money/Payment Site Shield. " +
                    "All screen reading, screenshots, screen recording, and tap actions are disabled."
            )
        }

        // 2. Always confirm phone calls, WhatsApp messages, and opening sensitive apps.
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

        if (action.action == ActionType.SEND_SMS) {
            return SafetyDecision.RequireConfirmation(
                "Sending an SMS message requires your confirmation."
            )
        }

        if (action.action == ActionType.OPEN_APP &&
            SensitiveAppBlocklist.isSensitiveAppName(action.target)
        ) {
            return SafetyDecision.RequireConfirmation(
                "Opening a banking, payment, or sensitive system app ('${action.target}') requires confirmation."
            )
        }

        // 3. Always confirm sensitive UI target flag or sensitive intent keywords (even in Screen Cast / Manual mode).
        if (action.isSensitiveScreenTarget && action.action != ActionType.NONE) {
            val preview = targetElementLabel?.takeIf { it.isNotBlank() } ?: action.target
            return SafetyDecision.RequireConfirmation(
                "Sensitive screen action ('$preview') requires your confirmation."
            )
        }

        val haystack = "${action.rawActionName} ${action.target} ${targetElementLabel.orEmpty()}".lowercase()
        val matchedKeyword = SENSITIVE_INTENT_KEYWORDS.firstOrNull { keyword ->
            containsKeyword(haystack, keyword)
        }
        if (matchedKeyword != null && action.action != ActionType.NONE) {
            return SafetyDecision.RequireConfirmation(
                "Sensitive intent keyword ('$matchedKeyword') detected in target."
            )
        }

        // 4. Outside blocked apps/payment sites, safe navigation runs directly; taps/typing run directly
        //    when Live Screen Cast or Jarvis Operating Manual Full Control is ON.
        if (action.action == ActionType.SCREEN_ACTION) {
            val parsed = ScreenActionTargetParser.parse(action.target)
            if (!ScreenActionTargetParser.isSafeNavigation(parsed) &&
                !screenCastEnabled &&
                !operatingManualFullControl
            ) {
                return SafetyDecision.RequireConfirmation(
                    "Screen tap/click interacts directly with the active app's UI."
                )
            }
        }

        // 5. Ask confirmation when Gemini reports the spoken command was unclear/low-confidence.
        if (action.isLowConfidence && action.action != ActionType.NONE) {
            val preview = action.target.ifBlank { action.transcript.ifBlank { action.rawActionName } }
            return SafetyDecision.RequireConfirmation(
                "Voice command was slightly unclear — please confirm '${action.rawActionName}: $preview'."
            )
        }

        // 6. Optional strict mode from Settings screen.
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
