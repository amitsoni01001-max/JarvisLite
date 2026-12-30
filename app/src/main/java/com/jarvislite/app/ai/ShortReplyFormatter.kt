package com.jarvislite.app.ai

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.PlannedStep

/**
 * Pure Kotlin formatter producing ultra-short final outcomes (2-5 words for actions,
 * compact 1-line summaries for multi-step plans and Q&A) without echoing the user's command.
 */
object ShortReplyFormatter {

    private val FILLER_PREFIX_REGEX = Regex(
        "^(?:okay|ok|sure|alright|got it|ji sir|yes sir|done sir|ji)\\s*[,!.:\\-]*\\s*",
        RegexOption.IGNORE_CASE
    )

    fun formatFinalActionReply(
        action: ActionType,
        target: String,
        fallbackReply: String
    ): String {
        val t = target.trim()
        val lower = t.lowercase()
        return when (action) {
            ActionType.TOGGLE_FLASHLIGHT -> when (lower) {
                "on" -> "Torch ON."
                "off" -> "Torch OFF."
                else -> "Torch toggled."
            }
            ActionType.ADJUST_VOLUME -> when {
                lower == "up" -> "Volume up."
                lower == "down" -> "Volume down."
                lower == "mute" -> "Muted."
                lower == "unmute" -> "Unmuted."
                lower == "max" -> "Volume max."
                lower.startsWith("set:") -> {
                    val pct = lower.substringAfter("set:").trim()
                    "Volume $pct%."
                }
                else -> "Volume updated."
            }
            ActionType.OPEN_APP -> {
                val appLabel = t.replaceFirstChar { it.uppercaseChar() }.take(18).ifBlank { "App" }
                "$appLabel open."
            }
            ActionType.PLAY_YOUTUBE -> "YouTube playing."
            ActionType.MEDIA_CONTROL -> when (lower) {
                "next" -> "Next track."
                "previous", "prev" -> "Previous track."
                "pause" -> "Paused."
                "stop" -> "Stopped."
                else -> "Playing."
            }
            ActionType.SET_TIMER -> "Timer set."
            ActionType.SET_ALARM -> {
                val time = t.substringBefore('|').trim()
                if (time.isNotEmpty()) "Alarm $time." else "Alarm set."
            }
            ActionType.SEARCH_WEB -> "Search open."
            ActionType.NAVIGATE_MAPS -> "Maps started."
            ActionType.OPEN_CAMERA -> "Camera open."
            ActionType.OPEN_SETTINGS -> "Settings open."
            ActionType.SCREEN_CAST -> when (lower) {
                "off" -> "Cast OFF."
                else -> "Cast ON."
            }
            ActionType.TAKE_SCREENSHOT -> "Screenshot saved."
            ActionType.SCREEN_RECORD -> when (lower) {
                "stop" -> "Recording saved."
                else -> "Tap Start Now."
            }
            ActionType.SCREEN_ACTION -> when {
                lower == "scroll_down" || lower == "scroll_up" -> "Scrolled."
                lower == "swipe_left" || lower == "swipe_right" -> "Swiped."
                lower == "go_back" || lower == "back" -> "Back."
                lower == "go_home" || lower == "home" -> "Home."
                lower.startsWith("type_") -> "Typed."
                lower.startsWith("click_text:") -> "Tapped."
                else -> "Done."
            }
            ActionType.MAKE_CALL -> "Dialer open."
            ActionType.SEND_WHATSAPP -> "WhatsApp open."
            ActionType.QUICK_NOTE,
            ActionType.DEVICE_STATUS -> compress(fallbackReply, maxWords = 10, maxChars = 65)
            ActionType.NONE -> compress(fallbackReply, maxWords = 14, maxChars = 95)
        }
    }

    fun compress(
        text: String,
        maxWords: Int = 10,
        maxChars: Int = 72
    ): String {
        val cleaned = text
            .replace(Regex("\\s+"), " ")
            .trim()
            .replace(FILLER_PREFIX_REGEX, "")
            .trim()
        if (cleaned.isEmpty()) return ""

        val firstSentence = cleaned
            .split(Regex("(?<=[.!?।])\\s+"))
            .firstOrNull()
            ?.trim()
            .orEmpty()
            .ifEmpty { cleaned }

        val words = firstSentence.split(' ').filter { it.isNotBlank() }
        val wordTrimmed = if (words.size > maxWords) {
            words.take(maxWords).joinToString(" ").trimEnd(',', ';', ':') + "."
        } else {
            firstSentence
        }

        return if (wordTrimmed.length > maxChars) {
            wordTrimmed.take(maxChars - 1).trimEnd() + "…"
        } else {
            wordTrimmed
        }
    }

    fun summarizeStepLabel(step: PlannedStep): String {
        val lower = step.target.trim().lowercase()
        return when (step.action) {
            ActionType.TOGGLE_FLASHLIGHT -> if (lower == "off") "Torch OFF" else "Torch ON"
            ActionType.ADJUST_VOLUME -> when {
                lower.startsWith("set:") -> "Vol ${lower.substringAfter("set:")}%"
                lower == "up" -> "Vol+"
                lower == "down" -> "Vol-"
                lower == "mute" -> "Mute"
                lower == "unmute" -> "Unmute"
                lower == "max" -> "Vol Max"
                else -> "Volume"
            }
            ActionType.OPEN_APP -> step.target.trim().replaceFirstChar { it.uppercaseChar() }.take(12).ifBlank { "App" }
            ActionType.PLAY_YOUTUBE -> "YouTube"
            ActionType.MEDIA_CONTROL -> lower.replaceFirstChar { it.uppercaseChar() }.take(10).ifBlank { "Media" }
            ActionType.SET_TIMER -> "Timer"
            ActionType.SET_ALARM -> "Alarm"
            ActionType.SEARCH_WEB -> "Search"
            ActionType.NAVIGATE_MAPS -> "Maps"
            ActionType.OPEN_CAMERA -> "Camera"
            ActionType.OPEN_SETTINGS -> "Settings"
            ActionType.SCREEN_CAST -> if (lower == "off") "Cast OFF" else "Cast ON"
            ActionType.TAKE_SCREENSHOT -> "Screenshot"
            ActionType.SCREEN_RECORD -> if (lower == "stop") "Rec Stop" else "Rec Start"
            ActionType.SCREEN_ACTION -> when {
                lower.startsWith("scroll") -> "Scroll"
                lower.startsWith("swipe") -> "Swipe"
                lower.startsWith("go_back") -> "Back"
                lower.startsWith("go_home") -> "Home"
                lower.startsWith("type") -> "Type"
                else -> "Tap"
            }
            ActionType.MAKE_CALL -> "Call"
            ActionType.SEND_WHATSAPP -> "WhatsApp"
            ActionType.QUICK_NOTE -> "Note"
            ActionType.DEVICE_STATUS -> "Status"
            ActionType.NONE -> "Reply"
        }
    }

    fun formatMultiStepSummary(
        completedSteps: List<PlannedStep>,
        totalRequested: Int
    ): String {
        if (completedSteps.isEmpty()) return "Done."
        val labels = completedSteps.take(5).joinToString(", ") { summarizeStepLabel(it) }
        val suffix = if (completedSteps.size > 5) "…" else ""
        return "Done (${completedSteps.size}/$totalRequested): $labels$suffix."
    }
}
