package com.jarvislite.app.executor

data class ParsedTimer(
    val seconds: Int,
    val label: String
)

/**
 * Pure Kotlin duration parser supporting English, Hinglish, and Hindi Devanagari timer targets.
 * Examples: "300", "300|Chai", "5m", "1h 30m", "2 min 30 sec", "1 ghanta 15 minute", "५ मिनट".
 */
object TimerParser {

    private const val MAX_SECONDS = 86_400 // 24 hours
    private val UNIT_REGEX = Regex("(\\d+)\\s*(hours?|hrs?|hr|h|ghante|ghanta|minutes?|mins?|min|m|seconds?|secs?|sec|s)")

    fun normalizeDevanagariText(raw: String): String {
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
            .replace("घंटे", " hours ")
            .replace("घंटा", " hour ")
            .replace("मिनट", " minute ")
            .replace("सेकेंड", " second ")
            .replace("सेकंड", " second ")
            .replace("सेकण्ड", " second ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun parse(rawTarget: String): ParsedTimer? {
        val trimmed = rawTarget.trim()
        if (trimmed.isEmpty()) return null

        val parts = trimmed.split("|", limit = 2)
        val durationText = normalizeDevanagariText(parts[0]).lowercase()
        val label = parts.getOrNull(1)?.trim().orEmpty()

        val seconds = parseDurationSeconds(durationText) ?: return null
        if (seconds <= 0) return null

        return ParsedTimer(
            seconds = seconds.coerceAtMost(MAX_SECONDS),
            label = label
        )
    }

    private fun parseDurationSeconds(text: String): Int? {
        if (text.isEmpty()) return null

        text.toLongOrNull()?.let { plain ->
            return if (plain > 0L) plain.coerceAtMost(MAX_SECONDS.toLong()).toInt() else null
        }

        val matches = UNIT_REGEX.findAll(text).toList()
        if (matches.isEmpty()) return null

        var totalSeconds = 0L
        for (match in matches) {
            val value = match.groupValues[1].toLongOrNull() ?: continue
            val unit = match.groupValues[2]
            val multiplier = when {
                unit.startsWith("h") || unit.startsWith("ghant") -> 3600L
                unit.startsWith("m") -> 60L
                else -> 1L
            }
            totalSeconds += value * multiplier
        }

        return if (totalSeconds > 0L) totalSeconds.coerceAtMost(MAX_SECONDS.toLong()).toInt() else null
    }
}
