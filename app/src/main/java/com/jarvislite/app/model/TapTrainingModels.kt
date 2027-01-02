package com.jarvislite.app.model

import com.jarvislite.app.safety.SensitiveAppBlocklist
import com.jarvislite.app.voice.VoiceprintEngine

/**
 * Single recorded screen interaction inside a multi-screen Tap Training Macro.
 * Coordinates [xNorm] and [yNorm] are normalized integers in 0..1000 matching ScreenActionTargetParser.
 */
data class TrainedTapStep(
    val index: Int,
    val packageName: String = "",
    val appLabel: String = "",
    val nodeText: String = "",
    val contentDesc: String = "",
    val viewIdResourceName: String = "",
    val xNorm: Int = 500,
    val yNorm: Int = 500,
    val actionKind: String = "tap",
    val inputText: String = "",
    val delayAfterMs: Long = 1400L
) {
    val displayLabel: String
        get() = when (actionKind.lowercase()) {
            "scroll_down" -> "Scroll ↓"
            "scroll_up" -> "Scroll ↑"
            "swipe_left" -> "Swipe ←"
            "swipe_right" -> "Swipe →"
            "go_back" -> "Back"
            "type_text" -> "Type: ${inputText.take(18)}"
            "long_press" -> "Hold: ${nodeText.ifBlank { contentDesc }.ifBlank { "($xNorm,$yNorm)" }.take(20)}"
            else -> "Tap: ${nodeText.ifBlank { contentDesc }.ifBlank { viewIdResourceName.substringAfterLast('/') }.ifBlank { "($xNorm,$yNorm)" }.take(20)}"
        }
}

/**
 * Saved user-trained 4-5+ screen tap workflow bound to a spoken voice trigger.
 */
data class TrainedTapMacro(
    val id: String,
    val name: String,
    val voiceTrigger: String,
    val aliases: List<String> = emptyList(),
    val startPackageName: String = "",
    val startAppLabel: String = "",
    val steps: List<TrainedTapStep> = emptyList(),
    val enabled: Boolean = true,
    val createdAtMs: Long = 0L,
    val useCount: Int = 0
) {
    val stepChainPreview: String
        get() = buildList {
            if (startAppLabel.isNotBlank()) add("Open $startAppLabel")
            steps.take(5).forEach { add(it.displayLabel) }
            if (steps.size > 5) add("+${steps.size - 5} more")
        }.joinToString(" → ")
}

/**
 * Transient live state while the user is tapping across screens to train a new macro.
 */
data class TapTrainingSessionState(
    val isRecording: Boolean = false,
    val macroName: String = "",
    val voiceTrigger: String = "",
    val startPackageName: String = "",
    val startAppLabel: String = "",
    val recordedSteps: List<TrainedTapStep> = emptyList(),
    val lastStepTimestampMs: Long = 0L,
    val statusMessage: String = ""
)

/**
 * Pure-Kotlin safety, normalization, matching, and execution compiler for Tap Training Macros.
 */
object TapTrainingMatcher {

    const val MAX_MACROS = 30
    const val MAX_STEPS_PER_MACRO = 15

    private val PUNCT_REGEX = Regex("[^\\p{L}\\p{M}\\p{N}\\s]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val FILLER_TAIL_REGEX = Regex(
        "\\s*(?:kar\\s+do|kardo|karo|please|zara|bhai|sir|boss|jarvis|कर\\s+दो|करो|जरा)$",
        RegexOption.IGNORE_CASE
    )
    private val STOP_WORDS = setOf("ka", "ki", "ke", "me", "mein", "par", "se", "to", "the", "a", "an", "my")

    fun isSafeToRecordPackage(pkg: String, ownPackage: String = ""): Boolean {
        val clean = pkg.trim()
        if (clean.isEmpty()) return false
        if (ownPackage.isNotBlank() && clean.equals(ownPackage.trim(), ignoreCase = true)) return false
        return !SensitiveAppBlocklist.isBlockedPackage(clean)
    }

