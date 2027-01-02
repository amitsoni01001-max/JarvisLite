package com.jarvislite.app.model

/**
 * Pure-Kotlin helper deciding when the Floating Orb should expand into the scrollable
 * Gemini-style Chat Card for long/multi-paragraph conversations and cleaning markdown for display.
 */
object OrbChatDisplayHelper {

    fun shouldShowExpandedOrbChat(
        reply: String,
        isTaskOrAction: Boolean,
        replyMode: ChatReplyMode
    ): Boolean {
        val clean = reply.trim()
        if (clean.isEmpty()) return false
        if (clean.length > 105 || clean.contains('\n')) return true
        if (!isTaskOrAction && clean.length > 78) return true
        if (replyMode == ChatReplyMode.DETAILED && !isTaskOrAction && clean.length > 45) return true
        return false
    }

    fun cleanMarkdownForOrbDisplay(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace("\r\n", "\n")
            .replace(Regex("```[a-zA-Z0-9_]*\\n?"), "")
            .replace("```", "")
            .lines()
            .joinToString("\n") { line ->
                val trimmed = line.trimStart()
                when {
                    trimmed.startsWith("### ") -> trimmed.removePrefix("### ").trim()
                    trimmed.startsWith("## ") -> trimmed.removePrefix("## ").trim()
                    trimmed.startsWith("# ") -> trimmed.removePrefix("# ").trim()
                    trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ").trim()
                    trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ").trim()
                    else -> line
                }
            }
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun buildSpokenDigestForLongReply(
        fullReply: String,
        isDetailedMode: Boolean
    ): String {
        val cleaned = cleanMarkdownForOrbDisplay(fullReply)
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return ""
        val maxWords = if (isDetailedMode) 65 else 46
        val maxChars = if (isDetailedMode) 380 else 280
        val words = cleaned.split(' ')
        if (words.size <= maxWords && cleaned.length <= maxChars) return cleaned
        val shortened = words.take(maxWords).joinToString(" ").take(maxChars).trimEnd(',', ';', ':', '-')
        return "$shortened..."
    }
}
