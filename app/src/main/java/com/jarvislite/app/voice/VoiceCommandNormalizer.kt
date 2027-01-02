package com.jarvislite.app.voice

import com.jarvislite.app.model.ChatReplyMode

/**
 * High-priority voice meta-commands intercepted before normal parsing or Gemini round-trips.
 */
sealed class VoiceMetaCommand {
    data object CancelOrStop : VoiceMetaCommand()
    data object RepeatLastCommand : VoiceMetaCommand()
    data class SaveVoiceInstruction(val ruleText: String) : VoiceMetaCommand()
    data class StartTapTraining(val triggerHint: String) : VoiceMetaCommand()
    data class SetReplyDepth(val mode: ChatReplyMode) : VoiceMetaCommand()
    data class AskScreenCommand(val question: String) : VoiceMetaCommand()
}

/**
 * Pure-Kotlin Advanced Voice Command Normalizer & Meta-Command Detector:
 * - Fixes common Hindi/Hinglish ASR phonetic glitches (jarves->jarvis, watsapp->whatsapp, utube->youtube, etc.)
 * - Strips hesitation fillers & adjacent duplicate stutters without touching note/message payloads
 * - Detects instant meta-commands (stop, repeat, save rule by voice, start tap training, reply depth, ask screen)
 */
object VoiceCommandNormalizer {

    private val ASR_REPLACEMENTS: List<Pair<Regex, String>> = listOf(
        Regex("\\b(?:jarves|jarvish|jarvas|jarviz|zarvis|jarwis)\\b", RegexOption.IGNORE_CASE) to "jarvis",
        Regex("\\b(?:watsapp|what's\\s+up|wats\\s+up|whatsup|whatsappp)\\b", RegexOption.IGNORE_CASE) to "whatsapp",
        Regex("\\b(?:utube|you\\s+tube|youtub)\\b", RegexOption.IGNORE_CASE) to "youtube",
        Regex("\\binsta\\s+gram\\b", RegexOption.IGNORE_CASE) to "instagram",
        Regex("\\bscreen\\s+shot\\b", RegexOption.IGNORE_CASE) to "screenshot",
        Regex("\\bscren\\s*cast\\b", RegexOption.IGNORE_CASE) to "screen cast",
        Regex("\\b(?:tarch|torc|torche)\\b", RegexOption.IGNORE_CASE) to "torch",
        Regex("\\b(?:volum|volyume|voluem)\\b", RegexOption.IGNORE_CASE) to "volume",
        Regex("\\b(?:remindar|remindr|riminder)\\b", RegexOption.IGNORE_CASE) to "reminder",
        Regex("\\b(?:calender|calandar)\\b", RegexOption.IGNORE_CASE) to "calendar",
        Regex("\\b(?:brigtness|brightnes)\\b", RegexOption.IGNORE_CASE) to "brightness"
    )

    private val LEADING_FILLERS_REGEX = Regex(
        "^(?:(?:uh|um|umm|haan|han|accha|achha|acha|zara|ek\\s+kaam\\s+karo|suno|bhai|ok|okay|please|hey)\\s+)+",
        RegexOption.IGNORE_CASE
    )
    private val STUTTER_WORD_REGEX = Regex("\\b([\\p{L}]{2,14})\\s+\\1\\b", RegexOption.IGNORE_CASE)
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val PAYLOAD_GUARD_REGEX = Regex(
        "\\b(?:note\\s+likho|save\\s+note|write\\s+note|type\\s+|likho\\s+|message\\s+|sms\\s+|whatsapp\\s+par)\\b",
        RegexOption.IGNORE_CASE
    )

    private val CANCEL_WORDS = setOf(
        "ruko", "stop", "cancel", "band karo", "chup", "chhodo", "stop karo", "cancel karo",
        "command cancel", "ruk jao", "bas karo", "रुको", "बंद करो", "चुप", "छोड़ो"
    )
    private val REPEAT_WORDS = setOf(
        "dobara karo", "dubara karo", "phir se karo", "fir se karo", "repeat", "repeat last",
        "repeat command", "wahi dubara karo", "wahi dobara karo", "again", "दोबारा करो", "फिर से करो"
    )