    fun normalizeTrigger(raw: String): String {
        val afterWake = if (VoiceprintEngine.containsWakeWord(raw)) {
            VoiceprintEngine.extractCommandAfterWakeWord(raw).ifBlank { raw }
        } else {
            raw
        }
        var clean = afterWake
            .lowercase()
            .replace(PUNCT_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        repeat(2) {
            clean = clean.replace(FILLER_TAIL_REGEX, "").trim()
        }
        return clean
    }

    fun findBestMacro(command: String, macros: List<TrainedTapMacro>): TrainedTapMacro? {
        val normCmd = normalizeTrigger(command)
        if (normCmd.length < 2) return null
        val cmdTokens = normCmd.split(' ').filter { it.length >= 2 && it !in STOP_WORDS }.toSet()

        var bestMacro: TrainedTapMacro? = null
        var bestScore = 0f

        for (macro in macros) {
            if (!macro.enabled || macro.steps.isEmpty()) continue
            val candidates = buildList {
                add(macro.voiceTrigger)
                addAll(macro.aliases)
            }.map { normalizeTrigger(it) }.filter { it.length >= 2 }

            for (cand in candidates) {
                if (normCmd == cand) {
                    return macro
                }
                if (" $normCmd ".contains(" $cand ") && cand.length >= 4) {
                    val sc = maxOf(0.86f, cand.length.toFloat() / normCmd.length.coerceAtLeast(1))
                    if (sc > bestScore) {
                        bestScore = sc
                        bestMacro = macro
                    }
                    continue
                }
                val candTokens = cand.split(' ').filter { it.length >= 2 && it !in STOP_WORDS }.toSet()
                if (candTokens.isNotEmpty() && cmdTokens.isNotEmpty()) {
                    val overlap = cmdTokens.intersect(candTokens).size.toFloat()
                    val union = cmdTokens.union(candTokens).size.toFloat().coerceAtLeast(1f)
                    val jaccard = overlap / union
                    val candCov = overlap / candTokens.size.toFloat()
                    val score = if (candCov >= 1.0f && jaccard >= 0.55f) maxOf(0.76f, jaccard) else jaccard
                    if (score >= 0.72f && score > bestScore) {
                        bestScore = score
                        bestMacro = macro
                    }
                }
            }
        }
        return bestMacro
    }

    fun encodeStepTarget(step: TrainedTapStep): String {
        return when (step.actionKind.lowercase()) {
            "scroll_down" -> "scroll_down"
            "scroll_up" -> "scroll_up"
            "go_back", "back" -> "go_back"
            "swipe_left" -> "swipe_left"
            "swipe_right" -> "swipe_right"
            "type_text" -> "type_text:${step.inputText.replace("|", " ").trim()}|enter"
            "long_press" -> {
                val label = sanitizePipeField(step.nodeText.ifBlank { step.contentDesc })
                val viewId = sanitizePipeField(step.viewIdResourceName)
                "trained_long_press:${step.xNorm.coerceIn(0, 1000)},${step.yNorm.coerceIn(0, 1000)}|$label|$viewId"
            }
            else -> {
                val label = sanitizePipeField(step.nodeText.ifBlank { step.contentDesc })
                val viewId = sanitizePipeField(step.viewIdResourceName)
                "trained_tap:${step.xNorm.coerceIn(0, 1000)},${step.yNorm.coerceIn(0, 1000)}|$label|$viewId"
            }
        }
    }

    fun toExecutableAssistantAction(macro: TrainedTapMacro, localeTag: String): AssistantAction {
        val isHi = localeTag.startsWith("hi", ignoreCase = true)
        val planned = mutableListOf<PlannedStep>()
        if (macro.startPackageName.isNotBlank() && isSafeToRecordPackage(macro.startPackageName)) {
            val appTitle = macro.startAppLabel.ifBlank { macro.startPackageName.substringAfterLast('.') }
            planned.add(
                PlannedStep(
                    action = ActionType.OPEN_APP,
                    rawActionName = "open_app",
                    target = "pkg:${macro.startPackageName}",
                    spokenReply = "",
                    delayAfterMs = 2400L,
                    title = if (isHi) "$appTitle खोलो" else "Open $appTitle"
                )
            )
        }
        macro.steps.take(MAX_STEPS_PER_MACRO).forEachIndexed { idx, step ->
            val isLast = idx == macro.steps.lastIndex
            planned.add(
                PlannedStep(
                    action = ActionType.SCREEN_ACTION,
                    rawActionName = "screen_action",
                    target = encodeStepTarget(step),
                    spokenReply = "",
                    delayAfterMs = if (isLast) 0L else step.delayAfterMs.coerceIn(500L, 4500L),
                    title = step.displayLabel
                )
            )
        }
        val first = planned.first()
        val spoken = if (isHi) {
            "${macro.name} trained sequence (${planned.size} steps) शुरू कर रही हूँ, सर।"
        } else {
            "Running trained sequence ${macro.name} (${planned.size} steps), Sir."
        }
        val safeTitle = macro.name.replace("\"", "'")
        return AssistantAction(
            action = first.action,
            rawActionName = first.rawActionName,
            target = first.target,
            spokenReply = spoken,
            rawJson = """{"source":"tap_training","task_title":"$safeTitle","steps":${planned.size}}""",
            steps = planned,
            taskTitle = macro.name
        )
    }

    private fun sanitizePipeField(raw: String): String {
        return raw.replace("|", " ").replace("\n", " ").replace("\r", " ").trim().take(80)
    }
}
