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
                    "Alarm set kar raha hoon ${parsed.formatted24h()} ka, sir."
                )
            }
        }

        // 9. Media playback controls (before YouTube search)
        parseMediaControl(lower)?.let { return it }

        // 10. YouTube playback / music search
        parseYouTubePlay(input, lower)?.let { return it }

        // 11. WhatsApp message
        parseWhatsApp(input, lower)?.let { return it }

        // 12. Phone call
        parseCall(input, lower)?.let { return it }

        // 13. Google Maps navigation
        parseNavigateMaps(input)?.let { return it }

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
            return buildAction(ActionType.DEVICE_STATUS, "date", "Date check kar raha hoon, sir.")
        }
        if (containsAny(lower, "battery", "बैटरी")) {
            return buildAction(ActionType.DEVICE_STATUS, "battery", "Battery check kar raha hoon.")
        }
        if (containsAny(lower, "time kya", "what time", "what's the time", "samay", "टाइम क्या", "समय क्या", "कितने बजे")) {
            return buildAction(ActionType.DEVICE_STATUS, "time", "Time bata raha hoon.")
        }
        return null
    }

    private fun parseQuickNote(raw: String, lower: String): AssistantAction? {
        if (containsAny(lower, "clear notes", "delete notes", "notes clear", "notes delete", "नोट्स क्लियर", "नोट्स डिलीट")) {
            return buildAction(ActionType.QUICK_NOTE, "clear", "Saare notes clear kar raha hoon, sir.")
        }
        if (containsAny(lower, "read notes", "show notes", "my notes", "mere notes", "notes dikhao", "notes sunao", "notes padho", "मेरे नोट्स", "नोट्स दिखाओ")) {
            return buildAction(ActionType.QUICK_NOTE, "read", "Aapke saved notes check kar raha hoon, sir.")
        }
        val patterns = listOf(
            Regex("^(?:save|add|take|write|make)\\s+(?:a\\s+)?note\\s*(?:that|:)?\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:note\\s+likho|note\\s+karo|note\\s+save\\s+karo|नोट\\s+लिखो|नोट\\s+करो)\\s*:?\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^remember\\s+(?:that\\s+)?(.+)$", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(raw.trim())
            if (match != null) {
                val note = match.groupValues[1].trim()
                if (note.isNotEmpty()) {
                    return buildAction(ActionType.QUICK_NOTE, "add:$note", "Note save kar raha hoon, sir.")
                }
            }
        }
        return null
    }

    private fun parseMediaControl(lower: String): AssistantAction? {
        if (containsAny(lower, "next song", "next track", "next music", "skip song", "agla gaana", "agla song", "अगला गाना")) {
            return buildAction(ActionType.MEDIA_CONTROL, "next", "Next track play kar raha hoon, sir.")
        }
        if (containsAny(lower, "previous song", "previous track", "prev song", "pichla gaana", "pichla song", "पिछला गाना")) {
            return buildAction(ActionType.MEDIA_CONTROL, "previous", "Previous track play kar raha hoon, sir.")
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
                buildAction(ActionType.OPEN_CAMERA, "video", "Video camera khol raha hoon, sir.")
            containsAny(lower, "take photo", "take a photo", "click photo", "photo khicho", "photo lo", "फोटो खींचो", "फोटो लो") ->
                buildAction(ActionType.OPEN_CAMERA, "photo", "Camera khol raha hoon photo ke liye, sir.")
            else -> null
        }
    }

    private fun parseNavigateMaps(raw: String): AssistantAction? {
        val en = Regex("^(?:navigate|directions|route|take me)\\s+(?:to\\s+)?(.+)$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (en != null) {
            val dest = en.groupValues[1].trim()
            if (dest.isNotEmpty()) {
                return buildAction(ActionType.NAVIGATE_MAPS, dest, "$dest ka navigation start kar raha hoon, sir.")
            }
        }
        val hi = Regex("^(.+?)\\s+(?:ka|ke|ki|का|के|की)\\s+(?:rasta|raasta|route|directions|रास्ता).*$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (hi != null) {
            val dest = hi.groupValues[1].trim()
            if (dest.isNotEmpty()) {
                return buildAction(ActionType.NAVIGATE_MAPS, dest, "Maps par $dest ka rasta dikha raha hoon, sir.")
            }
        }
        val mapsPrefix = Regex("^(?:google\\s+)?maps\\s+(?:par|pe|on|पर)\\s+(.+?)(?:\\s+(?:dikhao|search|navigate|दिखाओ))?$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (mapsPrefix != null) {
            val dest = mapsPrefix.groupValues[1].trim()
            if (dest.isNotEmpty()) {
                return buildAction(ActionType.NAVIGATE_MAPS, dest, "Google Maps par $dest khol raha hoon, sir.")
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
            isOn -> buildAction(ActionType.SCREEN_CAST, "on", "Live Screen Cast chalu kar raha hoon, sir.")
            else -> buildAction(ActionType.SCREEN_CAST, "toggle", "Live Screen Cast toggle kar raha hoon, sir.")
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
                "Screen recording band karke save kar raha hoon, sir."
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
                    "Screen recording band karke save kar raha hoon, sir."
                )
                lower.contains("toggle") -> buildAction(
                    ActionType.SCREEN_RECORD,
                    "toggle",
                    "Screen recording toggle kar raha hoon, sir."
                )
                else -> buildAction(
                    ActionType.SCREEN_RECORD,
                    "start",
                    "Screen recording shuru kar raha hoon, sir."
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
            return buildAction(ActionType.TAKE_SCREENSHOT, "", "Screenshot le raha hoon, sir.")
        }
        return null
    }

    private fun parseScreenAction(raw: String, lower: String): AssistantAction? {
        if (containsAny(lower, "scroll down", "neeche scroll", "niche scroll", "नीचे स्क्रॉल")) {
            return buildAction(ActionType.SCREEN_ACTION, "scroll_down", "Neeche scroll kar raha hoon.")
        }
        if (containsAny(lower, "scroll up", "upar scroll", "ऊपर स्क्रॉल")) {
            return buildAction(ActionType.SCREEN_ACTION, "scroll_up", "Upar scroll kar raha hoon.")
        }
        if (containsAny(lower, "swipe left", "left swipe", "baayein swipe", "बाएं स्वाइप")) {
            return buildAction(ActionType.SCREEN_ACTION, "swipe_left", "Left swipe kar raha hoon, sir.")
        }
        if (containsAny(lower, "swipe right", "right swipe", "daayein swipe", "दाएं स्वाइप")) {
            return buildAction(ActionType.SCREEN_ACTION, "swipe_right", "Right swipe kar raha hoon, sir.")
        }
        if (lower in setOf("go back", "back", "back jao", "piche jao", "पीछे जाओ", "वापस जाओ")) {
            return buildAction(ActionType.SCREEN_ACTION, "go_back", "Back ja raha hoon.")
        }
        if (lower in setOf("go home", "home", "home jao", "home screen", "होम जाओ", "होम स्क्रीन")) {
            return buildAction(ActionType.SCREEN_ACTION, "go_home", "Home screen par ja raha hoon.")
        }
        if (lower in setOf("recents", "recent apps", "recents kholo", "recent apps kholo", "रीसेंट ऐप्स")) {
            return buildAction(ActionType.SCREEN_ACTION, "open_recents", "Recent apps khol raha hoon, sir.")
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
            return buildAction(ActionType.SCREEN_ACTION, "open_notifications", "Notifications khol raha hoon, sir.")
        }
        if (lower in setOf("quick settings", "quick settings kholo", "control center", "control center kholo", "क्विक सेटिंग्स")) {
            return buildAction(ActionType.SCREEN_ACTION, "open_quick_settings", "Quick settings khol raha hoon, sir.")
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

        val clickPrefix = Regex("^(?:click|tap|press|touch|select)\\s+(?:on\\s+)?(.+)$", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (clickPrefix != null) {
            val rawLabel = clickPrefix.groupValues[1].trim()
            val cleanedLabel = stripTapFiller(rawLabel)
            if (cleanedLabel.isNotEmpty() && !isVagueVisualTarget(rawLabel.lowercase())) {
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
            if (cleanedLabel.isNotEmpty() && !isVagueVisualTarget(rawLabel.lowercase())) {
                return buildAction(ActionType.SCREEN_ACTION, "click_text:$cleanedLabel", "Tapped.")
            }
        }
        return null
    }

    private fun stripTapFiller(rawLabel: String): String {
        val cleaned = rawLabel
            .replace(Regex("\\s+(?:button|icon|wala|wali|बटन|आइकन)$", RegexOption.IGNORE_CASE), "")
            .trim()
        return cleaned.ifEmpty { rawLabel.trim() }
    }

    private fun isVagueVisualTarget(targetLower: String): Boolean {
        return containsAny(
            targetLower,
            "first", "second", "third", "pehla", "doosra", "dusra", "teesra",
            "video", "photo", "image", "icon", "button",
            "red", "blue", "green", "yellow", "black", "white",
            "top", "bottom", "left", "right", "upar", "neeche", "niche",
            "three dots", "ye wala", "yeh wala", "is par", "waha", "screen par"
        )
    }

    private fun parseSettings(lower: String): AssistantAction? {
        return when {
            containsAny(lower, "wifi", "wi-fi", "वाईफाई", "वाई-फाई", "internet setting") &&
                containsAny(lower, "setting", "open", "kholo", "panel", "खोलो", "सेटिंग") ->
                buildAction(ActionType.OPEN_SETTINGS, "wifi", "Wi-Fi settings khol raha hoon.")
            containsAny(lower, "bluetooth", "ब्लूटूथ") &&
                containsAny(lower, "setting", "open", "kholo", "on", "खोलो", "सेटिंग") ->
                buildAction(ActionType.OPEN_SETTINGS, "bluetooth", "Bluetooth settings khol raha hoon.")
            containsAny(lower, "brightness", "ब्राइटनेस", "display setting") ->
                buildAction(ActionType.OPEN_SETTINGS, "display", "Display brightness settings khol raha hoon.")
            containsAny(lower, "battery setting", "battery saver") ->
                buildAction(ActionType.OPEN_SETTINGS, "battery", "Battery settings khol raha hoon.")
            containsAny(lower, "sound setting") ->
                buildAction(ActionType.OPEN_SETTINGS, "sound", "Sound settings khol raha hoon.")
            containsAny(lower, "location setting", "gps setting") ->
                buildAction(ActionType.OPEN_SETTINGS, "location", "Location settings khol raha hoon.")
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
            if (q.isNotEmpty()) return buildAction(ActionType.PLAY_YOUTUBE, q, "YouTube par $q chala raha hoon.")
        }
        val playHi = Regex("(?:youtube|यूट्यूब)\\s+(?:par|pe|पर)\\s+(.+?)\\s*(?:chalao|bajao|play|चलाओ|बजाओ|सर्च|$)", RegexOption.IGNORE_CASE).find(lower)
        if (playHi != null && containsAny(lower, "chalao", "bajao", "play", "चलाओ", "बजाओ", "song", "gaana", "गाना", "video")) {
            val q = playHi.groupValues[1].trim()
            if (q.isNotEmpty()) return buildAction(ActionType.PLAY_YOUTUBE, q, "YouTube par $q chala raha hoon.")
        }
        val gaana = Regex("^(?:play|gaana chalao|song chalao|गाना चलाओ)\\s+(.+)$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (gaana != null && !containsAny(lower, "video", "music")) {
            val q = gaana.groupValues[1].trim()
            val qLower = q.lowercase()
            val genericTargets = setOf("game", "next", "previous", "this", "that", "it", "again", "pause")
            if (q.isNotEmpty() && !lower.startsWith("play store") && qLower !in genericTargets) {
                return buildAction(ActionType.PLAY_YOUTUBE, q, "YouTube par $q chala raha hoon.")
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
            if (q.isNotEmpty()) return buildAction(ActionType.SEARCH_WEB, q, "Google par $q search kar raha hoon.")
        }
        val hi = Regex("^(?:google|गूगल)\\s+(?:par|pe|पर)\\s+(.+?)\\s*(?:search|सर्च)\\s*(?:karo|करो)?$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (hi != null) {
            val q = hi.groupValues[1].trim()
            if (q.isNotEmpty()) return buildAction(ActionType.SEARCH_WEB, q, "Google par $q search kar raha hoon.")
        }
        if (containsAny(lower, "search karo", "सर्च करो")) {
            val q = lower.replace("search karo", "").replace("सर्च करो", "").trim()
            if (q.isNotEmpty()) return buildAction(ActionType.SEARCH_WEB, q, "Google par $q search kar raha hoon.")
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
                return buildAction(ActionType.OPEN_APP, cleaned, "$cleaned khol raha hoon.")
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
                return buildAction(ActionType.OPEN_APP, cleaned, "$cleaned khol raha hoon.")
            }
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
