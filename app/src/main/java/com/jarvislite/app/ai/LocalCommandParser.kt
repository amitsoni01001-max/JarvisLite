package com.jarvislite.app.ai

import com.jarvislite.app.executor.AlarmParser
import com.jarvislite.app.executor.AppMatcher
import com.jarvislite.app.executor.TimerParser
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction

/**
 * Pure Kotlin instant on-device parser for clear Hindi, Hinglish, and English commands.
 * Powers <20ms local fast-path execution and graceful offline / no-API-key fallback.
 * Returns null for general Q&A or ambiguous utterances so Gemini REST API handles them.
 */
object LocalCommandParser {

    fun parse(rawInput: String): AssistantAction? {
        val input = rawInput.trim()
        if (input.isEmpty()) return null

        val lower = TimerParser.normalizeDevanagariText(input)
            .lowercase()
            .replace("जर्विस", "")
            .replace("जार्विस", "")
            .replace("jarvis", "")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (lower.isEmpty()) return null

        // 1. Flashlight / Torch
        parseFlashlight(lower)?.let { return it }

        // 2. Volume
        parseVolume(lower)?.let { return it }

        // 3. Device status (Battery / Time / Date / System Report)
        parseDeviceStatus(lower)?.let { return it }

        // 3b. Live Screen Cast toggle
        parseScreenCast(lower)?.let { return it }

        // 3c. Voice Screenshot & Screen Recording
        parseScreenCapture(lower)?.let { return it }

        // 3d. Customizable Reminders (before quick notes)
        parseReminder(input, lower)?.let { return it }

        // 4. Quick Voice Notes Vault
        parseQuickNote(input, lower)?.let { return it }

        // 5. Screen navigation & click actions
        parseScreenAction(input, lower)?.let { return it }

        // 6. Settings panels
        parseSettings(lower)?.let { return it }

        // 7. Timer
        if (containsAny(lower, "timer", "टाइमर")) {
            val parsed = TimerParser.parse(lower)
            if (parsed != null) {
                return buildAction(
                    ActionType.SET_TIMER,
                    "${parsed.seconds}",
                    "Timer set kar diya ${parsed.seconds} second ke liye, sir."
                )
            }
        }

        // 8. Alarm
        if (containsAny(lower, "alarm", "अलार्म")) {
            val parsed = AlarmParser.parse(input)
            if (parsed != null) {
                return buildAction(
                    ActionType.SET_ALARM,
                    parsed.formatted24h(),
                    "जी सर, ${parsed.formatted24h()} का अलार्म सेट कर रही हूँ।"
                )
            }
        }

        // 9. Media playback controls (before YouTube search)
        parseMediaControl(lower)?.let { return it }

        // 10. YouTube playback / music search
        parseYouTubePlay(input, lower)?.let { return it }

        // 11. WhatsApp message
        parseWhatsApp(input, lower)?.let { return it }

        // 11b. Safe SMS compose
        parseSms(input, lower)?.let { return it }

        // 12. Phone call
        parseCall(input, lower)?.let { return it }

        // 13. Google Maps navigation
        parseNavigateMaps(input)?.let { return it }

        // 13b. Apple-style Document Scanner & Visual Lens (before regular camera)
        parseScanner(lower)?.let { return it }

        // 14. Camera shortcuts (selfie / video / photo)
        parseCamera(lower)?.let { return it }

        // 15. Google web search
        parseWebSearch(input, lower)?.let { return it }

        // 16. Open app
        parseOpenApp(input, lower)?.let { return it }

        return null
    }

    private fun parseFlashlight(lower: String): AssistantAction? {
        if (containsAny(lower, "screen light", "display light", "light mode", "brightness")) {
            return null
        }
        val mentionsTorch = containsAny(
            lower, "torch", "flashlight", "flash light", "टॉर्च", "फ्लैशलाइट", "फ्लैश लाइट", "light"
        )
        if (!mentionsTorch) return null
        // Avoid hijacking unrelated sentences containing "light" unless an on/off verb is present.
        val isOn = containsAny(lower, "on", "jalao", "chalu", "start", "enable", "ऑन", "जलाओ", "चालू", "खोलो")
        val isOff = containsAny(lower, "off", "band", "bujhao", "stop", "disable", "ऑफ", "बंद", "बुझाओ")
        if (lower.contains("light") && !containsAny(lower, "torch", "flash", "टॉर्च", "फ्लैश") && !isOn && !isOff) {
            return null
        }
        return when {
            isOff -> buildAction(ActionType.TOGGLE_FLASHLIGHT, "off", "Torch band kar di.")
            isOn -> buildAction(ActionType.TOGGLE_FLASHLIGHT, "on", "Torch on kar di.")
            else -> buildAction(ActionType.TOGGLE_FLASHLIGHT, "toggle", "Torch toggle kar di.")
        }
    }

