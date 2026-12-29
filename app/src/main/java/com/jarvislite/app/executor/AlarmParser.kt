package com.jarvislite.app.executor

data class ParsedAlarm(
    val hour24: Int,
    val minute: Int,
    val label: String
) {
    fun formatted24h(): String = "%02d:%02d".format(hour24, minute)
}

/**
 * Pure Kotlin alarm time parser supporting 24h, AM/PM, Hinglish, and Hindi Devanagari inputs.
 * Examples: "07:00", "07:30|Gym", "7:30 am", "9 pm", "subah 6 baje", "shaam 5:30", "रात 10 बजे".
 */
object AlarmParser {

    private val TIME_REGEX = Regex(
        "(?:(subah|morning|dopahar|afternoon|shaam|sham|evening|raat|night)\\s*)?" +
            "(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.|baje)?"
    )

    fun parse(rawTarget: String): ParsedAlarm? {
        val trimmed = rawTarget.trim()
        if (trimmed.isEmpty()) return null

        val parts = trimmed.split("|", limit = 2)
        val timeText = normalizeHindiTime(parts[0]).lowercase()
        val label = parts.getOrNull(1)?.trim().orEmpty()

        val match = TIME_REGEX.find(timeText) ?: return null
        val periodWord = match.groupValues[1]
        val rawHour = match.groupValues[2].toIntOrNull() ?: return null
        val minute = match.groupValues[3].toIntOrNull() ?: 0
        val meridiem = match.groupValues[4].replace(".", "")

        if (rawHour !in 0..23 || minute !in 0..59) return null

        val isPmHint = meridiem == "pm" ||
            periodWord in setOf("dopahar", "afternoon", "shaam", "sham", "evening", "raat", "night")
        val isAmHint = meridiem == "am" || periodWord in setOf("subah", "morning")

        val hour24 = when {
            isPmHint && rawHour in 1..11 -> rawHour + 12
            isAmHint && rawHour == 12 -> 0
            else -> rawHour
        }

        if (hour24 !in 0..23) return null
        return ParsedAlarm(hour24 = hour24, minute = minute, label = label)
    }

    private fun normalizeHindiTime(raw: String): String {
        val digitsConverted = buildString(raw.length) {
            for (ch in raw) {
                if (ch in '०'..'९') {
                    append(('0'.code + (ch.code - '०'.code)).toChar())
                } else {
                    append(ch)
                }
            }
        }
        return digitsConverted
            .replace("सुबह", " subah ")
            .replace("दोपहर", " dopahar ")
            .replace("शाम", " shaam ")
            .replace("रात", " raat ")
            .replace("बजे", " baje ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
