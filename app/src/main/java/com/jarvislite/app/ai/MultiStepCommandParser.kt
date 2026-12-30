package com.jarvislite.app.ai

import com.jarvislite.app.executor.TimerParser
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.PlannedStep
import com.jarvislite.app.voice.VoiceprintEngine

/**
 * Pure Kotlin multi-step Hindi/Hinglish/English command splitter and logical order planner.
 * Handles explicit sequences ("pehle ... phir ..."), reversed clauses ("YouTube kholne se pehle volume kam karo"),
 * and smart inter-step timing delays. Returns null whenever ANY clause is ambiguous so Gemini handles the full sentence.
 */
object MultiStepCommandParser {

    const val MAX_STEPS = 6

    private val APP_LAUNCH_ACTIONS = setOf(
        ActionType.OPEN_APP,
        ActionType.PLAY_YOUTUBE,
        ActionType.SEARCH_WEB,
        ActionType.OPEN_CAMERA,
        ActionType.OPEN_SETTINGS,
        ActionType.NAVIGATE_MAPS,
        ActionType.SET_TIMER,
        ActionType.SET_ALARM
    )

    private val STRONG_CONNECTOR_REGEX = Regex(
        "\\s*(?:;|\\baur\\s+phir\\b|\\baur\\s+fir\\b|\\buske\\s+baad\\b|\\biske\\s+baad\\b|\\band\\s+then\\b|\\bafter\\s+that\\b|\\bphir\\b|\\bfir\\b|\\bthen\\b|और\\s+फिर|उसके\\s+बाद|इसके\\s+बाद|फिर)\\s*",
        RegexOption.IGNORE_CASE
    )

    private val SOFT_CONNECTOR_REGEX = Regex(
        "\\s*(?:,|\\baur\\b|\\band\\b|और)\\s*",
        RegexOption.IGNORE_CASE
    )

