package com.jarvislite.app.model

import com.jarvislite.app.ai.ShortReplyFormatter

/**
 * Controls how verbose J.A.R.V.I.S. replies are during conversation vs. quick commands.
 */
enum class ChatReplyMode(
    val wireName: String,
    val label: String,
    val shortTag: String
) {
    AUTO("auto", "Auto (Gemini)", "Auto"),
    SHORT("short", "Short Replies", "Short"),
    DETAILED("detailed", "Long Chat", "Long");

    companion object {
        fun fromWireName(raw: String?): ChatReplyMode {
            val key = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.wireName == key } ?: AUTO
        }
    }
}

/**
 * Pure-Kotlin helper supporting full Gemini-style long conversations alongside
 * crisp short device-task confirmations and chunked TTS playback.
 */
object ConversationReplyHelper {

    const val MAX_LONG_REPLY_CHARS = 6000

    private val LONG_PROMPT_MARKERS = listOf(
        "explain", "samjhao", "samjha", "detail", "details", "detailed",
        "story", "kahani", "code", "program", "script", "plan", "roadmap",
        "compare", "difference", "fark", "guide", "tutorial", "write",
        "likho", "essay", "article", "email", "letter", "why ", "kyu ",
        "kyun ", "kaise", "kya hota", "how does", "how to", "tips",
        "ideas", "discuss", "baat karo", "bat karo", "batao pura",
        "poora batao", "vistäar", "vistaar", "step by step guide",
        "समझाओ", "डिटेल", "विस्तार", "कहानी", "प्लान", "कैसे", "क्या होता", "क्यों"
    )

    private val EXISTING_HONORIFICS = listOf(
        "boss", "sir", "mr. amit", "mr amit", "बॉस", "सर", "मिस्टर अमित"
    )

    fun looksLikeLongConversationPrompt(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        val lower = clean.lowercase()
        if (lower.startsWith("note likho") || lower.startsWith("note:")) return false
        if (LONG_PROMPT_MARKERS.any { lower.contains(it) }) return true
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        return words.size >= 10 && clean.contains('?')
    }

    fun shouldPreserveFullReply(actionType: ActionType, replyMode: ChatReplyMode): Boolean {
        return actionType == ActionType.NONE && replyMode != ChatReplyMode.SHORT
    }

    fun formatConversationalReply(
        rawReply: String,
        preferredAddress: String?,
        replyMode: ChatReplyMode
    ): String {
        val normalized = rawReply
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        if (normalized.isEmpty()) return ""

        if (replyMode == ChatReplyMode.SHORT) {
            val shortText = ShortReplyFormatter.compress(
                normalized,
                maxWords = 28,
                maxChars = 190,
                maxSentences = 2
            )
            return ShortReplyFormatter.applyNaturalAddress(shortText, preferredAddress)
        }

        val capped = if (normalized.length > MAX_LONG_REPLY_CHARS) {
            normalized.take(MAX_LONG_REPLY_CHARS - 1).trimEnd() + "…"
        } else {
            normalized
        }
        val addr = preferredAddress?.trim().orEmpty()
        if (addr.isEmpty()) return capped
        val lower = capped.lowercase()
        val alreadyAddressed = EXISTING_HONORIFICS.any { lower.contains(it) } ||
            lower.contains(addr.lowercase())
        return if (alreadyAddressed) capped else ShortReplyFormatter.applyNaturalAddress(capped, addr)
    }

    /**
     * Splits long multi-paragraph replies into <= [maxChunkChars] TTS-safe sentence chunks
     * so Android TextToSpeech speaks the entire response seamlessly without hitting API limits.
     */
    fun splitForTtsChunks(text: String, maxChunkChars: Int = 520): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        val limit = maxChunkChars.coerceAtLeast(80)
        if (clean.length <= limit) return listOf(clean)

        val paragraphs = clean.split(Regex("\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val atomicUnits = mutableListOf<String>()
        for (para in paragraphs) {
            val sentences = para.split(Regex("(?<=[.!?।])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            for (sentence in sentences) {
                if (sentence.length <= limit) {
                    atomicUnits.add(sentence)
                } else {
                    atomicUnits.addAll(hardWrapByWords(sentence, limit))
                }
            }
        }

        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (unit in atomicUnits) {
            if (current.isEmpty()) {
                current.append(unit)
            } else if (current.length + 1 + unit.length <= limit) {
                current.append(' ').append(unit)
            } else {
                chunks.add(current.toString().trim())
                current.setLength(0)
                current.append(unit)
            }
        }
        if (current.isNotEmpty()) {
            chunks.add(current.toString().trim())
        }
        return chunks
    }

    private fun hardWrapByWords(sentence: String, limit: Int): List<String> {
        val words = sentence.split(Regex("\\s+")).filter { it.isNotBlank() }
        val result = mutableListOf<String>()
        val buf = StringBuilder()
        for (word in words) {
            if (word.length > limit) {
                if (buf.isNotEmpty()) {
                    result.add(buf.toString().trim())
                    buf.setLength(0)
                }
                var start = 0
                while (start < word.length) {
                    val end = (start + limit).coerceAtMost(word.length)
                    result.add(word.substring(start, end))
                    start = end
                }
            } else if (buf.isEmpty()) {
                buf.append(word)
            } else if (buf.length + 1 + word.length <= limit) {
                buf.append(' ').append(word)
            } else {
                result.add(buf.toString().trim())
                buf.setLength(0)
                buf.append(word)
            }
        }
        if (buf.isNotEmpty()) {
            result.add(buf.toString().trim())
        }
        return result
    }
}