    private val SAVE_INSTRUCTION_REGEX = Regex(
        "^(?:instruction\\s+save\\s+karo|rule\\s+add\\s+karo|rule\\s+save\\s+karo|naya\\s+rule|yaad\\s+rakhna|hamesha\\s+yaad\\s+rakho|remember\\s+rule|save\\s+instruction)\\s*(?:ki\\s+|that\\s+|:\\s*)?(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val START_TAP_TRAINING_REGEX = Regex(
        "^(?:tap\\s+training\\s+shuru\\s+karo|start\\s+tap\\s+training|tap\\s+training\\s+start|tap\\s+train\\s+karo|tap\\s+sikhana\\s+hai)(?:\\s+(?:for\\s+|ke\\s+liye\\s+)?(.+))?$",
        RegexOption.IGNORE_CASE
    )
    private val ASK_SCREEN_PREFIX_REGEX = Regex(
        "^(?:ask\\s+screen|screen\\s+se\\s+poochho|screen\\s+explain\\s+karo|is\\s+screen\\s+par\\s+kya\\s+likha\\s+hai|screen\\s+par\\s+kya\\s+hai)(?:\\s*[:\\-]?\\s*(.*))?$",
        RegexOption.IGNORE_CASE
    )

    fun normalizeVoiceTranscript(raw: String): String {
        var text = raw.trim()
        if (text.isEmpty()) return ""
        val hasQuotes = text.contains('"') || text.contains('\'')
        val isPayload = hasQuotes || PAYLOAD_GUARD_REGEX.containsMatchIn(text)

        for ((regex, replacement) in ASR_REPLACEMENTS) {
            text = text.replace(regex, replacement)
        }
        text = text.replace(MULTI_SPACE_REGEX, " ").trim()

        if (!isPayload) {
            val stripped = text.replace(LEADING_FILLERS_REGEX, "").trim()
            if (stripped.length >= 2) {
                text = stripped
            }
            // Collapse accidental stutters like "open open youtube" -> "open youtube"
            text = text.replace(STUTTER_WORD_REGEX) { m -> m.groupValues[1] }
        }
        return text.trim()
    }

    fun detectMetaCommand(raw: String): VoiceMetaCommand? {
        val norm = normalizeVoiceTranscript(raw)
        if (norm.isEmpty()) return null
        val afterWake = if (VoiceprintEngine.containsWakeWord(norm)) {
            VoiceprintEngine.extractCommandAfterWakeWord(norm).ifBlank { norm }
        } else {
            norm
        }
        val cleanLower = afterWake
            .lowercase()
            .replace(Regex("[.!,।?]+$"), "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (cleanLower.isEmpty()) return null

        if (cleanLower in CANCEL_WORDS) return VoiceMetaCommand.CancelOrStop
        if (cleanLower in REPEAT_WORDS) return VoiceMetaCommand.RepeatLastCommand

        SAVE_INSTRUCTION_REGEX.find(afterWake)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 4 }?.let {
            return VoiceMetaCommand.SaveVoiceInstruction(it)
        }

        START_TAP_TRAINING_REGEX.find(afterWake)?.let { match ->
            val hint = match.groupValues.getOrNull(1)?.trim().orEmpty()
            return VoiceMetaCommand.StartTapTraining(hint)
        }

        when {
            cleanLower in setOf(
                "detail me baat karo", "detailed mode", "lambi batchit mode",
                "long chat mode", "detail mode on", "lamba jawab mode"
            ) -> return VoiceMetaCommand.SetReplyDepth(ChatReplyMode.DETAILED)

            cleanLower in setOf(
                "short reply mode", "short mode", "chhota jawab mode", "brief mode"
            ) -> return VoiceMetaCommand.SetReplyDepth(ChatReplyMode.SHORT)

            cleanLower in setOf(
                "auto reply mode", "auto mode", "normal reply mode"
            ) -> return VoiceMetaCommand.SetReplyDepth(ChatReplyMode.AUTO)
        }

        ASK_SCREEN_PREFIX_REGEX.find(afterWake)?.let { match ->
            val tail = match.groupValues.getOrNull(1)?.trim().orEmpty()
            val question = if (tail.length >= 3) tail else "Is screen par kya likha hai? Detail me samjhao."
            return VoiceMetaCommand.AskScreenCommand(question)
        }

        return null
    }
}
