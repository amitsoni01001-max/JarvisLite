package com.jarvislite.app.executor

data class ParsedTimer(
    val seconds: Int,
    val label: String
)

/**
 * Pure Kotlin duration parser supporting English and Hindi/Hinglish timer targets.
 * Examples: "300", "300|Chai", "5m", "5 minutes", "1h 30m", "2 min 30 sec", "1 ghanta 15 minute".
 */
object TimerParser {

    private const val MAX_SECONDS = 86_400 // 24 hours
    private val UNIT_REGEX = Regex("(\\d+)\\s*(hours?|hrs?|hr|h|ghante|ghanta|minutes?|mins?|min|m|seconds?|secs?|sec|s)")

    fun parse(rawTarget: String): ParsedTimer? {
        val trimmed = rawTarget.trim()
        if (trimmed.isEmpty()) return null

        val parts = trimmed.split("|", limit = 2)
        val durationText = parts[0].trim().lowercase()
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

        // Plain integer -> seconds (matches system prompt contract).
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
