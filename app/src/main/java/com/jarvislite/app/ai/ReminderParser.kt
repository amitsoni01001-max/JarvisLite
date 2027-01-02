package com.jarvislite.app.ai

import com.jarvislite.app.executor.AlarmParser
import com.jarvislite.app.executor.TimerParser
import com.jarvislite.app.model.ReminderCategory
import com.jarvislite.app.model.ReminderRepeatMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ParsedReminderRequest(
    val title: String,
    val triggerAtMs: Long,
    val repeatMode: ReminderRepeatMode,
    val category: ReminderCategory,
    val customDaysOfWeek: Set<Int> = emptySet(),
    val isListQuery: Boolean = false
) {
    fun toStructuredTarget(): String {
        if (isListQuery) return "list"
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val dt = fmt.format(Date(triggerAtMs))
        val cleanTitle = title.replace("|", " ").trim().ifBlank { "Reminder" }
        return "$dt|$cleanTitle|${repeatMode.id}|${category.id}"
    }
}

/**
 * Pure-Kotlin natural Hindi, Hinglish, and English reminder parser.
 * Supports list queries, structured pipe format from Gemini, relative offsets, and explicit dates/times.
 */
object ReminderParser {

    private val LIST_KEYWORDS = listOf(
        "list",
        "show",
        "mere reminder",
        "my reminder",
        "reminder dikhao",
        "reminders dikhao",
        "reminder list",
        "reminders list",
        "reminder batao",
        "reminders batao",
        "मेरे रिमाइंडर",
        "रिमाइंडर दिखाओ",
        "रिमाइंडर बताओ",
        "रिमाइंडर लिस्ट"
    )

    private val WEEKDAY_ALIASES: List<Pair<List<String>, Int>> = listOf(
        listOf("monday", "mon", "somwar", "somvaar", "सोमवार") to Calendar.MONDAY,
        listOf("tuesday", "tue", "tues", "mangalwar", "mangalvaar", "मंगलवार") to Calendar.TUESDAY,
        listOf("wednesday", "wed", "budhwar", "budhvaar", "बुधवार") to Calendar.WEDNESDAY,
        listOf("thursday", "thu", "thur", "thurs", "guruwar", "guruvaar", "brihaspatiwar", "गुरुवार") to Calendar.THURSDAY,
        listOf("friday", "fri", "shukrawar", "shukravaar", "शुक्रवार") to Calendar.FRIDAY,
        listOf("saturday", "sat", "shaniwar", "shanivaar", "शनिवार") to Calendar.SATURDAY,
        listOf("sunday", "sun", "raviwar", "ravivaar", "itwar", "रविवार") to Calendar.SUNDAY
    )

    fun parseVoiceOrTarget(
        raw: String,
        nowMs: Long = System.currentTimeMillis(),
        defaultCategory: ReminderCategory = ReminderCategory.PERSONAL
    ): ParsedReminderRequest? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val normalized = TimerParser.normalizeDevanagariText(trimmed)
        val lower = normalized.lowercase(Locale.US)

        // 1. List / show reminders query
        if (lower == "list" || lower == "show" || lower == "read" ||
            LIST_KEYWORDS.any { lower.contains(it) } &&
            !Regex("\\b(\\d{1,2})\\s*(?:baje|am|pm|min|minute|ghante|hr|hour|sec)\\b").containsMatchIn(lower)
        ) {
            return ParsedReminderRequest(
                title = "",
                triggerAtMs = nowMs,
                repeatMode = ReminderRepeatMode.ONCE,
                category = defaultCategory,
                isListQuery = true
            )
        }

        // 2. Gemini structured pipe format: "<when>|title[|repeat][|category]"
        if (trimmed.contains("|")) {
            parseStructuredPipe(trimmed, nowMs, defaultCategory)?.let { return it }
        }

        // 3. Natural language repeat & weekday detection
        val (repeatMode, customDays) = detectRepeatAndDays(lower)

        // 4. Relative duration ("10 minute baad...", "in 20 mins...", "2 ghante baad...")
        parseRelativeOffsetMs(lower, nowMs)?.let { triggerMs ->
            val title = cleanReminderTitle(trimmed)
            val category = detectCategory(lower, title, defaultCategory)
            return ParsedReminderRequest(
                title = title,
                triggerAtMs = triggerMs,
                repeatMode = repeatMode,
                category = category,
                customDaysOfWeek = customDays
            )
        }