    private fun parseVolume(lower: String): AssistantAction? {
        if (containsAny(lower, "sound setting", "voice lock", "voice profile", "meri aawaz", "apni aawaz")) {
            return null
        }
        val mentionsVol = containsAny(lower, "volume", "awaz", "awaaz", "sound", "वॉल्यूम", "आवाज़", "आवाज")
        if (lower == "mute" || lower == "silent" || lower == "म्यूट" ||
            (mentionsVol && containsAny(lower, "mute", "silent", "zero", "म्यूट", "बंद"))
        ) {
            return buildAction(ActionType.ADJUST_VOLUME, "mute", "Volume mute kar diya.")
        }
        if (lower == "unmute" || (mentionsVol && containsAny(lower, "unmute", "अनम्यूट"))) {
            return buildAction(ActionType.ADJUST_VOLUME, "unmute", "Volume unmute kar diya.")
        }
        if (!mentionsVol) return null

        val pctMatch = Regex("(\\d{1,3})\\s*%?").find(lower)
        if (pctMatch != null && containsAny(lower, "set", "kar", "karo", "percent", "%", "पर", "करो")) {
            val pct = pctMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
            if (pct != null) {
                return buildAction(ActionType.ADJUST_VOLUME, "set:$pct", "Volume $pct percent set kar diya.")
            }
        }
        if (containsAny(lower, "max", "full", "100", "फुल", "मैक्स")) {
            return buildAction(ActionType.ADJUST_VOLUME, "max", "Volume full kar diya.")
        }
        if (containsAny(lower, "up", "increase", "raise", "badhao", "badha", "zyada", "louder", "बढ़ाओ", "बढ़ा", "तेज़", "तेज", "ज़्यादा")) {
            return buildAction(ActionType.ADJUST_VOLUME, "up", "Volume badha diya.")
        }
        if (containsAny(lower, "down", "decrease", "lower", "kam", "dheeme", "quieter", "कम", "धीमे", "घटाओ")) {
            return buildAction(ActionType.ADJUST_VOLUME, "down", "Volume kam kar diya.")
        }
        return null
    }

    private fun parseDeviceStatus(lower: String): AssistantAction? {
        if (containsAny(lower, "system status", "jarvis status", "system report", "status report", "all systems", "सिस्टम स्टेटस")) {
            return buildAction(ActionType.DEVICE_STATUS, "system", "Running system diagnostics, sir.")
        }
        if (containsAny(lower, "today's date", "what date", "aaj ki tareekh", "tareekh", "tarikh", "आज की तारीख", "तारीख", "date kya")) {
            return buildAction(ActionType.DEVICE_STATUS, "date", "जी सर, आज की तारीख देख रही हूँ।")
        }
        if (containsAny(lower, "battery", "बैटरी")) {
            return buildAction(ActionType.DEVICE_STATUS, "battery", "जी सर, बैटरी देख रही हूँ।")
        }
        if (containsAny(lower, "time kya", "what time", "what's the time", "samay", "टाइम क्या", "समय क्या", "कितने बजे")) {
            return buildAction(ActionType.DEVICE_STATUS, "time", "जी सर, अभी समय बता रही हूँ।")
        }
        return null
    }

    private fun parseQuickNote(raw: String, lower: String): AssistantAction? {
        val parsed = com.jarvislite.app.model.NoteVoiceHelper.parseVoiceCommand(raw) ?: return null
        val target = parsed.toWireTarget()
        val reply = when (parsed.kind) {
            com.jarvislite.app.model.NoteVoiceIntentKind.CLEAR_ALL -> "जी सर, सभी नोट्स हटा रही हूँ।"
            com.jarvislite.app.model.NoteVoiceIntentKind.DELETE_LAST -> "जी सर, आखिरी नोट हटा रही हूँ।"
            com.jarvislite.app.model.NoteVoiceIntentKind.DELETE_MATCH -> "जी सर, '${parsed.query}' वाला नोट हटा रही हूँ।"
            com.jarvislite.app.model.NoteVoiceIntentKind.OPEN_PAGE -> "जी सर, Apple Notes खोल रही हूँ।"
            com.jarvislite.app.model.NoteVoiceIntentKind.READ_ALL,
            com.jarvislite.app.model.NoteVoiceIntentKind.QUERY -> "जी सर, आपके नोट्स पढ़ रही हूँ।"
            com.jarvislite.app.model.NoteVoiceIntentKind.APPEND,
            com.jarvislite.app.model.NoteVoiceIntentKind.ADD -> "जी सर, नोट सेव कर रही हूँ।"
        }
        return buildAction(ActionType.QUICK_NOTE, target, reply)
    }

    private fun parseMediaControl(lower: String): AssistantAction? {
        if (containsAny(lower, "next song", "next track", "next music", "skip song", "agla gaana", "agla song", "अगला गाना")) {
            return buildAction(ActionType.MEDIA_CONTROL, "next", "जी सर, अगला गाना चला रही हूँ।")
        }
        if (containsAny(lower, "previous song", "previous track", "prev song", "pichla gaana", "pichla song", "पिछला गाना")) {
            return buildAction(ActionType.MEDIA_CONTROL, "previous", "जी सर, पिछला गाना चला रही हूँ।")
        }
        return when (lower) {
            "pause", "pause music", "pause song", "pause video", "gaana roko", "music roko", "गाना रोको", "म्यूजिक रोको" ->
                buildAction(ActionType.MEDIA_CONTROL, "pause", "Media pause kar diya, sir.")
            "resume", "resume music", "play music", "play song", "gaana chalao", "music chalao", "गाना चलाओ",
            "play pause", "play/pause" ->
                buildAction(ActionType.MEDIA_CONTROL, "play_pause", "Playback toggle kar diya, sir.")
            "stop music", "stop song", "music band karo", "gaana band karo", "गाना बंद करो" ->
                buildAction(ActionType.MEDIA_CONTROL, "stop", "Media stop kar diya, sir.")
            else -> null
        }
    }

