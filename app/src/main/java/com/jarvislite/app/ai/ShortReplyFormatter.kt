package com.jarvislite.app.ai

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.PlannedStep

/**
 * Pure Kotlin formatter producing ultra-short final outcomes (2-5 words for actions,
 * compact 1-line summaries for multi-step plans and Q&A) without echoing the user's command.
 */
object ShortReplyFormatter {

    private val FILLER_PREFIX_REGEX = Regex(
        "^(?:okay|ok|sure|alright|got it)\\s*[,!.:\\-]*\\s*",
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
                val clean = t.removePrefix("pkg:").removePrefix("PKG:").substringAfterLast('.')
                val appLabel = clean.replaceFirstChar { it.uppercaseChar() }.take(18).ifBlank { "App" }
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
            ActionType.SET_REMINDER -> if (lower == "list") compress(fallbackReply, maxWords = 18, maxChars = 120, maxSentences = 2) else "Reminder set."
            ActionType.SEARCH_WEB -> "Search open."
            ActionType.NAVIGATE_MAPS -> "Maps started."
            ActionType.OPEN_CAMERA -> "Camera open."
            ActionType.OPEN_SCANNER -> "Scanner open."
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
                lower.startsWith("read_screen") -> compress(fallbackReply, maxWords = 20, maxChars = 135, maxSentences = 2)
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
            ActionType.SEND_SMS -> "SMS open."
            ActionType.QUICK_NOTE,
            ActionType.DEVICE_STATUS -> compress(fallbackReply, maxWords = 14, maxChars = 96, maxSentences = 2)
            ActionType.NONE -> compress(fallbackReply, maxWords = 20, maxChars = 135, maxSentences = 2)
        }
    }

    fun compress(
        text: String,
        maxWords: Int = 10,
        maxChars: Int = 72,
        maxSentences: Int = 1
    ): String {
        val cleaned = text
            .replace(Regex("\\s+"), " ")
            .trim()
            .replace(FILLER_PREFIX_REGEX, "")
            .trim()
        if (cleaned.isEmpty()) return ""

        val sentences = cleaned
            .split(Regex("(?<=[.!?।])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val selectedText = if (sentences.isNotEmpty()) {
            sentences.take(maxSentences.coerceAtLeast(1)).joinToString(" ")
        } else {
            cleaned
        }

        val words = selectedText.split(' ').filter { it.isNotBlank() }
        val wordTrimmed = if (words.size > maxWords) {
            words.take(maxWords).joinToString(" ").trimEnd(',', ';', ':') + "."
        } else {
            selectedText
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
            ActionType.OPEN_APP -> {
                val clean = step.target.trim().removePrefix("pkg:").removePrefix("PKG:").substringAfterLast('.')
                clean.replaceFirstChar { it.uppercaseChar() }.take(12).ifBlank { "App" }
            }
            ActionType.PLAY_YOUTUBE -> "YouTube"
            ActionType.MEDIA_CONTROL -> lower.replaceFirstChar { it.uppercaseChar() }.take(10).ifBlank { "Media" }
            ActionType.SET_TIMER -> "Timer"
            ActionType.SET_ALARM -> "Alarm"
            ActionType.SET_REMINDER -> "Reminder"
            ActionType.SEARCH_WEB -> "Search"
            ActionType.NAVIGATE_MAPS -> "Maps"
            ActionType.OPEN_CAMERA -> "Camera"
            ActionType.OPEN_SCANNER -> "Scanner"
            ActionType.OPEN_SETTINGS -> "Settings"
            ActionType.SCREEN_CAST -> if (lower == "off") "Cast OFF" else "Cast ON"
            ActionType.TAKE_SCREENSHOT -> "Screenshot"
            ActionType.SCREEN_RECORD -> if (lower == "stop") "Rec Stop" else "Rec Start"
            ActionType.SCREEN_ACTION -> when {
                lower.startsWith("read_screen") -> "Read"
                lower.startsWith("scroll") -> "Scroll"
                lower.startsWith("swipe") -> "Swipe"
                lower.startsWith("go_back") -> "Back"
                lower.startsWith("go_home") -> "Home"
                lower.startsWith("type") -> "Type"
                else -> "Tap"
            }
            ActionType.MAKE_CALL -> "Call"
            ActionType.SEND_WHATSAPP -> "WhatsApp"
            ActionType.SEND_SMS -> "SMS"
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

    private val ROTATED_HONORIFIC_TOKENS = listOf(
        "बॉस", "मिस्टर अमित", "boss", "mr. amit", "mr amit"
    )

    fun applyNaturalAddress(reply: String, preferredAddress: String?): String {
        val cleanReply = reply.trim()
        val addr = preferredAddress?.trim().orEmpty()
        if (cleanReply.isEmpty() || addr.isEmpty()) return cleanReply
        if (cleanReply.contains(addr, ignoreCase = true)) return cleanReply

        val isRotatedChoice = addr.equals("बॉस", ignoreCase = true) ||
            addr.equals("सर", ignoreCase = true) ||
            addr.equals("मिस्टर अमित", ignoreCase = true) ||
            addr.equals("Boss", ignoreCase = true) ||
            addr.equals("Sir", ignoreCase = true) ||
            addr.equals("Mr. Amit", ignoreCase = true)
        if (isRotatedChoice && ROTATED_HONORIFIC_TOKENS.any { cleanReply.contains(it, ignoreCase = true) }) {
            return cleanReply
        }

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
        preferredLanguage: PreferredSpeechLanguage? = null,
        humorEnabled: Boolean = false,
        humorSeed: Int = 0
    ): String {
        val isHindi = resolveUseHindi(localeTag, preferredLanguage)
        val t = target.trim()
        val lower = t.lowercase()
        val cleanAppRaw = t.removePrefix("pkg:").removePrefix("PKG:").substringAfterLast('.')
        val appLabel = cleanAppRaw.replaceFirstChar { it.uppercaseChar() }.take(18).ifBlank { if (isHindi) "ऐप" else "App" }

        val base = if (isHindi) {
            when (action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (lower) {
                    "on" -> "जी सर, टॉर्च चालू कर दी है।"
                    "off" -> "जी सर, टॉर्च बंद कर दी है।"
                    else -> "जी सर, टॉर्च बदल दी है।"
                }
                ActionType.ADJUST_VOLUME -> when {
                    lower == "up" -> "जी सर, आवाज़ बढ़ा दी है।"
                    lower == "down" -> "जी सर, आवाज़ कम कर दी है।"
                    lower == "mute" -> "जी सर, आवाज़ म्यूट कर दी है।"
                    lower == "unmute" -> "जी सर, आवाज़ फिर से चालू कर दी है।"
                    lower == "max" -> "जी सर, आवाज़ पूरी कर दी है।"
                    lower.startsWith("set:") -> {
                        val pct = lower.substringAfter("set:").trim()
                        "जी सर, आवाज़ $pct प्रतिशत पर सेट कर दी है।"
                    }
                    else -> "जी सर, आवाज़ अपडेट कर दी है।"
                }
                ActionType.OPEN_APP -> "जी सर, $appLabel खोल दिया है।"
                ActionType.PLAY_YOUTUBE -> "बिल्कुल सर, यूट्यूब चला दिया है।"
                ActionType.MEDIA_CONTROL -> when (lower) {
                    "next" -> "जी सर, अगला गाना चला दिया है।"
                    "previous", "prev" -> "जी सर, पिछला गाना चला दिया है।"
                    "pause" -> "जी सर, प्लेबैक रोक दिया है।"
                    "stop" -> "जी सर, मीडिया बंद कर दिया है।"
                    else -> "जी सर, प्लेबैक चालू कर दिया है।"
                }
                ActionType.SET_TIMER -> "जी सर, टाइमर सेट कर दिया है।"
                ActionType.SET_ALARM -> {
                    val time = t.substringBefore('|').trim()
                    if (time.isNotEmpty()) "जी सर, $time का अलार्म लगा दिया है।" else "जी सर, अलार्म सेट कर दिया है।"
                }
                ActionType.SET_REMINDER -> when {
                    lower == "list" -> compress(fallbackReply, maxWords = 24, maxChars = 160, maxSentences = 2)
                    lower.startsWith("delete:") -> compress(fallbackReply, maxWords = 18, maxChars = 130, maxSentences = 1).ifBlank { "जी सर, रिमाइंडर हटा दिया है।" }
                    lower.startsWith("complete:") -> compress(fallbackReply, maxWords = 18, maxChars = 130, maxSentences = 1).ifBlank { "जी सर, रिमाइंडर पूरा मार्क कर दिया है।" }
                    else -> "जी सर, रिमाइंडर सेट कर दिया है। समय पर याद दिला दूँगी।"
                }
                ActionType.SEARCH_WEB -> "जी सर, गूगल सर्च खोल दिया है।"
                ActionType.NAVIGATE_MAPS -> "जी सर, मैप्स पर रास्ता शुरू कर दिया है।"
                ActionType.OPEN_CAMERA -> "जी सर, कैमरा तैयार है।"
                ActionType.OPEN_SCANNER -> if (lower.startsWith("lidar")) "जी सर, 3D LiDAR स्कैन शुरू कर रही हूँ।" else "जी सर, स्कैनर लेंस खोल रही हूँ।"
                ActionType.OPEN_SETTINGS -> "जी सर, सेटिंग्स खोल दी हैं।"
                ActionType.SCREEN_CAST -> when (lower) {
                    "off" -> "जी सर, स्क्रीन कास्ट बंद कर दिया है।"
                    else -> "जी सर, स्क्रीन कास्ट सक्रिय है।"
                }
                ActionType.TAKE_SCREENSHOT -> "बिल्कुल सर, स्क्रीनशॉट सेव कर लिया है।"
                ActionType.SCREEN_RECORD -> when (lower) {
                    "stop" -> "जी सर, स्क्रीन रिकॉर्डिंग सेव हो गई है।"
                    else -> "जी सर, रिकॉर्डिंग शुरू करने के लिए स्टार्ट नाउ पर टैप करें।"
                }
                ActionType.SCREEN_ACTION -> when {
                    lower.startsWith("read_screen") -> compress(fallbackReply, maxWords = 28, maxChars = 185, maxSentences = 2)
                    lower == "scroll_down" -> "जी सर, नीचे स्क्रॉल कर दिया है।"
                    lower == "scroll_up" -> "जी सर, ऊपर स्क्रॉल कर दिया है।"
                    lower == "swipe_left" -> "जी सर, बाईं ओर स्वाइप कर दिया है।"
                    lower == "swipe_right" -> "जी सर, दाईं ओर स्वाइप कर दिया है।"
                    lower == "go_back" || lower == "back" -> "जी सर, पिछली स्क्रीन पर आ गई हूँ।"
                    lower == "go_home" || lower == "home" -> "जी सर, होम स्क्रीन तैयार है।"
                    lower == "open_recents" -> "जी सर, रीसेंट ऐप्स खोल दिए हैं।"
                    lower == "open_notifications" -> "जी सर, नोटिफिकेशन खोल दिए हैं।"
                    lower == "open_quick_settings" -> "जी सर, क्विक सेटिंग्स खोल दी हैं।"
                    lower.startsWith("type_") -> "जी सर, टाइप कर दिया है।"
                    lower.startsWith("click_text:") || lower.startsWith("tap_") -> "हो गया सर, टैप कर दिया है।"
                    else -> "हो गया सर।"
                }
                ActionType.MAKE_CALL -> "जी सर, डायलर तैयार है।"
                ActionType.SEND_WHATSAPP -> "जी सर, व्हाट्सएप खोल दिया है।"
                ActionType.SEND_SMS -> "जी सर, एसएमएस मैसेज तैयार है।"
                ActionType.QUICK_NOTE,
                ActionType.DEVICE_STATUS -> compress(fallbackReply, maxWords = 28, maxChars = 200, maxSentences = 2)
                ActionType.NONE -> compress(fallbackReply, maxWords = 28, maxChars = 185, maxSentences = 2)
            }
        } else {
            when (action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (lower) {
                    "on" -> "Right away, Sir. Torch is on."
                    "off" -> "Torch is off, Sir."
                    else -> "Torch toggled, Sir."
                }
                ActionType.ADJUST_VOLUME -> when {
                    lower == "up" -> "Volume increased, Sir."
                    lower == "down" -> "Volume lowered, Sir."
                    lower == "mute" -> "Audio muted, Sir."
                    lower == "unmute" -> "Audio restored, Sir."
                    lower == "max" -> "Volume set to maximum, Sir."
                    lower.startsWith("set:") -> {
                        val pct = lower.substringAfter("set:").trim()
                        "Volume set to $pct percent, Sir."
                    }
                    else -> "Volume updated, Sir."
                }
                ActionType.OPEN_APP -> "Certainly, Sir. Opening $appLabel."
                ActionType.PLAY_YOUTUBE -> "Right away, Sir. Playing on YouTube."
                ActionType.MEDIA_CONTROL -> when (lower) {
                    "next" -> "Playing the next track, Sir."
                    "previous", "prev" -> "Returning to the previous track, Sir."
                    "pause" -> "Playback paused, Sir."
                    "stop" -> "Playback stopped, Sir."
                    else -> "Resuming playback, Sir."
                }
                ActionType.SET_TIMER -> "Timer is set, Sir."
                ActionType.SET_ALARM -> {
                    val time = t.substringBefore('|').trim()
                    if (time.isNotEmpty()) "Alarm set for $time, Sir." else "Alarm is set, Sir."
                }
                ActionType.SET_REMINDER -> when {
                    lower == "list" -> compress(fallbackReply, maxWords = 24, maxChars = 160, maxSentences = 2)
                    lower.startsWith("delete:") -> compress(fallbackReply, maxWords = 18, maxChars = 130, maxSentences = 1).ifBlank { "Reminder removed, Sir." }
                    lower.startsWith("complete:") -> compress(fallbackReply, maxWords = 18, maxChars = 130, maxSentences = 1).ifBlank { "Reminder marked done, Sir." }
                    else -> "Reminder scheduled, Sir. I will notify you on time."
                }
                ActionType.SEARCH_WEB -> "Search results are ready, Sir."
                ActionType.NAVIGATE_MAPS -> "Navigation engaged, Sir."
                ActionType.OPEN_CAMERA -> "Camera is ready, Sir."
                ActionType.OPEN_SCANNER -> if (lower.startsWith("lidar")) "3D LiDAR scanner ready, Sir." else "Scanner lens is ready, Sir."
                ActionType.OPEN_SETTINGS -> "Settings opened, Sir."
                ActionType.SCREEN_CAST -> if (lower == "off") "Screen cast offline, Sir." else "Screen cast is now online, Sir."
                ActionType.TAKE_SCREENSHOT -> "Screenshot captured and saved, Sir."
                ActionType.SCREEN_RECORD -> if (lower == "stop") "Recording saved, Sir." else "Tap Start Now to begin recording, Sir."
                ActionType.SCREEN_ACTION -> when {
                    lower.startsWith("read_screen") -> compress(fallbackReply, maxWords = 28, maxChars = 185, maxSentences = 2)
                    lower == "scroll_down" -> "Scrolled down, Sir."
                    lower == "scroll_up" -> "Scrolled up, Sir."
                    lower == "swipe_left" -> "Swiped left, Sir."
                    lower == "swipe_right" -> "Swiped right, Sir."
                    lower == "go_back" || lower == "back" -> "Stepped back, Sir."
                    lower == "go_home" || lower == "home" -> "Back on the home screen, Sir."
                    lower == "open_recents" -> "Recent apps opened, Sir."
                    lower == "open_notifications" -> "Notifications opened, Sir."
                    lower == "open_quick_settings" -> "Quick settings opened, Sir."
                    lower.startsWith("type_") -> "Entered as requested, Sir."
                    lower.startsWith("click_text:") || lower.startsWith("tap_") -> "Tapped, Sir."
                    else -> "Done, Sir."
                }
                ActionType.MAKE_CALL -> "Dialer is ready, Sir."
                ActionType.SEND_WHATSAPP -> "WhatsApp is ready, Sir."
                ActionType.SEND_SMS -> "SMS composer is ready, Sir."
                ActionType.QUICK_NOTE,
                ActionType.DEVICE_STATUS -> compress(fallbackReply, maxWords = 28, maxChars = 200, maxSentences = 2)
                ActionType.NONE -> compress(fallbackReply, maxWords = 28, maxChars = 185, maxSentences = 2)
            }
        }
        val finalBase = if (humorEnabled) {
            applyCommandHumorTwist(base, action, lower, isHindi, humorSeed)
        } else {
            base
        }
        return applyNaturalAddress(finalBase, preferredAddress)
    }

    private fun applyCommandHumorTwist(
        base: String,
        action: ActionType,
        targetLower: String,
        isHindi: Boolean,
        seed: Int
    ): String {
        val pick = kotlin.math.abs(seed) % 2
        return if (isHindi) {
            when (action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (targetLower) {
                    "on" -> if (pick == 0) "जी सर, टॉर्च चालू कर दी है — अब अँधेरे की छुट्टी!" else "जी सर, रोशनी हाज़िर है — अब कुछ छुप नहीं पाएगा!"
                    "off" -> if (pick == 0) "जी सर, टॉर्च बंद कर दी है — बैटरी भी खुश होगी!" else base
                    else -> base
                }
                ActionType.ADJUST_VOLUME -> when {
                    targetLower == "up" || targetLower == "max" ->
                        if (pick == 0) "जी सर, आवाज़ बढ़ा दी है — अब माहौल बन जाएगा!" else "जी सर, आवाज़ तेज़ कर दी है — पड़ोसियों को भी थोड़ी रौनक मिले!"
                    targetLower == "mute" -> "जी सर, सन्नाटा लागू कर दिया है।"
                    else -> base
                }
                ActionType.PLAY_YOUTUBE ->
                    if (pick == 0) "बिल्कुल सर, यूट्यूब चला दिया है — काम से थोड़ा ब्रेक तो बनता है!" else "बिल्कुल सर, यूट्यूब तैयार है — पॉपकॉर्न का इंतज़ाम आप देख लीजिए!"
                ActionType.TAKE_SCREENSHOT ->
                    if (pick == 0) "बिल्कुल सर, स्क्रीनशॉट सेव कर लिया है — पक्का सबूत तैयार है!" else "हो गया सर, फोटो खींचकर लॉक कर दी है!"
                ActionType.SET_REMINDER ->
                    if (targetLower != "list" && !targetLower.startsWith("delete:") && !targetLower.startsWith("complete:")) {
                        if (pick == 0) "जी सर, रिमाइंडर लॉक कर दिया है — आप भूल भी जाएँ, मैं नहीं भूलूँगी!" else "जी सर, रिमाइंडर सेट है — मेरी याददाश्त पर भरोसा रखिए!"
                    } else base
                ActionType.OPEN_SCANNER ->
                    if (pick == 0) "जी सर, स्कैनर लेंस तैयार है — लाइए, क्या जासूसों की तरह स्कैन करना है?" else "जी सर, स्कैनर खोल दिया है — कुछ भी दिखाइए, पता लगा दूँगी!"
                ActionType.OPEN_APP -> base.trimEnd('।') + " — चलिए, काम या मस्ती शुरू!"
                ActionType.DEVICE_STATUS ->
                    if (targetLower.contains("battery")) "$base थोड़ा चार्जिंग का भी ख्याल रखिएगा।" else base
                else -> base
            }
        } else {
            when (action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (targetLower) {
                    "on" -> if (pick == 0) "Right away, Sir. Torch is on — darkness officially retired." else "Let there be light, Sir — torch is online."
                    "off" -> if (pick == 0) "Torch is off, Sir — your battery sends its thanks." else base
                    else -> base
                }
                ActionType.ADJUST_VOLUME -> when {
                    targetLower == "up" || targetLower == "max" ->
                        if (pick == 0) "Volume turned up, Sir. Let's hope the neighbors appreciate your taste." else "Audio boosted, Sir — concert mode activated."
                    targetLower == "mute" -> "Silence engaged, Sir. Peaceful already."
                    else -> base
                }
                ActionType.PLAY_YOUTUBE ->
                    if (pick == 0) "Right away, Sir. YouTube is live — a little break never hurts." else "YouTube is ready, Sir — I'll handle the tech, you handle the popcorn."
                ActionType.TAKE_SCREENSHOT ->
                    if (pick == 0) "Screenshot captured and saved, Sir — evidence secured." else "Snapped and saved, Sir — not a pixel missed."
                ActionType.SET_REMINDER ->
                    if (targetLower != "list" && !targetLower.startsWith("delete:") && !targetLower.startsWith("complete:")) {
                        if (pick == 0) "Reminder locked in, Sir — even if you forget, I certainly won't." else "Reminder scheduled, Sir — my memory never naps."
                    } else base
                ActionType.OPEN_SCANNER ->
                    if (pick == 0) "Scanner lens ready, Sir. Show me what we're investigating." else "Apple-style scanner online, Sir — ready for detective work."
                ActionType.OPEN_APP -> base.trimEnd('.') + " — shall we get productive, or just pretend?"
                ActionType.DEVICE_STATUS ->
                    if (targetLower.contains("battery")) "$base Do keep a charger handy, just in case." else base
                else -> base
            }
        }
    }

    private fun summarizeStepLabelNatural(step: PlannedStep, isHindi: Boolean): String {
        val lower = step.target.trim().lowercase()
        val cleanApp = step.target.trim().removePrefix("pkg:").removePrefix("PKG:").substringAfterLast('.')
        val app = cleanApp.replaceFirstChar { it.uppercaseChar() }.take(14).ifBlank { if (isHindi) "ऐप" else "App" }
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
                ActionType.SET_REMINDER -> "रिमाइंडर"
                ActionType.SEARCH_WEB -> "सर्च"
                ActionType.NAVIGATE_MAPS -> "मैप्स"
                ActionType.OPEN_CAMERA -> "कैमरा"
                ActionType.OPEN_SCANNER -> "स्कैनर"
                ActionType.OPEN_SETTINGS -> "सेटिंग्स"
                ActionType.SCREEN_CAST -> if (lower == "off") "कास्ट बंद" else "कास्ट चालू"
                ActionType.TAKE_SCREENSHOT -> "स्क्रीनशॉट"
                ActionType.SCREEN_RECORD -> if (lower == "stop") "रिकॉर्डिंग सेव" else "रिकॉर्डिंग शुरू"
                ActionType.SCREEN_ACTION -> when {
                    lower.startsWith("read_screen") -> "स्क्रीन जानकारी"
                    lower.startsWith("scroll") -> "स्क्रॉल"
                    lower.startsWith("swipe") -> "स्वाइप"
                    lower.startsWith("go_back") -> "पीछे"
                    lower.startsWith("go_home") -> "होम"
                    lower.startsWith("type") -> "टाइप"
                    else -> "टैप"
                }
                ActionType.MAKE_CALL -> "कॉल"
                ActionType.SEND_WHATSAPP -> "व्हाट्सएप"
                ActionType.SEND_SMS -> "एसएमएस"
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
                ActionType.SET_REMINDER -> "Reminder"
                ActionType.SEARCH_WEB -> "Search"
                ActionType.NAVIGATE_MAPS -> "Maps"
                ActionType.OPEN_CAMERA -> "Camera"
                ActionType.OPEN_SCANNER -> "Scanner"
                ActionType.OPEN_SETTINGS -> "Settings"
                ActionType.SCREEN_CAST -> if (lower == "off") "Cast off" else "Cast on"
                ActionType.TAKE_SCREENSHOT -> "Screenshot"
                ActionType.SCREEN_RECORD -> if (lower == "stop") "Recording saved" else "Recording started"
                ActionType.SCREEN_ACTION -> when {
                    lower.startsWith("read_screen") -> "Screen info"
                    lower.startsWith("scroll") -> "Scroll"
                    lower.startsWith("swipe") -> "Swipe"
                    lower.startsWith("go_back") -> "Back"
                    lower.startsWith("go_home") -> "Home"
                    lower.startsWith("type") -> "Type"
                    else -> "Tap"
                }
                ActionType.MAKE_CALL -> "Call"
                ActionType.SEND_WHATSAPP -> "WhatsApp"
                ActionType.SEND_SMS -> "SMS"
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
            return applyNaturalAddress(if (isHindi) "हो गया सर।" else "Done, Sir.", preferredAddress)
        }
        val labels = completedSteps.take(4).joinToString(", ") { summarizeStepLabelNatural(it, isHindi) }
        val base = if (isHindi) {
            val suffix = if (completedSteps.size > 4) " आदि" else ""
            if (completedSteps.size >= totalRequested) {
                "जी सर, सभी $totalRequested काम पूरे हो गए हैं: $labels$suffix।"
            } else {
                "जी सर, $totalRequested में से ${completedSteps.size} काम पूरे हो गए हैं: $labels$suffix।"
            }
        } else {
            val suffix = if (completedSteps.size > 4) ", and more" else ""
            if (completedSteps.size >= totalRequested) {
                "All $totalRequested steps complete, Sir: $labels$suffix."
            } else {
                "${completedSteps.size} of $totalRequested steps complete, Sir: $labels$suffix."
            }
        }
        return applyNaturalAddress(base, preferredAddress)
    }
}