        // 5. Explicit day/date + clock time ("kal subah 9 baje...", "tomorrow at 8:30 am...")
        parseExplicitDateTimeMs(lower, trimmed, nowMs, repeatMode, customDays)?.let { triggerMs ->
            val title = cleanReminderTitle(trimmed)
            val category = detectCategory(lower, title, defaultCategory)
            return ParsedReminderRequest(
                title = title,
                triggerAtMs = triggerMs,
                repeatMode = repeatMode,
                category = category,
                customDaysOfWeek = customDays
            )
        }

        return null
    }

    private fun parseStructuredPipe(
        raw: String,
        nowMs: Long,
        defaultCategory: ReminderCategory
    ): ParsedReminderRequest? {
        val parts = raw.split("|").map { it.trim() }
        if (parts.size < 2) return null
        val whenPart = parts[0]
        val title = parts[1].ifBlank { "Reminder" }.take(140)
        val repeatExplicit = parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.let { ReminderRepeatMode.fromId(it) }
        val categoryExplicit = parts.getOrNull(3)?.takeIf { it.isNotBlank() }?.let { ReminderCategory.fromId(it) }

        val triggerMs = parseStructuredWhen(whenPart, nowMs) ?: return null
        val lowerTitle = title.lowercase(Locale.US)
        val finalRepeat = repeatExplicit ?: ReminderRepeatMode.ONCE
        val finalCategory = categoryExplicit ?: detectCategory(lowerTitle, title, defaultCategory)
        return ParsedReminderRequest(
            title = title,
            triggerAtMs = triggerMs,
            repeatMode = finalRepeat,
            category = finalCategory
        )
    }

    private fun parseStructuredWhen(whenRaw: String, nowMs: Long): Long? {
        val w = whenRaw.trim()
        if (w.isEmpty()) return null

        // Relative +15m, +2h, +30s
        val relMatch = Regex("^\\+\\s*(\\d+)\\s*(s|sec|secs|second|seconds|m|min|mins|minute|minutes|h|hr|hrs|hour|hours|d|day|days)$", RegexOption.IGNORE_CASE)
            .find(w)
        if (relMatch != null) {
            val amount = relMatch.groupValues[1].toLongOrNull() ?: return null
            if (amount <= 0L) return null
            val unit = relMatch.groupValues[2].lowercase(Locale.US)
            val deltaMs = when {
                unit.startsWith("s") -> amount * 1_000L
                unit.startsWith("m") -> amount * 60_000L
                unit.startsWith("h") -> amount * 3_600_000L
                unit.startsWith("d") -> amount * 86_400_000L
                else -> return null
            }
            return nowMs + deltaMs
        }

        // YYYY-MM-DD HH:mm
        val fullDateMatch = Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})[ T](\\d{1,2}):(\\d{2})$").find(w)
        if (fullDateMatch != null) {
            val year = fullDateMatch.groupValues[1].toIntOrNull() ?: return null
            val month = (fullDateMatch.groupValues[2].toIntOrNull() ?: return null) - 1
            val day = fullDateMatch.groupValues[3].toIntOrNull() ?: return null
            val hour = fullDateMatch.groupValues[4].toIntOrNull() ?: return null
            val min = fullDateMatch.groupValues[5].toIntOrNull() ?: return null
            if (month !in 0..11 || day !in 1..31 || hour !in 0..23 || min !in 0..59) return null
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        // HH:mm (rolls to tomorrow if already passed)
        val hmMatch = Regex("^(\\d{1,2}):(\\d{2})$").find(w)
        if (hmMatch != null) {
            val hour = hmMatch.groupValues[1].toIntOrNull() ?: return null
            val min = hmMatch.groupValues[2].toIntOrNull() ?: return null
            if (hour !in 0..23 || min !in 0..59) return null
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= nowMs + 1_500L) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }

        return null
    }

    private fun parseRelativeOffsetMs(lower: String, nowMs: Long): Long? {
        val pattern = Regex(
            "(?:in\\s+)?(\\d+)\\s*(second|seconds|sec|secs|सेकंड|minute|minutes|min|mins|मिनट|hour|hours|hr|hrs|ghanta|ghante|घंटा|घंटे|day|days|din|दिन)(?:\\s*(?:baad|bad|later|after|from now|बाद))?",
            RegexOption.IGNORE_CASE
        )
        val match = pattern.find(lower) ?: return null
        val matchText = match.value
        val hasRelativeCue = lower.contains("baad") ||
            lower.contains("bad") ||
            lower.contains("बाद") ||
            lower.contains("later") ||
            lower.contains("after") ||
            lower.contains("from now") ||
            Regex("\\bin\\s+\\d+").containsMatchIn(lower)
        if (!hasRelativeCue && !matchText.startsWith("in ")) return null

        val value = match.groupValues[1].toLongOrNull() ?: return null
        if (value <= 0L) return null
        val unit = match.groupValues[2].lowercase(Locale.US)
        val deltaMs = when {
            unit.startsWith("sec") || unit == "सेकंड" -> value * 1_000L
            unit.startsWith("min") || unit == "मिनट" -> value * 60_000L
            unit.startsWith("hour") || unit.startsWith("hr") || unit.startsWith("ghant") || unit == "घंटा" || unit == "घंटे" -> value * 3_600_000L
            unit.startsWith("day") || unit == "din" || unit == "दिन" -> value * 86_400_000L
            else -> return null
        }
        return nowMs + deltaMs
    }

    private fun parseExplicitDateTimeMs(
        lower: String,
        original: String,
        nowMs: Long,
        repeatMode: ReminderRepeatMode,
        customDays: Set<Int>
    ): Long? {
        val parsedAlarm = AlarmParser.parse(original) ?: AlarmParser.parse(lower) ?: return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, parsedAlarm.hour24)
            set(Calendar.MINUTE, parsedAlarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val isParso = lower.contains("parso") || lower.contains("parson") || lower.contains("परसों") || lower.contains("day after tomorrow")
        val isKal = !isParso && (lower.contains("tomorrow") || lower.contains("kal") || lower.contains("कल"))
        val isAaj = lower.contains("today") || lower.contains("aaj") || lower.contains("आज")

        when {
            isParso -> cal.add(Calendar.DAY_OF_YEAR, 2)
            isKal -> cal.add(Calendar.DAY_OF_YEAR, 1)
            isAaj -> {
                if (cal.timeInMillis <= nowMs + 1_500L) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            repeatMode == ReminderRepeatMode.CUSTOM_DAYS && customDays.isNotEmpty() -> {
                for (i in 0 until 8) {
                    if (cal.get(Calendar.DAY_OF_WEEK) in customDays && cal.timeInMillis > nowMs + 1_500L) {
                        break
                    }
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            else -> {
                if (cal.timeInMillis <= nowMs + 1_500L) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
        }
        return cal.timeInMillis
    }

    private fun detectRepeatAndDays(lower: String): Pair<ReminderRepeatMode, Set<Int>> {
        if (lower.contains("har roz") || lower.contains("rozana") || lower.contains("har din") ||
            lower.contains("daily") || lower.contains("every day") || lower.contains("everyday") ||
            lower.contains("हर रोज") || lower.contains("हर रोज़") || lower.contains("रोज़ाना") || lower.contains("रोजाना")
        ) {
            return ReminderRepeatMode.DAILY to emptySet()
        }
        if (lower.contains("every weekday") || lower.contains("weekdays") || lower.contains("mon to fri") ||
            lower.contains("monday to friday") || lower.contains("somwar se shukrawar")
        ) {
            return ReminderRepeatMode.WEEKDAYS to emptySet()
        }
        if (lower.contains("har hafte") || lower.contains("weekly") || lower.contains("every week") ||
            lower.contains("हर हफ्ते")
        ) {
            return ReminderRepeatMode.WEEKLY to emptySet()
        }

        val matchedDays = mutableSetOf<Int>()
        for ((aliases, dayConst) in WEEKDAY_ALIASES) {
            if (aliases.any { alias ->
                    Regex("(?:^|\\s)${Regex.escape(alias)}(?:\\s|,|$)").containsMatchIn(lower)
                }
            ) {
                matchedDays.add(dayConst)
            }
        }
        if (matchedDays.isNotEmpty()) {
            return ReminderRepeatMode.CUSTOM_DAYS to matchedDays
        }
        return ReminderRepeatMode.ONCE to emptySet()
    }

    fun detectCategory(lower: String, title: String, fallback: ReminderCategory): ReminderCategory {
        val hay = "$lower ${title.lowercase(Locale.US)}"
        return when {
            containsAny(hay, "dawai", "dawa", "medicine", "tablet", "pill", "doctor", "hospital", "health", "gym", "workout", "paani", "water", "yoga", "दवाई", "दवा", "डॉक्टर") ->
                ReminderCategory.HEALTH
            containsAny(hay, "urgent", "exam", "deadline", "bill", "flight", "train", "emergency", "tax", "fee", "जरूरी", "ज़्यादा जरूरी") ->
                ReminderCategory.URGENT
            containsAny(hay, "meeting", "office", "client", "report", "standup", "project", "mail", "email", "interview", "presentation", "मीटिंग", "ऑफिस") ->
                ReminderCategory.WORK
            else -> fallback
        }
    }

    private fun cleanReminderTitle(raw: String): String {
        var text = TimerParser.normalizeDevanagariText(raw)
            .replace(Regex("(?i)\\b(?:jarvis|hey\\s+jarvis|hai\\s+jarvis|जार्विस)\\b"), " ")
            // Strip relative time phrase
            .replace(Regex("(?i)\\b(?:in\\s+)?\\d+\\s*(?:second|seconds|sec|secs|minute|minutes|min|mins|hour|hours|hr|hrs|ghanta|ghante|day|days|din)(?:\\s*(?:baad|bad|later|after|from now))?\\b"), " ")
            .replace(Regex("\\d+\\s*(?:सेकंड|मिनट|घंटा|घंटे|दिन)(?:\\s*बाद)?"), " ")
            // Strip explicit day/repeat/time cues
            .replace(Regex("(?i)\\b(?:har\\s+roz|rozana|har\\s+din|daily|every\\s+day|everyday|every\\s+weekday|weekdays|har\\s+hafte|weekly|every\\s+week|parso|parson|day\\s+after\\s+tomorrow|tomorrow|kal|today|aaj|subah|dopahar|shaam|sham|raat|morning|afternoon|evening|night|at|on)\\b"), " ")
            .replace(Regex("(?:हर\\s*रोज़?|रोज़ाना|रोजाना|हर\\s*हफ्ते|परसों|कल|आज|सुबह|दोपहर|शाम|रात)"), " ")
            .replace(Regex("(?i)\\b\\d{1,2}(?::\\d{2})?\\s*(?:am|pm|baje|बजे)\\b"), " ")
            .replace(Regex("\\d{1,2}(?::\\d{2})?\\s*बजे"), " ")
            // Strip reminder boilerplate
            .replace(Regex("(?i)\\b(?:set\\s+(?:a\\s+)?reminder(?:\\s+for|\\s+to)?|remind\\s+me(?:\\s+to|\\s+about|\\s+for)?|create\\s+(?:a\\s+)?reminder(?:\\s+for)?|add\\s+(?:a\\s+)?reminder(?:\\s+for)?|ka\\s+reminder(?:\\s+(?:lagao|laga\\s+do|set\\s+karo|rakhna|banao))?|ki\\s+reminder(?:\\s+(?:lagao|laga\\s+do|set\\s+karo))?|reminder\\s+(?:lagao|laga\\s+do|set\\s+karo|karo|rakhna|banao|for|to)|yaad\\s+dila(?:na|\\s+dena|\\s+do)?|mujh(?:e|ko)|please|plz)\\b"), " ")
            .replace(Regex("(?:का\\s*रिमाइंडर(?:\\s*(?:लगाओ|लगा\\s*दो|सेट\\s*करो|बनाओ))?|रिमाइंडर(?:\\s*(?:लगाओ|लगा\\s*दो|सेट\\s*करो))?|याद\\s*दिला(?:ना|\\s*देना|\\s*दो)?|मुझे)"), " ")
            .replace(Regex("[.,:;!?।]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('-', '–', '—')
            .trim()

        // Drop leading/trailing stray Hindi postpositions
        text = text.replace(Regex("^(?:ka|ki|ke|ko|se|par|pe|for|to|का|की|के|को)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+(?:ka|ki|ke|ko|se|par|pe|for|to|का|की|के|को)$", RegexOption.IGNORE_CASE), "")
            .trim()

        return if (text.isBlank()) "Reminder" else text.replaceFirstChar { it.uppercaseChar() }.take(140)
    }

    private fun containsAny(text: String, vararg words: String): Boolean {
        return words.any { text.contains(it) }
    }
}