    private fun parseCamera(lower: String): AssistantAction? {
        if (containsAny(lower, "gallery", "dikhao", "show", "delete")) return null
        return when {
            containsAny(lower, "selfie", "सेल्फी", "front camera") ->
                buildAction(ActionType.OPEN_CAMERA, "selfie", "Selfie camera ready hai, sir.")
            containsAny(lower, "video record", "record video", "video camera", "वीडियो रिकॉर्ड", "वीडियो बनाओ") ->
                buildAction(ActionType.OPEN_CAMERA, "video", "जी सर, वीडियो कैमरा तैयार कर रही हूँ।")
            containsAny(lower, "take photo", "take a photo", "click photo", "photo khicho", "photo lo", "फोटो खींचो", "फोटो लो") ->
                buildAction(ActionType.OPEN_CAMERA, "photo", "जी सर, कैमरा तैयार कर रही हूँ।")
            else -> null
        }
    }

    private fun parseNavigateMaps(raw: String): AssistantAction? {
        val en = Regex("^(?:navigate|directions|route|take me)\\s+(?:to\\s+)?(.+)$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (en != null) {
            val dest = en.groupValues[1].trim()
            if (dest.isNotEmpty()) {
                return buildAction(ActionType.NAVIGATE_MAPS, dest, "जी सर, $dest का रास्ता शुरू कर रही हूँ।")
            }
        }
        val hi = Regex("^(.+?)\\s+(?:ka|ke|ki|का|के|की)\\s+(?:rasta|raasta|route|directions|रास्ता).*$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (hi != null) {
            val dest = hi.groupValues[1].trim()
            if (dest.isNotEmpty()) {
                return buildAction(ActionType.NAVIGATE_MAPS, dest, "जी सर, मैप्स पर $dest का रास्ता खोल रही हूँ।")
            }
        }
        val mapsPrefix = Regex("^(?:google\\s+)?maps\\s+(?:par|pe|on|पर)\\s+(.+?)(?:\\s+(?:dikhao|search|navigate|दिखाओ))?$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (mapsPrefix != null) {
            val dest = mapsPrefix.groupValues[1].trim()
            if (dest.isNotEmpty()) {
                return buildAction(ActionType.NAVIGATE_MAPS, dest, "जी सर, मैप्स पर $dest खोल रही हूँ।")
            }
        }
        return null
    }

    private fun parseScreenCast(lower: String): AssistantAction? {
        val mentionsCast = containsAny(
            lower,
            "screen cast",
            "screencast",
            "screen share",
            "screenshare",
            "screen vision",
            "स्क्रीन कास्ट",
            "स्क्रीन शेयर"
        )
        if (!mentionsCast) return null
        val isOff = containsAny(lower, "off", "band", "stop", "disable", "ऑफ", "बंद")
        val isOn = containsAny(lower, "on", "chalu", "start", "enable", "ऑन", "चालू")
        return when {
            isOff -> buildAction(ActionType.SCREEN_CAST, "off", "Live Screen Cast band kar diya, sir.")
            isOn -> buildAction(ActionType.SCREEN_CAST, "on", "जी सर, स्क्रीन कास्ट चालू कर रही हूँ।")
            else -> buildAction(ActionType.SCREEN_CAST, "toggle", "जी सर, स्क्रीन कास्ट बदल रही हूँ।")
        }
    }

    private fun parseScreenCapture(lower: String): AssistantAction? {
        if (containsAny(lower, "gallery", "dikhao", "show", "delete", "hatado", "hatao", "share", "bhejo", "send")) {
            return null
        }

        val mentionsScreenRec = containsAny(
            lower,
            "screen record",
            "screen recording",
            "screenrecorder",
            "screen recorder",
            "record screen",
            "record my screen",
            "record the screen",
            "स्क्रीन रिकॉर्ड",
            "स्क्रीन रिकॉर्डिंग",
            "स्क्रीन की रिकॉर्डिंग"
        )
        val isGenericStopRec = containsAny(
            lower,
            "stop recording",
            "stop screen recording",
            "recording stop",
            "recording band",
            "recording roko",
            "end recording",
            "save recording",
            "रिकॉर्डिंग बंद",
            "रिकॉर्डिंग रोको",
            "रिकॉर्डिंग स्टॉप"
        )
        if (isGenericStopRec) {
            return buildAction(
                ActionType.SCREEN_RECORD,
                "stop",
                "जी सर, स्क्रीन रिकॉर्डिंग बंद करके सेव कर रही हूँ।"
            )
        }
        if (mentionsScreenRec) {
            val isStop = containsAny(
                lower,
                "stop", "off", "band", "roko", "end", "close", "finish", "save",
                "बंद", "रोको", "ऑफ", "खत्म"
            )
            return when {
                isStop -> buildAction(
                    ActionType.SCREEN_RECORD,
                    "stop",
                    "जी सर, स्क्रीन रिकॉर्डिंग बंद करके सेव कर रही हूँ।"
                )
                lower.contains("toggle") -> buildAction(
                    ActionType.SCREEN_RECORD,
                    "toggle",
                    "जी सर, स्क्रीन रिकॉर्डिंग बदल रही हूँ।"
                )
                else -> buildAction(
                    ActionType.SCREEN_RECORD,
                    "start",
                    "जी सर, स्क्रीन रिकॉर्डिंग शुरू कर रही हूँ।"
                )
            }
        }

        val mentionsScreenshot = containsAny(
            lower,
            "screenshot",
            "screen shot",
            "screen capture",
            "capture screen",
            "स्क्रीनशॉट",
            "स्क्रीन शॉट"
        )
        if (mentionsScreenshot && !containsAny(lower, "open ", "kholo", "खोलो")) {
            return buildAction(ActionType.TAKE_SCREENSHOT, "", "जी सर, स्क्रीनशॉट ले रही हूँ।")
        }
        return null
    }