    private val SE_PEHLE_REGEX = Regex(
        "^(.+?)\\s+(?:se\\s+pehle|से\\s+पहले)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )

    private val TEXT_PAYLOAD_PREFIX_REGEX = Regex(
        "^(?:note\\s+likho|save\\s+note|add\\s+note|take\\s+note|write\\s+note|make\\s+note|remember|search|google\\s+search|whatsapp|play\\s+|type\\s+|likho\\s+|नोट\\s+लिखो|सर्च)",
        RegexOption.IGNORE_CASE
    )

    private val EXPLICIT_FIRST_REGEX = Regex(
        "(?:\\bsabse\\s+pehle\\b|\\bpehle\\b|\\bfirstly\\b|\\bfirst\\b|सबसे\\s+पहले|पहले)",
        RegexOption.IGNORE_CASE
    )

    private val EXPLICIT_LAST_REGEX = Regex(
        "(?:\\baakhir\\s+me\\b|\\blast\\s+me\\b|\\bbaad\\s+me\\b|\\bbaad\\s+mein\\b|\\bfinally\\b|\\blastly\\b|बाद\\s+में|आखिर\\s+में)",
        RegexOption.IGNORE_CASE
    )

    private val STRIP_ORDER_FILLER_REGEX = Regex(
        "(?:\\bsabse\\s+pehle\\b|\\bpehle\\b|\\bphir\\b|\\bfir\\b|\\buske\\s+baad\\b|\\biske\\s+baad\\b|\\bbaad\\s+mein\\b|\\bbaad\\s+me\\b|\\baakhir\\s+me\\b|\\blast\\s+me\\b|\\bfirstly\\b|\\bfirst\\b|\\bthen\\b|\\bfinally\\b|\\blastly\\b|\\band\\b|\\baur\\b|सबसे\\s+पहले|पहले|फिर|उसके\\s+बाद|बाद\\s+में|आखिर\\s+में|और)",
        RegexOption.IGNORE_CASE
    )

    fun looksMultiStep(rawInput: String): Boolean {
        val cleaned = preprocess(rawInput)
        if (cleaned.isEmpty()) return false
        if (SE_PEHLE_REGEX.containsMatchIn(cleaned)) return true
        if (STRONG_CONNECTOR_REGEX.containsMatchIn(cleaned)) return true
        val softParts = SOFT_CONNECTOR_REGEX.split(cleaned).map { it.trim() }.filter { it.isNotEmpty() }
        if (softParts.size >= 2 && !TEXT_PAYLOAD_PREFIX_REGEX.containsMatchIn(softParts.first())) {
            return true
        }
        return false
    }

    fun parse(rawInput: String): AssistantAction? {
        val cleaned = preprocess(rawInput)
        if (cleaned.isEmpty()) return null

        // 1. Reversed Hindi order: "<B> se pehle <A>" -> execute <A> FIRST, then <B>
        val sePehle = SE_PEHLE_REGEX.find(cleaned)
        if (sePehle != null) {
            val clauseBRaw = sePehle.groupValues[1].trim()
            val clauseARaw = sePehle.groupValues[2].trim()
            if (clauseARaw.isNotEmpty() && clauseBRaw.isNotEmpty()) {
                val actionA = LocalCommandParser.parse(stripOrderFillers(clauseARaw))
                val actionB = LocalCommandParser.parse(normalizeInfinitiveClause(stripOrderFillers(clauseBRaw)))
                if (actionA != null && actionA.action != ActionType.NONE &&
                    actionB != null && actionB.action != ActionType.NONE
                ) {
                    return buildMultiAction(listOf(actionA, actionB))
                }
                return null
            }
        }

        // 2. Strong sequence splits first, then safe soft splits
        val clauses = splitClauses(cleaned)
        if (clauses.size < 2) return null
        if (clauses.size > MAX_STEPS) return null

        data class IndexedParsed(
            val index: Int,
            val priority: Int,
            val action: AssistantAction
        )

        val parsedItems = mutableListOf<IndexedParsed>()
        for ((idx, clause) in clauses.withIndex()) {
            val priority = when {
                EXPLICIT_FIRST_REGEX.containsMatchIn(clause) -> -1
                EXPLICIT_LAST_REGEX.containsMatchIn(clause) -> 1
                else -> 0
            }
            val stripped = stripOrderFillers(clause)
            val parsed = LocalCommandParser.parse(stripped) ?: return null
            if (parsed.action == ActionType.NONE) return null
            parsedItems.add(IndexedParsed(idx, priority, parsed))
        }

        if (parsedItems.size < 2) return null

        // Stable sort honors explicit "pehle" (-1), normal (0), and "baad me" (+1) order.
        val ordered = parsedItems.sortedWith(
            compareBy<IndexedParsed> { it.priority }.thenBy { it.index }
        ).map { it.action }

        return buildMultiAction(ordered)
    }

    fun computeDelayAfterMs(current: ActionType, next: ActionType?): Long {
        if (next == null) return 0L
        if (current in APP_LAUNCH_ACTIONS &&
            next in setOf(ActionType.SCREEN_ACTION, ActionType.TAKE_SCREENSHOT, ActionType.SCREEN_RECORD)
        ) {
            return 2200L
        }
        return when (current) {
            in APP_LAUNCH_ACTIONS -> 1200L
            ActionType.TAKE_SCREENSHOT -> 1100L
            ActionType.SCREEN_ACTION -> 900L
            else -> 550L
        }
    }

    private fun preprocess(rawInput: String): String {
        val norm = TimerParser.normalizeDevanagariText(rawInput.trim())
        val afterWake = if (VoiceprintEngine.containsWakeWord(norm)) {
            val extracted = VoiceprintEngine.extractCommandAfterWakeWord(norm)
            if (extracted.isNotEmpty()) extracted else norm
        } else {
            norm
        }
        return afterWake.trim()
    }

    private fun splitClauses(input: String): List<String> {
        val strongParts = STRONG_CONNECTOR_REGEX.split(input)
            .map { it.trim().trimEnd('.', '।', '!', '?') }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<String>()
        for (part in strongParts) {
            if (TEXT_PAYLOAD_PREFIX_REGEX.containsMatchIn(part)) {
                result.add(part)
                continue
            }
            val subParts = SOFT_CONNECTOR_REGEX.split(part)
                .map { it.trim().trimEnd('.', '।', '!', '?') }
                .filter { it.isNotEmpty() }
            if (subParts.size >= 2 && subParts.none { it.length < 3 }) {
                result.addAll(subParts)
            } else {
                result.add(part)
            }
        }
        return result
    }

    private fun stripOrderFillers(clause: String): String {
        return clause
            .replace(STRIP_ORDER_FILLER_REGEX, " ")
            .replace(Regex("\\b(?:kholna|khol\\s+dena)\\b", RegexOption.IGNORE_CASE), "kholo")
            .replace(Regex("\\b(?:karna|kar\\s+dena)\\b", RegexOption.IGNORE_CASE), "karo")
            .replace(Regex("\\b(?:lagana|laga\\s+dena)\\b", RegexOption.IGNORE_CASE), "lagao")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimStart(',', ':', '-')
            .trim()
    }

    private fun normalizeInfinitiveClause(clause: String): String {
        return clause
            .replace(Regex("\\bkholne\\b", RegexOption.IGNORE_CASE), "kholo")
            .replace(Regex("\\bchalane\\b", RegexOption.IGNORE_CASE), "chalao")
            .replace(Regex("\\blene\\b", RegexOption.IGNORE_CASE), "lo")
            .replace(Regex("\\bkarne\\b", RegexOption.IGNORE_CASE), "karo")
            .replace(Regex("\\blagane\\b", RegexOption.IGNORE_CASE), "lagao")
            .replace(Regex("खोलने"), "खोलो")
            .replace(Regex("चलाने"), "चलाओ")
            .replace(Regex("लेने"), "लो")
            .replace(Regex("करने"), "करो")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun buildMultiAction(actions: List<AssistantAction>): AssistantAction {
        val planned = actions.mapIndexed { idx, act ->
            val nextType = actions.getOrNull(idx + 1)?.action
            PlannedStep(
                action = act.action,
                rawActionName = act.rawActionName,
                target = act.target,
                spokenReply = ShortReplyFormatter.formatFinalActionReply(act.action, act.target, act.spokenReply),
                isSensitiveScreenTarget = act.isSensitiveScreenTarget,
                delayAfterMs = computeDelayAfterMs(act.action, nextType)
            )
        }
        val summary = ShortReplyFormatter.formatMultiStepSummary(planned, planned.size)
        val stepsJson = planned.joinToString(",") { s ->
            val t = s.target.replace("\\", "\\\\").replace("\"", "\\\"")
            """{"action":"${s.rawActionName}","target":"$t","delay_ms":${s.delayAfterMs}}"""
        }
        val first = planned.first()
        val rawJson = """{"source":"local_multi_step","action":"${first.rawActionName}","target":"${first.target.replace("\\", "\\\\").replace("\"", "\\\"")}","steps":[$stepsJson],"spoken_reply":"${summary.replace("\"", "\\\"")}"}"""
        return AssistantAction(
            action = first.action,
            rawActionName = first.rawActionName,
            target = first.target,
            spokenReply = summary,
            rawJson = rawJson,
            steps = planned
        )
    }
}
