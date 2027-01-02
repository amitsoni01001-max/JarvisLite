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

    const val MAX_STEPS = 12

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
        "\\s*(?:;|\\baur\\s+phir\\b|\\baur\\s+fir\\b|\\baur\\s+uske\\s+baad\\b|\\baur\\s+uske\\s+bad\\b|\\bphir\\s+uske\\s+baad\\b|\\bfir\\s+uske\\s+baad\\b|\\buske\\s+baad\\b|\\buske\\s+bad\\b|\\biske\\s+baad\\b|\\biske\\s+bad\\b|\\bsaath\\s+hi\\b|\\bsaath\\s+me\\b|\\bsaath\\s+mein\\b|\\band\\s+then\\b|\\bafter\\s+that\\b|\\band\\s+also\\b|\\bphir\\b|\\bfir\\b|\\bthen\\b|\\bnext\\b|\\balso\\b|और\\s+फिर|और\\s+उसके\\s+बाद|उसके\\s+बाद|इसके\\s+बाद|साथ\\s+ही|फिर)\\s*",
        RegexOption.IGNORE_CASE
    )

    private val SOFT_CONNECTOR_REGEX = Regex(
        "\\s*(?:,|\\baur\\b|\\band\\b|और)\\s*",
        RegexOption.IGNORE_CASE
    )

    private val NUMBERED_STEP_MARKER_REGEX = Regex(
        "(?:^|\\s+)(?:step\\s+)?\\d+[.)]\\s+",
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

    private val TYPING_CLAUSE_END_REGEX = Regex(
        "(?:type\\s+karo|type\\s+kardo|type\\s+kar|likho|likh\\s+do|टाइप\\s+करो|लिखो|लिख\\s+दो)$",
        RegexOption.IGNORE_CASE
    )

    private val SUBMIT_TAIL_CLAUSE_REGEX = Regex(
        "^(?:search|send|enter|submit|भेजो|सर्च)(?:\\s+(?:karo|करो))?$",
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
        "(?:\\bsabse\\s+pehle\\b|\\bpehle\\b|\\bphir\\b|\\bfir\\b|\\buske\\s+baad\\b|\\buske\\s+bad\\b|\\biske\\s+baad\\b|\\biske\\s+bad\\b|\\bsaath\\s+hi\\b|\\bsaath\\s+me\\b|\\bsaath\\s+mein\\b|\\bbaad\\s+mein\\b|\\bbaad\\s+me\\b|\\baakhir\\s+me\\b|\\blast\\s+me\\b|\\bfirstly\\b|\\bfirst\\b|\\bthen\\b|\\bfinally\\b|\\blastly\\b|\\bnext\\b|\\balso\\b|सबसे\\s+पहले|पहले|फिर|उसके\\s+बाद|इसके\\s+बाद|साथ\\s+ही|बाद\\s+में|आखिर\\s+में)",
        RegexOption.IGNORE_CASE
    )

    private val PARTICIPLE_CHAIN_REGEX = Regex(
        "(?:\\b(?:khol\\s*kar|kholke|khol\\s+ke|ja\\s*kar|jake|ja\\s+ke|kar\\s*ke|karne\\s+ke\\s+baad|dekh\\s*kar|padh\\s*kar|likh\\s*kar|daba\\s*kar)\\b|खोलकर|खोल\\s+कर|जाकर|जा\\s+कर|करके|करने\\s+के\\s+बाद|देखकर|पढ़कर|लिखकर|दबाकर)",
        RegexOption.IGNORE_CASE
    )

    private val KHOL_KAR_SPLIT_REGEX = Regex(
        "^(.+?)\\s+(?:khol\\s*kar|kholke|khol\\s+ke|खोलकर|खोल\\s+कर)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )

    fun looksMultiStep(rawInput: String): Boolean {
        val cleaned = preprocess(rawInput)
        if (cleaned.isEmpty()) return false
        if (SE_PEHLE_REGEX.containsMatchIn(cleaned)) return true
        if (PARTICIPLE_CHAIN_REGEX.containsMatchIn(cleaned)) return true
        if (NUMBERED_STEP_MARKER_REGEX.findAll(cleaned).count() >= 2) return true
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

        // 1. Reversed Hindi order: "<B> se pehle <A>" -> execute ALL steps in <A> FIRST, then ALL in <B>
        val sePehle = SE_PEHLE_REGEX.find(cleaned)
        if (sePehle != null) {
            val clauseBRaw = sePehle.groupValues[1].trim()
            val clauseARaw = sePehle.groupValues[2].trim()
            if (clauseARaw.isNotEmpty() && clauseBRaw.isNotEmpty()) {
                val actionsA = parseClauseSequence(clauseARaw, normalizeInfinitive = false)
                val actionsB = parseClauseSequence(clauseBRaw, normalizeInfinitive = true)
                if (!actionsA.isNullOrEmpty() && !actionsB.isNullOrEmpty()) {
                    val combined = actionsA + actionsB
                    if (combined.size in 2..MAX_STEPS) {
                        return buildMultiAction(combined)
                    }
                }
                return null
            }
        }

        // 2. Numbered list ("1. ... 2. ... 3. ...") or connector splits
        val clauses = splitClauses(cleaned)
        if (clauses.size < 2 || clauses.size > MAX_STEPS) return null

        val ordered = parseClausesToOrderedActions(clauses, normalizeInfinitive = false) ?: return null
        if (ordered.size < 2) return null
        return buildMultiAction(ordered)
    }

    fun computeDelayAfterMs(current: ActionType, next: ActionType?): Long {
        if (next == null) return 0L
        if (current in APP_LAUNCH_ACTIONS &&
            next in setOf(ActionType.SCREEN_ACTION, ActionType.TAKE_SCREENSHOT, ActionType.SCREEN_RECORD)
        ) {
            return 2400L
        }
        return when (current) {
            in APP_LAUNCH_ACTIONS -> 1250L
            ActionType.TAKE_SCREENSHOT -> 1100L
            ActionType.SCREEN_ACTION -> 900L
            else -> 550L
        }
    }

    private fun parseClauseSequence(input: String, normalizeInfinitive: Boolean): List<AssistantAction>? {
        val clauses = splitClauses(input).ifEmpty { listOf(input.trim()) }
        if (clauses.isEmpty() || clauses.size > MAX_STEPS) return null
        return parseClausesToOrderedActions(clauses, normalizeInfinitive)
    }

    private fun parseClausesToOrderedActions(
        clauses: List<String>,
        normalizeInfinitive: Boolean
    ): List<AssistantAction>? {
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
            val cleanedClause = if (normalizeInfinitive) {
                normalizeInfinitiveClause(stripOrderFillers(clause))
            } else {
                stripOrderFillers(clause)
            }
            val parsed = LocalCommandParser.parse(cleanedClause) ?: return null
            if (parsed.action == ActionType.NONE) return null
            parsedItems.add(IndexedParsed(idx, priority, parsed))
        }

        // Stable sort honors explicit "pehle" (-1), normal (0), and "baad me" (+1) order.
        return parsedItems.sortedWith(
            compareBy<IndexedParsed> { it.priority }.thenBy { it.index }
        ).map { it.action }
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
        val numberedParts = if (NUMBERED_STEP_MARKER_REGEX.findAll(input).count() >= 2) {
            NUMBERED_STEP_MARKER_REGEX.split(input)
                .map { it.trim().trimEnd('.', ',', '।', '!', '?') }
                .filter { it.isNotEmpty() }
        } else {
            emptyList()
        }

        val strongParts = if (numberedParts.size >= 2) {
            numberedParts
        } else {
            STRONG_CONNECTOR_REGEX.split(input)
                .map { it.trim().trimEnd('.', ',', '।', '!', '?') }
                .filter { it.isNotEmpty() }
        }

        val expanded = mutableListOf<String>()
        for (part in strongParts) {
            if (TEXT_PAYLOAD_PREFIX_REGEX.containsMatchIn(part)) {
                expanded.add(part)
                continue
            }
            val subParts = SOFT_CONNECTOR_REGEX.split(part)
                .map { it.trim().trimEnd('.', ',', '।', '!', '?') }
                .filter { it.isNotEmpty() }
            if (subParts.size >= 2 && subParts.none { it.length < 3 }) {
                expanded.addAll(subParts)
            } else {
                val participleMatch = KHOL_KAR_SPLIT_REGEX.find(part)
                if (participleMatch != null) {
                    val left = participleMatch.groupValues[1].trim()
                    val right = participleMatch.groupValues[2].trim()
                    val leftCmd = "$left kholo"
                    if (left.length >= 2 && right.length >= 3 &&
                        LocalCommandParser.parse(leftCmd) != null &&
                        LocalCommandParser.parse(right) != null
                    ) {
                        expanded.add(leftCmd)
                        expanded.add(right)
                        continue
                    }
                }
                expanded.add(part)
            }
        }

        // Merge typing-submit tails like ["Search me Arijit likho", "search karo"] -> ["Search me Arijit likho aur search karo"]
        val merged = mutableListOf<String>()
        var i = 0
        while (i < expanded.size) {
            val current = expanded[i]
            val next = expanded.getOrNull(i + 1)
            if (next != null &&
                TYPING_CLAUSE_END_REGEX.containsMatchIn(current) &&
                SUBMIT_TAIL_CLAUSE_REGEX.matches(next)
            ) {
                merged.add("$current aur $next")
                i += 2
            } else {
                merged.add(current)
                i += 1
            }
        }
        return merged
    }

    private fun stripOrderFillers(clause: String): String {
        return clause
            .replace(STRIP_ORDER_FILLER_REGEX, " ")
            .replace(Regex("^(?:aur|and|और)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+(?:aur|and|और)$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(?:kholna|khol\\s+dena)\\b", RegexOption.IGNORE_CASE), "kholo")
            .replace(Regex("\\b(?:karna|kar\\s+dena)\\b", RegexOption.IGNORE_CASE), "karo")
            .replace(Regex("\\b(?:lagana|laga\\s+dena)\\b", RegexOption.IGNORE_CASE), "lagao")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimStart(',', ':', '-')
            .trimEnd(',', ':', '-')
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