    private fun parseScreenAction(raw: String, lower: String): AssistantAction? {
        if (containsAny(lower, "scroll down", "neeche scroll", "niche scroll", "नीचे स्क्रॉल")) {
            return buildAction(ActionType.SCREEN_ACTION, "scroll_down", "जी सर, नीचे स्क्रॉल कर रही हूँ।")
        }
        if (containsAny(lower, "scroll up", "upar scroll", "ऊपर स्क्रॉल")) {
            return buildAction(ActionType.SCREEN_ACTION, "scroll_up", "जी सर, ऊपर स्क्रॉल कर रही हूँ।")
        }
        if (containsAny(lower, "swipe left", "left swipe", "baayein swipe", "बाएं स्वाइप")) {
            return buildAction(ActionType.SCREEN_ACTION, "swipe_left", "जी सर, बाईं ओर स्वाइप कर रही हूँ।")
        }
        if (containsAny(lower, "swipe right", "right swipe", "daayein swipe", "दाएं स्वाइप")) {
            return buildAction(ActionType.SCREEN_ACTION, "swipe_right", "जी सर, दाईं ओर स्वाइप कर रही हूँ।")
        }
        if (lower in setOf("go back", "back", "back jao", "piche jao", "पीछे जाओ", "वापस जाओ")) {
            return buildAction(ActionType.SCREEN_ACTION, "go_back", "जी सर, पिछली स्क्रीन पर जा रही हूँ।")
        }
        if (lower in setOf("go home", "home", "home jao", "home screen", "होम जाओ", "होम स्क्रीन")) {
            return buildAction(ActionType.SCREEN_ACTION, "go_home", "जी सर, होम स्क्रीन पर जा रही हूँ।")
        }
        if (lower in setOf("recents", "recent apps", "recents kholo", "recent apps kholo", "रीसेंट ऐप्स")) {
            return buildAction(ActionType.SCREEN_ACTION, "open_recents", "जी सर, रीसेंट ऐप्स खोल रही हूँ।")
        }
        if (lower in setOf(
                "open notifications",
                "open notification panel",
                "notification panel",
                "notification panel kholo",
                "notification kholo",
                "notifications kholo",
                "notification dikhao",
                "नोटिफिकेशन खोलो"
            )
        ) {
            return buildAction(ActionType.SCREEN_ACTION, "open_notifications", "जी सर, नोटिफिकेशन खोल रही हूँ।")
        }
        if (lower in setOf("quick settings", "quick settings kholo", "control center", "control center kholo", "क्विक सेटिंग्स")) {
            return buildAction(ActionType.SCREEN_ACTION, "open_quick_settings", "जी सर, क्विक सेटिंग्स खोल रही हूँ।")
        }
        val fieldTypeRegex = Regex(
            "^(.+?)\\s+(?:me|mein|par|pe|में|पर)\\s+(.+?)\\s+(?:type\\s+karo|type\\s+kardo|type\\s+kar|likho|likh\\s+do|enter\\s+karo|टाइप\\s+करो|लिखो)(?:\\s+(?:aur|and|phir)\\s+(?:search|send|enter|submit|भेजो|सर्च)\\s*(?:karo|करो)?)?$",
            RegexOption.IGNORE_CASE
        )
        val fieldTypeMatch = fieldTypeRegex.find(raw.trim())
        if (fieldTypeMatch != null) {
            val rawField = fieldTypeMatch.groupValues[1].trim()
            val fieldLower = rawField.lowercase()
            val skipFieldTargets = setOf(
                "google", "youtube", "whatsapp", "maps", "google maps", "note", "notes",
                "गूगल", "यूट्यूब", "व्हाट्सएप", "नोट"
            )
            if (rawField.isNotEmpty() && fieldLower !in skipFieldTargets && !lower.startsWith("note ")) {
                val cleanedField = rawField
                    .replace(Regex("\\s+(?:box|field|bar|बॉक्स)$", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .ifEmpty { rawField }
                val textPayload = fieldTypeMatch.groupValues[2].trim()
                if (textPayload.isNotEmpty()) {
                    val pressEnter = Regex(
                        "(?:aur|and|phir)\\s+(?:search|send|enter|submit|भेजो|सर्च)",
                        RegexOption.IGNORE_CASE
                    ).containsMatchIn(raw)
                    val enterSuffix = if (pressEnter) "|enter" else ""
                    return buildAction(
                        ActionType.SCREEN_ACTION,
                        "type_into_label:$cleanedField|$textPayload$enterSuffix",
                        "Typed."
                    )
                }
            }
        }

        val typePrefix = Regex("^(?:type|likho|enter text|टाइप करो|लिखो)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (typePrefix != null) {
            var text = typePrefix.groupValues[1].trim()
            if (text.isNotEmpty() && !lower.startsWith("note likho")) {
                val enterTail = Regex(
                    "\\s+(?:and|aur|phir)\\s+(?:search|send|enter|submit|भेजो|सर्च)(?:\\s+(?:karo|करो))?$",
                    RegexOption.IGNORE_CASE
                )
                val pressEnter = enterTail.containsMatchIn(text)
                if (pressEnter) {
                    text = text.replace(enterTail, "").trim()
                }
                if (text.isNotEmpty()) {
                    val enterSuffix = if (pressEnter) "|enter" else ""
                    return buildAction(ActionType.SCREEN_ACTION, "type_text:$text$enterSuffix", "Typed.")
                }
            }
        }

        val typeSuffix = Regex(
            "^(.+?)\\s+(?:type\\s+karo|type\\s+kardo|type\\s+kar|likh\\s+do|likho|टाइप\\s+करो|लिखो|लिख\\s+दो)(?:\\s+(?:aur|and|phir)\\s+(?:search|send|enter|submit|भेजो|सर्च)\\s*(?:karo|करो)?)?$",
            RegexOption.IGNORE_CASE
        ).find(raw.trim())
        if (typeSuffix != null && !lower.startsWith("note ") && !lower.startsWith("नोट ")) {
            val text = typeSuffix.groupValues[1].trim()
            if (text.isNotEmpty()) {
                val pressEnter = Regex(
                    "(?:aur|and|phir)\\s+(?:search|send|enter|submit|भेजो|सर्च)",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(raw)
                val enterSuffix = if (pressEnter) "|enter" else ""
                return buildAction(ActionType.SCREEN_ACTION, "type_text:$text$enterSuffix", "Typed.")
            }
        }

        val longPressPrefix = Regex("^(?:long\\s+press|hold)\\s+(?:on\\s+)?(.+)$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (longPressPrefix != null) {
            val cleanedLabel = stripTapFiller(longPressPrefix.groupValues[1].trim())
            if (cleanedLabel.isNotEmpty() && !isVagueVisualTarget(cleanedLabel.lowercase())) {
                return buildAction(ActionType.SCREEN_ACTION, "long_press_text:$cleanedLabel", "Long-pressed.")
            }
        }
        val hindiLongPress = Regex(
            "^(.+?)\\s+(?:(?:par|pe|ko|पर|पे|को)\\s+)?(?:long\\s+press|hold|daba\\s+ke\\s+rakho|dabake\\s+rakho|लॉन्ग\\s+प्रेस|होल्ड)(?:\\s+(?:karo|kardo|kar\\s+do|करो))?$",
            RegexOption.IGNORE_CASE
        ).find(raw.trim())
        if (hindiLongPress != null) {
            val cleanedLabel = stripTapFiller(hindiLongPress.groupValues[1].trim())
            if (cleanedLabel.isNotEmpty() && !isVagueVisualTarget(cleanedLabel.lowercase())) {
                return buildAction(ActionType.SCREEN_ACTION, "long_press_text:$cleanedLabel", "Long-pressed.")
            }
        }

        val clickPrefix = Regex("^(?:click|tap|press|touch|select)\\s+(?:on\\s+)?(.+)$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (clickPrefix != null) {
            val rawLabel = clickPrefix.groupValues[1].trim()
            val cleanedLabel = stripTapFiller(rawLabel)
            if (cleanedLabel.isNotEmpty() && !isVagueVisualTarget(cleanedLabel.lowercase())) {
                return buildAction(ActionType.SCREEN_ACTION, "click_text:$cleanedLabel", "Tapped.")
            }
        }
        val hindiClick = Regex(
            "^(.+?)\\s+(?:(?:par|pe|ko|पर|पे|को)\\s+)?(?:click|tap|touch|press|dabao|davao|daba\\s+do|select\\s+karo|chuno|क्लिक|टैप|टच|दबाओ|दबा\\s+दो|चुनो)(?:\\s+(?:karo|kardo|kar\\s+do|करो))?$",
            RegexOption.IGNORE_CASE
        ).find(raw.trim())
        if (hindiClick != null) {
            val rawLabel = hindiClick.groupValues[1].trim()
            val cleanedLabel = stripTapFiller(rawLabel)
            if (cleanedLabel.isNotEmpty() && !isVagueVisualTarget(cleanedLabel.lowercase())) {
                return buildAction(ActionType.SCREEN_ACTION, "click_text:$cleanedLabel", "Tapped.")
            }
        }
        return null
    }

    private fun stripTapFiller(rawLabel: String): String {
        val cleaned = rawLabel
            .replace(Regex("\\s+(?:button|btn|icon|tab|option|wala|wali|बटन|आइकन|टैब|ऑप्शन)$", RegexOption.IGNORE_CASE), "")
            .trim()
        return cleaned.ifEmpty { rawLabel.trim() }
    }

    private fun isVagueVisualTarget(cleanedLower: String): Boolean {
        val trimmed = cleanedLower.trim()
        val bareGeneric = setOf(
            "button", "btn", "icon", "tab", "option", "this", "that", "it",
            "ye", "yeh", "wo", "woh", "yahan", "waha", "wahan", "बटन", "आइकन"
        )
        if (trimmed.isEmpty() || trimmed in bareGeneric) return true
        return containsAny(
            trimmed,
            "first", "second", "third", "pehla", "doosra", "dusra", "teesra",
            "video", "photo", "image",
            "red", "blue", "green", "yellow", "black", "white",
            "top", "bottom", "left", "right", "upar", "neeche", "niche",
            "three dots", "ye wala", "yeh wala", "is par", "waha", "screen par"
        )
    }

    private fun parseSettings(lower: String): AssistantAction? {
        return when {
            containsAny(lower, "wifi", "wi-fi", "वाईफाई", "वाई-फाई", "internet setting") &&
                containsAny(lower, "setting", "open", "kholo", "panel", "खोलो", "सेटिंग") ->
                buildAction(ActionType.OPEN_SETTINGS, "wifi", "जी सर, वाई-फाई सेटिंग्स खोल रही हूँ।")
            containsAny(lower, "bluetooth", "ब्लूटूथ") &&
                containsAny(lower, "setting", "open", "kholo", "on", "खोलो", "सेटिंग") ->
                buildAction(ActionType.OPEN_SETTINGS, "bluetooth", "जी सर, ब्लूटूथ सेटिंग्स खोल रही हूँ।")
            containsAny(lower, "brightness", "ब्राइटनेस", "display setting") ->
                buildAction(ActionType.OPEN_SETTINGS, "display", "जी सर, डिस्प्ले सेटिंग्स खोल रही हूँ।")
            containsAny(lower, "battery setting", "battery saver") ->
                buildAction(ActionType.OPEN_SETTINGS, "battery", "जी सर, बैटरी सेटिंग्स खोल रही हूँ।")
            containsAny(lower, "sound setting") ->
                buildAction(ActionType.OPEN_SETTINGS, "sound", "जी सर, साउंड सेटिंग्स खोल रही हूँ।")
            containsAny(lower, "location setting", "gps setting") ->
                buildAction(ActionType.OPEN_SETTINGS, "location", "जी सर, लोकेशन सेटिंग्स खोल रही हूँ।")
            else -> null
        }
    }

    private fun parseYouTubePlay(raw: String, lower: String): AssistantAction? {
        if (containsAny(lower, "first video", "second video", "third video", "this video", "pehla video", "ye video", "yeh video", "next video")) {
            return null
        }
        val playEn = Regex("^play\\s+(.+?)\\s+on\\s+youtube$", RegexOption.IGNORE_CASE).find(lower)
        if (playEn != null) {
            val q = playEn.groupValues[1].trim()
            if (q.isNotEmpty()) return buildAction(ActionType.PLAY_YOUTUBE, q, "जी सर, यूट्यूब पर $q चला रही हूँ।")
        }
        val playHi = Regex("(?:youtube|यूट्यूब)\\s+(?:par|pe|पर)\\s+(.+?)\\s*(?:chalao|bajao|play|चलाओ|बजाओ|सर्च|$)", RegexOption.IGNORE_CASE).find(lower)
        if (playHi != null && containsAny(lower, "chalao", "bajao", "play", "चलाओ", "बजाओ", "song", "gaana", "गाना", "video")) {
            val q = playHi.groupValues[1].trim()
            if (q.isNotEmpty()) return buildAction(ActionType.PLAY_YOUTUBE, q, "जी सर, यूट्यूब पर $q चला रही हूँ।")
        }
        val gaana = Regex("^(?:play|gaana chalao|song chalao|गाना चलाओ)\\s+(.+)$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (gaana != null && !containsAny(lower, "video", "music")) {
            val q = gaana.groupValues[1].trim()
            val qLower = q.lowercase()
            val genericTargets = setOf("game", "next", "previous", "this", "that", "it", "again", "pause")
            if (q.isNotEmpty() && !lower.startsWith("play store") && qLower !in genericTargets) {
                return buildAction(ActionType.PLAY_YOUTUBE, q, "जी सर, यूट्यूब पर $q चला रही हूँ।")
            }
        }
        return null
    }

    private fun parseWhatsApp(raw: String, lower: String): AssistantAction? {
        val patterns = listOf(
            Regex("^(?:send\\s+)?whatsapp\\s+(?:to\\s+)?(.+?)\\s+(?:saying|message|msg|ki|:)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+ko\\s+whatsapp\\s+(?:par|pe)?\\s*(?:message|msg|bhejo|likho)\\s+(.+)$", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val m = regex.find(raw.trim())
            if (m != null) {
                val recipient = m.groupValues[1].trim()
                val msg = m.groupValues[2].trim()
                if (recipient.isNotEmpty() && msg.isNotEmpty()) {
                    return buildAction(
                        ActionType.SEND_WHATSAPP,
                        "$recipient|$msg",
                        "$recipient ko WhatsApp message bhejne ke liye confirm karein."
                    )
                }
            }
        }
        if (lower.startsWith("whatsapp message ")) {
            val msg = raw.trim().substringAfter("message", "").trim()
            if (msg.isNotEmpty()) {
                return buildAction(ActionType.SEND_WHATSAPP, "|$msg", "WhatsApp message ready hai, confirm karein.")
            }
        }
        return null
    }

    private fun parseCall(raw: String, lower: String): AssistantAction? {
        val en = Regex("^(?:call|dial|phone)\\s+(.+)$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (en != null) {
            val who = en.groupValues[1]
                .replace(Regex("\\b(ko|karo|lagao|please|jarvis)\\b", RegexOption.IGNORE_CASE), "")
                .trim()
            if (who.isNotEmpty() && !containsAny(lower, "phonepe", "phone settings")) {
                return buildAction(ActionType.MAKE_CALL, who, "$who ko call karne ke liye confirm karein.")
            }
        }
        val hi = Regex("^(.+?)\\s+(?:ko|को)\\s+(?:call|phone|कॉल|फोन)\\s*(?:karo|lagao|करो|लगाओ)?$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (hi != null) {
            val who = hi.groupValues[1].trim()
            if (who.isNotEmpty()) {
                return buildAction(ActionType.MAKE_CALL, who, "$who ko call karne ke liye confirm karein.")
            }
        }
        return null
    }

    private fun parseWebSearch(raw: String, lower: String): AssistantAction? {
        val en = Regex("^(?:google\\s+)?search\\s+(?:for\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (en != null) {
            val q = en.groupValues[1].trim()
            if (q.isNotEmpty()) return buildAction(ActionType.SEARCH_WEB, q, "जी सर, गूगल पर $q सर्च कर रही हूँ।")
        }
        val hi = Regex("^(?:google|गूगल)\\s+(?:par|pe|पर)\\s+(.+?)\\s*(?:search|सर्च)\\s*(?:karo|करो)?$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (hi != null) {
            val q = hi.groupValues[1].trim()
            if (q.isNotEmpty()) return buildAction(ActionType.SEARCH_WEB, q, "जी सर, गूगल पर $q सर्च कर रही हूँ।")
        }
        if (containsAny(lower, "search karo", "सर्च करो")) {
            val q = lower.replace("search karo", "").replace("सर्च करो", "").trim()
            if (q.isNotEmpty()) return buildAction(ActionType.SEARCH_WEB, q, "जी सर, गूगल पर $q सर्च कर रही हूँ।")
        }
        return null
    }

    private val NON_APP_NOUNS = setOf(
        "video", "photo", "link", "page", "first", "second", "third",
        "pehla", "doosra", "dusra", "this", "that", "ye", "yeh",
        "chat", "reel", "post", "comment", "profile", "menu", "tab",
        "option", "button", "notification"
    )

    private fun isNonAppTarget(cleanedLower: String): Boolean {
        val tokens = cleanedLower.split(' ').filter { it.isNotBlank() }
        return tokens.any { it in NON_APP_NOUNS }
    }

    private fun parseOpenApp(raw: String, lower: String): AssistantAction? {
        val enOpen = Regex("^(?:open|launch|start)\\s+(.+)$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (enOpen != null) {
            val appRaw = enOpen.groupValues[1].trim()
            val cleaned = AppMatcher.translateDevanagariAppName(appRaw)
                .replace(Regex("\\b(app|please|jarvis|karo|now)\\b", RegexOption.IGNORE_CASE), "")
                .trim()
            if (cleaned.isNotEmpty() && cleaned.split(' ').size <= 3 && !isNonAppTarget(cleaned.lowercase())) {
                return buildAction(ActionType.OPEN_APP, cleaned, "जी सर, $cleaned खोल रही हूँ।")
            }
        }

        val hiOpen = Regex("^(.+?)\\s+(?:kholo|khol|chalu karo|open karo|खोलो|खोल|चालू करो|ओपन करो)$", RegexOption.IGNORE_CASE)
            .find(lower)
        if (hiOpen != null) {
            val appRaw = hiOpen.groupValues[1].trim()
            val cleaned = AppMatcher.translateDevanagariAppName(appRaw)
                .replace(Regex("\\b(app|को|ऐप|एप्प|please)\\b", RegexOption.IGNORE_CASE), "")
                .trim()
            if (cleaned.isNotEmpty() && cleaned.split(' ').size <= 3 && !isNonAppTarget(cleaned.lowercase())) {
                return buildAction(ActionType.OPEN_APP, cleaned, "जी सर, $cleaned खोल रही हूँ।")
            }
        }
        return null
    }

    private fun parseReminder(raw: String, lower: String): AssistantAction? {
        val triggersReminder = containsAny(
            lower,
            "reminder", "reminders", "रिमाइंडर", "remind me", "yaad dilana", "yaad dila", "याद दिला"
        )
        if (!triggersReminder) return null
        val parsed = ReminderParser.parseVoiceOrTarget(raw) ?: return null
        val target = parsed.toStructuredTarget()
        val reply = when (parsed.intentKind) {
            ReminderIntentKind.LIST -> "जी सर, आपके रिमाइंडर दिखा रही हूँ।"
            ReminderIntentKind.DELETE_ALL -> "जी सर, सभी रिमाइंडर हटा रही हूँ।"
            ReminderIntentKind.DELETE_LAST -> "जी सर, आखिरी रिमाइंडर हटा रही हूँ।"
            ReminderIntentKind.DELETE_QUERY -> "जी सर, '${parsed.matchQuery}' वाला रिमाइंडर हटा रही हूँ।"
            ReminderIntentKind.COMPLETE_QUERY -> "जी सर, '${parsed.matchQuery}' वाला रिमाइंडर पूरा मार्क कर रही हूँ।"
            ReminderIntentKind.SET -> "जी सर, ${parsed.title} का रिमाइंडर सेट कर रही हूँ।"
        }
        return buildAction(ActionType.SET_REMINDER, target, reply)
    }

    private fun parseScanner(lower: String): AssistantAction? {
        if (containsAny(
                lower,
                "screenshot", "screen shot", "स्क्रीनशॉट", "screen cast", "screencast",
                "स्क्रीन कास्ट", "screen record", "स्क्रीन रिकॉर्ड", "screen par", "screen scan",
                "स्क्रीन पर", "स्क्रीन स्कैन", "this screen", "is screen"
            )
        ) {
            return null
        }
        val triggersScan = containsAny(
            lower,
            "document scan", "doc scan", "scan document", "scan doc", "scanner kholo",
            "open scanner", "apple scanner", "camera scan", "kuch scan", "scan karke search",
            "scan karke batao", "scan and search", "ocr scan", "text scan", "photo scan",
            "visual search", "smart solve", "math scan", "ye scan", "yeh scan", "isko scan",
            "ise scan", "scan karo", "product scan", "dawai scan", "bill scan", "3d scan",
            "3d lidar", "lidar scan", "lidar", "डॉक्यूमेंट स्कैन", "स्कैनर खोलो", "स्कैन करो",
            "इसे स्कैन", "ये स्कैन", "लीडार", "स्कैन करके बताओ"
        )
        if (!triggersScan) return null
        val mode = when {
            containsAny(lower, "lidar", "3d", "लीडार", "spatial", "depth") -> "lidar"
            containsAny(lower, "solve", "math", "question", "सॉल्व", "गणित") -> "solve"
            containsAny(lower, "ocr", "text", "read text", "टेक्स्ट") -> "ocr"
            containsAny(lower, "document", "doc scan", "bill", "pdf", "डॉक्यूमेंट") -> "document"
            containsAny(lower, "search", "lens", "kya hai", "identify", "सर्च", "लेंस", "kuch scan", "ye scan", "yeh scan", "isko scan", "ise scan", "scan karke", "product", "dawai", "scan karo") -> "lens"
            else -> "document"
        }
        val reply = when (mode) {
            "lidar" -> "जी सर, Apple 3D LiDAR स्कैन शुरू कर रही हूँ।"
            "lens" -> "जी सर, कैमरा स्कैन और सर्च शुरू कर रही हूँ।"
            "ocr" -> "जी सर, टेक्स्ट स्कैनर खोल रही हूँ।"
            "solve" -> "जी सर, स्मार्ट सॉल्व स्कैनर खोल रही हूँ।"
            else -> "जी सर, डॉक्यूमेंट स्कैनर खोल रही हूँ।"
        }
        val isDirectOrbScan = containsAny(
            lower,
            "ye scan", "yeh scan", "isko scan", "ise scan", "scan karke batao",
            "3d scan", "3d lidar", "lidar scan", "lidar",
            "इसे स्कैन", "ये स्कैन", "लीडार", "स्कैन करके बताओ"
        )
        val target = if (isDirectOrbScan) "orb:$mode" else mode
        return buildAction(ActionType.OPEN_SCANNER, target, reply)
    }

    private fun parseSms(raw: String, lower: String): AssistantAction? {
        if (!containsAny(lower, "sms", "text message", "एसएमएस")) return null
        val patterns = listOf(
            Regex("^(?:send\\s+)?(?:an?\\s+)?(?:sms|text\\s+message)\\s+(?:to\\s+)?(.+?)\\s+(?:saying|message|msg|ki|:)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+ko\\s+(?:sms|text\\s+message|एसएमएस)\\s+(?:bhejo|karo|likho|send\\s+karo|भेजो|करो)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+ko\\s+(?:sms|text\\s+message)\\s+(.+)$", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val m = regex.find(raw.trim())
            if (m != null) {
                val recipient = m.groupValues[1].trim()
                val msg = m.groupValues[2].trim()
                if (recipient.isNotEmpty() && msg.isNotEmpty()) {
                    return buildAction(
                        ActionType.SEND_SMS,
                        "$recipient|$msg",
                        "$recipient ko SMS bhejne ke liye confirm karein."
                    )
                }
            }
        }
        val afterSms = Regex("(?:sms|text\\s+message)\\s+(?:saying|likho|:)?\\s*(.+)$", RegexOption.IGNORE_CASE)
            .find(raw.trim())?.groupValues?.get(1)?.trim().orEmpty()
        if (afterSms.isNotEmpty() && !afterSms.equals("kholo", ignoreCase = true) && !afterSms.equals("open", ignoreCase = true)) {
            return buildAction(ActionType.SEND_SMS, "|$afterSms", "SMS ready hai, confirm karein.")
        }
        return null
    }

    private fun containsAny(text: String, vararg tokens: String): Boolean {
        return tokens.any { text.contains(it) }
    }

    private fun buildAction(type: ActionType, target: String, reply: String): AssistantAction {
        val escapedTarget = escapeJson(target)
        val escapedReply = escapeJson(reply)
        val json = """{"action":"${type.wireName}","target":"$escapedTarget","spoken_reply":"$escapedReply","source":"local_fast_path"}"""
        return AssistantAction(
            action = type,
            rawActionName = type.wireName,
            target = target,
            spokenReply = reply,
            rawJson = json
        )
    }

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }
}
