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

    private fun resolveUseHindi(
        localeTag: String,
        preferredLanguage: PreferredSpeechLanguage?
    ): Boolean {
        return when (preferredLanguage) {
            PreferredSpeechLanguage.ENGLISH -> false
            PreferredSpeechLanguage.HINDI_DEVANAGARI,
            PreferredSpeechLanguage.HINGLISH -> true
            null -> localeTag.trim().lowercase().startsWith("hi")
        }
    }

    fun applyNaturalAddress(reply: String, preferredAddress: String?): String {
        val cleanReply = reply.trim()
        val addr = preferredAddress?.trim().orEmpty()
        if (cleanReply.isEmpty() || addr.isEmpty()) return cleanReply
        if (cleanReply.contains(addr, ignoreCase = true)) return cleanReply

        val replaced = cleanReply
            .replace(Regex("\\bsir\\b", RegexOption.IGNORE_CASE), addr)
            .replace("सर", addr)
        if (replaced != cleanReply) return replaced
        return "$addr, $cleanReply"
    }

    fun formatNaturalActionReply(
        action: ActionType,
        target: String,
        fallbackReply: String,
        localeTag: String = "hi-IN",
        preferredAddress: String? = null,
        preferredLanguage: PreferredSpeechLanguage? = null
    ): String {
        val isHindi = resolveUseHindi(localeTag, preferredLanguage)
        val t = target.trim()
        val lower = t.lowercase()
        val appLabel = t.replaceFirstChar { it.uppercaseChar() }.take(18).ifBlank { if (isHindi) "ऐप" else "App" }

        val base = if (isHindi) {
            when (action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (lower) {
                    "on" -> "टॉर्च चालू हो गई।"
                    "off" -> "टॉर्च बंद हो गई।"
                    else -> "टॉर्च बदल दी।"
                }
                ActionType.ADJUST_VOLUME -> when {
                    lower == "up" -> "आवाज़ बढ़ा दी।"
                    lower == "down" -> "आवाज़ कम कर दी।"
                    lower == "mute" -> "आवाज़ म्यूट कर दी।"
                    lower == "unmute" -> "आवाज़ फिर से चालू कर दी।"
                    lower == "max" -> "आवाज़ पूरी कर दी।"
                    lower.startsWith("set:") -> {
                        val pct = lower.substringAfter("set:").trim()
                        "आवाज़ $pct प्रतिशत कर दी।"
                    }
                    else -> "आवाज़ सेट हो गई।"
                }
                ActionType.OPEN_APP -> "$appLabel खोल दिया।"
                ActionType.PLAY_YOUTUBE -> "यूट्यूब चला दिया।"
                ActionType.MEDIA_CONTROL -> when (lower) {
                    "next" -> "अगला गाना चला दिया।"
                    "previous", "prev" -> "पिछला गाना चला दिया।"
                    "pause" -> "रोक दिया।"
                    "stop" -> "बंद कर दिया।"
                    else -> "चला दिया।"
                }
                ActionType.SET_TIMER -> "टाइमर लग गया।"
                ActionType.SET_ALARM -> {
                    val time = t.substringBefore('|').trim()
                    if (time.isNotEmpty()) "$time का अलार्म लग गया।" else "अलार्म लग गया।"
                }
                ActionType.SEARCH_WEB -> "गूगल सर्च खोल दिया।"
                ActionType.NAVIGATE_MAPS -> "मैप्स पर रास्ता खोल दिया।"
                ActionType.OPEN_CAMERA -> "कैमरा खोल दिया।"
                ActionType.OPEN_SETTINGS -> "सेटिंग्स खोल दी।"
                ActionType.SCREEN_CAST -> when (lower) {
                    "off" -> "स्क्रीन कास्ट बंद कर दिया।"
                    else -> "स्क्रीन कास्ट चालू हो गया।"
                }
                ActionType.TAKE_SCREENSHOT -> "स्क्रीनशॉट सेव हो गया।"
                ActionType.SCREEN_RECORD -> when (lower) {
                    "stop" -> "रिकॉर्डिंग सेव हो गई।"
                    else -> "शुरू करने के लिए स्टार्ट नाउ दबाएँ।"
                }
                ActionType.SCREEN_ACTION -> when {
                    lower == "scroll_down" -> "नीचे स्क्रॉल कर दिया।"
                    lower == "scroll_up" -> "ऊपर स्क्रॉल कर दिया।"
                    lower == "swipe_left" -> "बाएँ स्वाइप कर दिया।"
                    lower == "swipe_right" -> "दाएँ स्वाइप कर दिया।"
                    lower == "go_back" || lower == "back" -> "पीछे आ गए।"
                    lower == "go_home" || lower == "home" -> "होम स्क्रीन पर आ गए।"
                    lower == "open_recents" -> "रीसेंट ऐप्स खोल दिए।"
                    lower == "open_notifications" -> "नोटिफिकेशन खोल दिए।"
                    lower == "open_quick_settings" -> "क्विक सेटिंग्स खोल दी।"
                    lower.startsWith("type_") -> "टाइप कर दिया।"
                    lower.startsWith("click_text:") || lower.startsWith("tap_") -> "टैप कर दिया।"
                    else -> "हो गया।"
                }
                ActionType.MAKE_CALL -> "डायलर खोल दिया।"
                ActionType.SEND_WHATSAPP -> "व्हाट्सएप खोल दिया।"
                ActionType.QUICK_NOTE,
                ActionType.DEVICE_STATUS -> compress(fallbackReply, maxWords = 16, maxChars = 110)
                ActionType.NONE -> compress(fallbackReply, maxWords = 18, maxChars = 120)
            }
        } else {
            when (action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (lower) {
                    "on" -> "Torch is on."
                    "off" -> "Torch is off."
                    else -> "Torch toggled."
                }
                ActionType.ADJUST_VOLUME -> when {
                    lower == "up" -> "Volume increased."
                    lower == "down" -> "Volume lowered."
                    lower == "mute" -> "Sound muted."
                    lower == "unmute" -> "Sound unmuted."
                    lower == "max" -> "Volume set to max."
                    lower.startsWith("set:") -> {
                        val pct = lower.substringAfter("set:").trim()
                        "Volume set to $pct percent."
                    }
                    else -> "Volume updated."
                }
                ActionType.OPEN_APP -> "Opened $appLabel."
                ActionType.PLAY_YOUTUBE -> "Playing on YouTube."
                ActionType.MEDIA_CONTROL -> when (lower) {
                    "next" -> "Playing next track."
                    "previous", "prev" -> "Playing previous track."
                    "pause" -> "Playback paused."
                    "stop" -> "Playback stopped."
                    else -> "Playback resumed."
                }
                ActionType.SET_TIMER -> "Timer is set."
                ActionType.SET_ALARM -> {
                    val time = t.substringBefore('|').trim()
                    if (time.isNotEmpty()) "Alarm set for $time." else "Alarm is set."
                }
                ActionType.SEARCH_WEB -> "Search results opened."
                ActionType.NAVIGATE_MAPS -> "Navigation started."
                ActionType.OPEN_CAMERA -> "Camera opened."
                ActionType.OPEN_SETTINGS -> "Settings opened."
                ActionType.SCREEN_CAST -> if (lower == "off") "Screen cast turned off." else "Screen cast is on."
                ActionType.TAKE_SCREENSHOT -> "Screenshot saved."
                ActionType.SCREEN_RECORD -> if (lower == "stop") "Recording saved." else "Tap Start Now to begin recording."
                ActionType.SCREEN_ACTION -> when {
                    lower == "scroll_down" -> "Scrolled down."
                    lower == "scroll_up" -> "Scrolled up."
                    lower == "swipe_left" -> "Swiped left."
                    lower == "swipe_right" -> "Swiped right."
                    lower == "go_back" || lower == "back" -> "Went back."
                    lower == "go_home" || lower == "home" -> "Back on home screen."
                    lower.startsWith("type_") -> "Typed."
                    lower.startsWith("click_text:") || lower.startsWith("tap_") -> "Tapped."
                    else -> "Done."
                }
                ActionType.MAKE_CALL -> "Dialer opened."
                ActionType.SEND_WHATSAPP -> "WhatsApp opened."
                ActionType.QUICK_NOTE,
                ActionType.DEVICE_STATUS -> compress(fallbackReply, maxWords = 16, maxChars = 110)
                ActionType.NONE -> compress(fallbackReply, maxWords = 18, maxChars = 120)
            }
        }
        return applyNaturalAddress(base, preferredAddress)
    }

    private fun summarizeStepLabelNatural(step: PlannedStep, isHindi: Boolean): String {
        val lower = step.target.trim().lowercase()
        val app = step.target.trim().replaceFirstChar { it.uppercaseChar() }.take(14).ifBlank { if (isHindi) "ऐप" else "App" }
        return if (isHindi) {
            when (step.action) {
                ActionType.TOGGLE_FLASHLIGHT -> if (lower == "off") "टॉर्च बंद" else "टॉर्च चालू"
                ActionType.ADJUST_VOLUME -> when {
                    lower.startsWith("set:") -> "आवाज़ ${lower.substringAfter("set:")} प्रतिशत"
                    lower == "up" -> "आवाज़ ज़्यादा"
                    lower == "down" -> "आवाज़ कम"
                    lower == "mute" -> "म्यूट"
                    lower == "unmute" -> "अनम्यूट"
                    lower == "max" -> "आवाज़ फुल"
                    else -> "आवाज़"
                }
                ActionType.OPEN_APP -> app
                ActionType.PLAY_YOUTUBE -> "यूट्यूब"
                ActionType.MEDIA_CONTROL -> "मीडिया"
                ActionType.SET_TIMER -> "टाइमर"
                ActionType.SET_ALARM -> "अलार्म"
                ActionType.SEARCH_WEB -> "सर्च"
                ActionType.NAVIGATE_MAPS -> "मैप्स"
                ActionType.OPEN_CAMERA -> "कैमरा"
                ActionType.OPEN_SETTINGS -> "सेटिंग्स"
                ActionType.SCREEN_CAST -> if (lower == "off") "कास्ट बंद" else "कास्ट चालू"
                ActionType.TAKE_SCREENSHOT -> "स्क्रीनशॉट"
                ActionType.SCREEN_RECORD -> if (lower == "stop") "रिकॉर्डिंग सेव" else "रिकॉर्डिंग शुरू"
                ActionType.SCREEN_ACTION -> when {
                    lower.startsWith("scroll") -> "स्क्रॉल"
                    lower.startsWith("swipe") -> "स्वाइप"
                    lower.startsWith("go_back") -> "पीछे"
                    lower.startsWith("go_home") -> "होम"
                    lower.startsWith("type") -> "टाइप"
                    else -> "टैप"
                }
                ActionType.MAKE_CALL -> "कॉल"
                ActionType.SEND_WHATSAPP -> "व्हाट्सएप"
                ActionType.QUICK_NOTE -> "नोट"
                ActionType.DEVICE_STATUS -> "स्टेटस"
                ActionType.NONE -> "जवाब"
            }
        } else {
            when (step.action) {
                ActionType.TOGGLE_FLASHLIGHT -> if (lower == "off") "Torch off" else "Torch on"
                ActionType.ADJUST_VOLUME -> when {
                    lower.startsWith("set:") -> "Volume ${lower.substringAfter("set:")} percent"
                    lower == "up" -> "Volume up"
                    lower == "down" -> "Volume down"
                    lower == "mute" -> "Mute"
                    lower == "unmute" -> "Unmute"
                    lower == "max" -> "Volume max"
                    else -> "Volume"
                }
                ActionType.OPEN_APP -> app
                ActionType.PLAY_YOUTUBE -> "YouTube"
                ActionType.MEDIA_CONTROL -> "Media"
                ActionType.SET_TIMER -> "Timer"
                ActionType.SET_ALARM -> "Alarm"
                ActionType.SEARCH_WEB -> "Search"
                ActionType.NAVIGATE_MAPS -> "Maps"
                ActionType.OPEN_CAMERA -> "Camera"
                ActionType.OPEN_SETTINGS -> "Settings"
                ActionType.SCREEN_CAST -> if (lower == "off") "Cast off" else "Cast on"
                ActionType.TAKE_SCREENSHOT -> "Screenshot"
                ActionType.SCREEN_RECORD -> if (lower == "stop") "Recording saved" else "Recording started"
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
    }

    fun formatNaturalMultiStepSummary(
        completedSteps: List<PlannedStep>,
        totalRequested: Int,
        localeTag: String = "hi-IN",
        preferredAddress: String? = null,
        preferredLanguage: PreferredSpeechLanguage? = null
    ): String {
        val isHindi = resolveUseHindi(localeTag, preferredLanguage)
        if (completedSteps.isEmpty()) {
            return applyNaturalAddress(if (isHindi) "हो गया।" else "Done.", preferredAddress)
        }
        val labels = completedSteps.take(4).joinToString(", ") { summarizeStepLabelNatural(it, isHindi) }
        val base = if (isHindi) {
            val suffix = if (completedSteps.size > 4) " आदि" else ""
            if (completedSteps.size >= totalRequested) {
                "सभी $totalRequested काम हो गए: $labels$suffix।"
            } else {
                "$totalRequested में से ${completedSteps.size} काम हो गए: $labels$suffix।"
            }
        } else {
            val suffix = if (completedSteps.size > 4) ", and more" else ""
            if (completedSteps.size >= totalRequested) {
                "All $totalRequested steps done: $labels$suffix."
            } else {
                "${completedSteps.size} of $totalRequested steps done: $labels$suffix."
            }
        }
        return applyNaturalAddress(base, preferredAddress)
    }
}
