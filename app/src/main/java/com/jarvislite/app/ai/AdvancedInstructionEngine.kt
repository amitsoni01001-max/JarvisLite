package com.jarvislite.app.ai

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.InstructionCategory
import com.jarvislite.app.voice.VoiceprintEngine

/**
 * Pure-Kotlin compiled representation of a user instruction rule.
 */
data class CompiledInstructionRule(
    val item: CustomInstructionItem,
    val category: InstructionCategory,
    val trigger: String = "",
    val directive: String = "",
    val appDomainKeywords: List<String> = emptyList(),
    val preferredApp: String = "",
    val blockedTarget: String = "",
    val replySuffix: String = "",
    val replyPrefix: String = "",
    val forceConcise: Boolean = false,
    val forceDetailed: Boolean = false,
    val noEmojis: Boolean = false
)

/**
 * Pre-execution deterministic evaluation result from [AdvancedInstructionEngine].
 */
sealed class InstructionMatchResult {
    data class DirectReply(val rule: CustomInstructionItem, val replyText: String) : InstructionMatchResult()
    data class RewriteToCommand(
        val rule: CustomInstructionItem,
        val rewrittenCommand: String,
        val runAsTask: Boolean
    ) : InstructionMatchResult()

    data class BlockCommand(val rule: CustomInstructionItem, val reason: String) : InstructionMatchResult()
    data object NoDirectMatch : InstructionMatchResult()
}

/**
 * Deterministic + AI hybrid Instruction Engine so user rules (Triggers, App Overrides, Guardrails,
 * Reply Styles) actually FIRE reliably before, during, and after every command — online or offline.
 */
object AdvancedInstructionEngine {

    private val PUNCT_CLEAN_REGEX = Regex("[^\\p{L}\\p{M}\\p{N}\\s]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val EMOJI_REGEX = Regex("[\\p{So}\\p{Cn}&&[^\\p{L}\\p{M}\\p{N}\\p{P}\\p{Z}]]|[\\uD83C-\\uDBFF][\\uDC00-\\uDFFF]|\\uFE0F")

    private val JAB_TO_HINDI_REGEX = Regex(
        "^(?:jab\\s+)?(?:main|mai|mein)?\\s*(.+?)\\s+(?:bolu|bolun|kahun|kahu|boloon|say)\\s+(?:to|toh|then)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val JAB_SIMPLE_REGEX = Regex(
        "^jab\\s+(.+?)\\s+(?:to|toh)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val WHEN_I_SAY_REGEX = Regex(
        "^when\\s+(?:i\\s+)?say\\s+(.+?)\\s+(?:then\\s+|,\\s*)?(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val ARROW_RULE_REGEX = Regex("^(.+?)\\s*(?:->|=>|=)\\s*(.+)$")

    private val DOMAIN_FOR_APP_HI_REGEX = Regex(
        "(.+?)\\s+ke\\s+liye\\s+(?:hamesha\\s+)?([\\p{L}0-9._\\- ]{2,26}?)\\s+(?:use|kholo|khol|chalao|open)(?:\\s+karo|\\s+karna)?$",
        RegexOption.IGNORE_CASE
    )
    private val ALWAYS_USE_APP_EN_REGEX = Regex(
        "(?:always\\s+)?use\\s+([\\p{L}0-9._\\- ]{2,26}?)\\s+(?:for|to\\s+play|to\\s+search|to\\s+open)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )

    private val NEVER_OPEN_HI_REGEX = Regex(
        "(?:kabhi\\s+)?([\\p{L}0-9._\\- ]{2,28}?)\\s+mat\\s+(?:kholo|kholna|khol|chalao|chalana|use\\s+karo|open\\s+karo)",
        RegexOption.IGNORE_CASE
    )
    private val NEVER_OPEN_EN_REGEX = Regex(
        "(?:never|don'?t|do\\s+not)\\s+(?:ever\\s+)?(?:open|launch|use|run)\\s+([\\p{L}0-9._\\- ]{2,28})$",
        RegexOption.IGNORE_CASE
    )
    private val BLOCK_KARO_REGEX = Regex(
        "^([\\p{L}0-9._\\- ]{2,28}?)\\s+(?:ko\\s+)?block\\s+(?:karo|rakho|kar\\s+do)$",
        RegexOption.IGNORE_CASE
    )

    private val SUFFIX_HI_REGEX = Regex(
        "(?:har\\s+)?(?:jawab|reply)\\s+ke\\s+(?:end|ant|aakhir|baad)\\s+(?:me|mein)\\s+['\"]?([^'\"]{1,42}?)['\"]?(?:\\s+(?:bolo|lagao|likho|kaho))?$",
        RegexOption.IGNORE_CASE
    )
    private val SUFFIX_EN_REGEX = Regex(
        "(?:always\\s+)?end\\s+(?:every\\s+)?reply\\s+with\\s+['\"]?([^'\"]{1,42})['\"]?$",
        RegexOption.IGNORE_CASE
    )
    private val PREFIX_HI_REGEX = Regex(
        "(?:har\\s+)?(?:jawab|reply)\\s+(?:pehle|start\\s+me|shuru\\s+me|se\\s+pehle)\\s+['\"]?([^'\"]{1,42}?)['\"]?(?:\\s+(?:bolo|lagao|likho|kaho))?$",
        RegexOption.IGNORE_CASE
    )
    private val PREFIX_EN_REGEX = Regex(
        "(?:always\\s+)?start\\s+(?:every\\s+)?reply\\s+with\\s+['\"]?([^'\"]{1,42})['\"]?$",
        RegexOption.IGNORE_CASE
    )

    private val DIRECT_REPLY_PREFIX_REGEX = Regex(
        "^(?:reply|bolo|jawab|say|jawab\\s+do|reply\\s+karo|bol)\\s*[:\\-]?\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )

    private val MUSIC_DOMAIN_WORDS = listOf("music", "gaana", "gana", "song", "songs", "audio", "gaane")
    private val BROWSER_DOMAIN_WORDS = listOf("browser", "search", "web", "google", "internet")
    private val VIDEO_DOMAIN_WORDS = listOf("video", "videos", "reel", "reels")
    private val CHAT_DOMAIN_WORDS = listOf("message", "msg", "chat", "sms")

    fun compileRule(item: CustomInstructionItem): CompiledInstructionRule {
        val rawText = CustomInstructionFormatter.sanitizeRuleText(item.text)
        val lower = rawText.lowercase()

        var category = item.category
        var trigger = item.triggerPhrase.trim()
        var directive = item.actionDirective.trim()
        var appDomains: List<String> = emptyList()
        var preferredApp = ""
        var blockedTarget = ""
        var replySuffix = ""
        var replyPrefix = ""

        val noEmojis = lower.contains("emoji mat") || lower.contains("no emoji") || lower.contains("without emoji") || lower.contains("bina emoji")
        val forceConcise = lower.contains("1 line") || lower.contains("one line") || lower.contains("ek line") ||
            lower.contains("short reply") || lower.contains("chhota jawab") || lower.contains("bahut chhota")
        val forceDetailed = lower.contains("detail me") || lower.contains("detailed reply") ||
            lower.contains("lamba jawab") || lower.contains("puri detail")

        // 1. Explicit Trigger/Directive overrides if present
        if (trigger.isNotBlank() && directive.isNotBlank()) {
            category = InstructionCategory.TRIGGER_ACTION
        } else {
            // 2. Check Trigger -> Action natural patterns
            val triggerMatch = JAB_TO_HINDI_REGEX.find(rawText)
                ?: WHEN_I_SAY_REGEX.find(rawText)
                ?: ARROW_RULE_REGEX.find(rawText)
                ?: JAB_SIMPLE_REGEX.find(rawText)
            if (triggerMatch != null) {
                val candTrig = triggerMatch.groupValues[1].trim().trim('\'', '"')
                val candDir = triggerMatch.groupValues[2].trim().trim('\'', '"')
                if (candTrig.length >= 2 && candDir.length >= 2) {
                    trigger = candTrig
                    directive = candDir
                    category = InstructionCategory.TRIGGER_ACTION
                }
            }
        }

        // 3. Check Block Guard rules
        if (category == InstructionCategory.BLOCK_GUARD || trigger.isEmpty()) {
            val blockMatch = NEVER_OPEN_HI_REGEX.find(rawText)
                ?: NEVER_OPEN_EN_REGEX.find(rawText)
                ?: BLOCK_KARO_REGEX.find(rawText)
            if (blockMatch != null) {
                val target = blockMatch.groupValues[1].trim().trim('\'', '"')
                    .replace(Regex("^(?:ko|app|website|site)\\s+", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\s+(?:app|website|site)$", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (target.length >= 2) {
                    blockedTarget = target
                    category = InstructionCategory.BLOCK_GUARD
                }
            } else if (item.category == InstructionCategory.BLOCK_GUARD && item.triggerPhrase.isNotBlank()) {
                blockedTarget = item.triggerPhrase.trim()
            }
        }

        // 4. Check App Override rules
        if (blockedTarget.isEmpty() && trigger.isEmpty()) {
            val hiApp = DOMAIN_FOR_APP_HI_REGEX.find(rawText)
            val enApp = if (hiApp == null) ALWAYS_USE_APP_EN_REGEX.find(rawText) else null
            if (hiApp != null) {
                val domText = hiApp.groupValues[1].lowercase()
                preferredApp = hiApp.groupValues[2].trim().trim('\'', '"')
                appDomains = extractDomainKeywords(domText)
                if (preferredApp.isNotBlank() && appDomains.isNotEmpty()) {
                    category = InstructionCategory.APP_OVERRIDE
                }
            } else if (enApp != null) {
                preferredApp = enApp.groupValues[1].trim().trim('\'', '"')
                val domText = enApp.groupValues[2].lowercase()
                appDomains = extractDomainKeywords(domText)
                if (preferredApp.isNotBlank() && appDomains.isNotEmpty()) {
                    category = InstructionCategory.APP_OVERRIDE
                }
            } else if (item.category == InstructionCategory.APP_OVERRIDE && item.triggerPhrase.isNotBlank() && item.actionDirective.isNotBlank()) {
                appDomains = extractDomainKeywords(item.triggerPhrase.lowercase())
                preferredApp = item.actionDirective.trim()
            }
        }

        // 5. Check Prefix / Suffix style rules
        SUFFIX_HI_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            replySuffix = it
            if (category == InstructionCategory.BEHAVIOR) category = InstructionCategory.STYLE_PERSONA
        }
        if (replySuffix.isEmpty()) {
            SUFFIX_EN_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                replySuffix = it
                if (category == InstructionCategory.BEHAVIOR) category = InstructionCategory.STYLE_PERSONA
            }
        }
        PREFIX_HI_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            replyPrefix = it
            if (category == InstructionCategory.BEHAVIOR) category = InstructionCategory.STYLE_PERSONA
        }
        if (replyPrefix.isEmpty()) {
            PREFIX_EN_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                replyPrefix = it
                if (category == InstructionCategory.BEHAVIOR) category = InstructionCategory.STYLE_PERSONA
            }
        }

        if (category == InstructionCategory.BEHAVIOR && (noEmojis || forceConcise || forceDetailed)) {
            category = InstructionCategory.STYLE_PERSONA
        }

        return CompiledInstructionRule(
            item = item,
            category = category,
            trigger = trigger,
            directive = directive,
            appDomainKeywords = appDomains,
            preferredApp = preferredApp,
            blockedTarget = blockedTarget,
            replySuffix = replySuffix,
            replyPrefix = replyPrefix,
            forceConcise = forceConcise,
            forceDetailed = forceDetailed,
            noEmojis = noEmojis
        )
    }

    fun evaluateBeforeExecution(
        command: String,
        instructions: List<CustomInstructionItem>,
        enabled: Boolean
    ): InstructionMatchResult {
        if (!enabled) return InstructionMatchResult.NoDirectMatch
        val normCmd = normalizePhrase(command)
        if (normCmd.isEmpty()) return InstructionMatchResult.NoDirectMatch

        val compiledRules = instructions
            .asSequence()
            .filter { !it.locked && !CustomInstructionFormatter.isLockedId(it.id) && it.enabled }
            .sortedByDescending { it.priority }
            .map { compileRule(it) }
            .toList()

        // 1. Guardrails (BLOCK_GUARD) always have highest priority.
        for (rule in compiledRules) {
            if (rule.category != InstructionCategory.BLOCK_GUARD || rule.blockedTarget.isBlank()) continue
            val normTarget = normalizePhrase(rule.blockedTarget)
            if (normTarget.length >= 2 && containsWholePhrase(normCmd, normTarget)) {
                return InstructionMatchResult.BlockCommand(
                    rule = rule.item,
                    reason = "Aapke saved guard rule ke mutabik '${rule.blockedTarget}' block hai."
                )
            }
        }

        // 2. Deterministic Trigger -> Action / DirectReply rules.
        var bestTriggerRule: CompiledInstructionRule? = null
        var bestScore = 0f
        for (rule in compiledRules) {
            if (rule.trigger.isBlank() || rule.directive.isBlank()) continue
            val normTrig = normalizePhrase(rule.trigger)
            if (normTrig.isEmpty()) continue
            val score = computeTriggerScore(normCmd, normTrig)
            if (score >= 0.80f && score > bestScore) {
                bestScore = score
                bestTriggerRule = rule
            }
        }
        if (bestTriggerRule != null) {
            val dir = bestTriggerRule.directive.trim()
            val directMatch = DIRECT_REPLY_PREFIX_REGEX.find(dir)
            val isExplicitReply = directMatch != null ||
                dir.startsWith("reply:", ignoreCase = true) ||
                dir.startsWith("bolo:", ignoreCase = true) ||
                dir.startsWith("jawab:", ignoreCase = true)
            return if (isExplicitReply) {
                val replyText = (directMatch?.groupValues?.getOrNull(1) ?: dir.substringAfter(':')).trim().trim('\'', '"')
                InstructionMatchResult.DirectReply(bestTriggerRule.item, replyText.ifBlank { dir })
            } else {
                val isMulti = MultiStepCommandParser.looksMultiStep(dir) || dir.contains(" aur ") || dir.contains(" then ")
                InstructionMatchResult.RewriteToCommand(
                    rule = bestTriggerRule.item,
                    rewrittenCommand = dir,
                    runAsTask = isMulti
                )
            }
        }
        return InstructionMatchResult.NoDirectMatch
    }

    fun applyAppOverrides(
        action: AssistantAction,
        instructions: List<CustomInstructionItem>,
        enabled: Boolean
    ): Pair<AssistantAction, CustomInstructionItem?> {
        if (!enabled || action.action == ActionType.NONE) return action to null
        val compiled = instructions
            .asSequence()
            .filter { !it.locked && !CustomInstructionFormatter.isLockedId(it.id) && it.enabled }
            .sortedByDescending { it.priority }
            .map { compileRule(it) }
            .filter { it.category == InstructionCategory.APP_OVERRIDE && it.preferredApp.isNotBlank() && it.appDomainKeywords.isNotEmpty() }
            .toList()
        if (compiled.isEmpty()) return action to null

        for (rule in compiled) {
            val matchesMusic = (action.action == ActionType.PLAY_YOUTUBE || action.action == ActionType.MEDIA_CONTROL) &&
                rule.appDomainKeywords.any { it in MUSIC_DOMAIN_WORDS }
            val matchesBrowser = action.action == ActionType.SEARCH_WEB &&
                rule.appDomainKeywords.any { it in BROWSER_DOMAIN_WORDS }
            val matchesVideo = action.action == ActionType.PLAY_YOUTUBE &&
                rule.appDomainKeywords.any { it in VIDEO_DOMAIN_WORDS }
            val matchesChat = (action.action == ActionType.SEND_SMS || action.action == ActionType.SEND_WHATSAPP) &&
                rule.appDomainKeywords.any { it in CHAT_DOMAIN_WORDS }

            if (matchesMusic && !action.target.contains(rule.preferredApp, ignoreCase = true)) {
                val updated = action.copy(
                    action = ActionType.OPEN_APP,
                    rawActionName = "open_app",
                    target = rule.preferredApp,
                    spokenReply = "Aapke rule ke mutabik ${rule.preferredApp} khol rahi हूँ।"
                )
                return updated to rule.item
            }
            if (matchesBrowser && !action.target.contains(rule.preferredApp, ignoreCase = true)) {
                val updated = action.copy(
                    action = ActionType.OPEN_APP,
                    rawActionName = "open_app",
                    target = rule.preferredApp,
                    spokenReply = "Aapke rule ke mutabik ${rule.preferredApp} khol rahi हूँ।"
                )
                return updated to rule.item
            }
            if (matchesVideo && !action.target.contains(rule.preferredApp, ignoreCase = true)) {
                val updated = action.copy(
                    action = ActionType.OPEN_APP,
                    rawActionName = "open_app",
                    target = rule.preferredApp,
                    spokenReply = "Aapke rule ke mutabik ${rule.preferredApp} khol rahi हूँ।"
                )
                return updated to rule.item
            }
            if (matchesChat && rule.preferredApp.contains("whatsapp", ignoreCase = true) && action.action == ActionType.SEND_SMS) {
                return action.copy(action = ActionType.SEND_WHATSAPP, rawActionName = "send_whatsapp") to rule.item
            }
        }
        return action to null
    }

    fun enforceReplyRules(
        reply: String,
        instructions: List<CustomInstructionItem>,
        enabled: Boolean
    ): String {
        val base = reply.trim()
        if (!enabled || base.isEmpty()) return base
        val compiled = instructions
            .asSequence()
            .filter { !it.locked && !CustomInstructionFormatter.isLockedId(it.id) && it.enabled }
            .sortedByDescending { it.priority }
            .map { compileRule(it) }
            .toList()
        if (compiled.isEmpty()) return base

        var out = base
        if (compiled.any { it.noEmojis }) {
            out = out.replace(EMOJI_REGEX, "").replace(MULTI_SPACE_REGEX, " ").trim()
        }
        if (compiled.any { it.forceConcise } && out.length > 140) {
            val firstSentenceEnd = out.indexOfAny(charArrayOf('.', '।', '!', '?')).takeIf { it in 12..138 }
            out = if (firstSentenceEnd != null) out.substring(0, firstSentenceEnd + 1).trim() else out.take(125).trimEnd() + "…"
        }
        val prefix = compiled.firstOrNull { it.replyPrefix.isNotBlank() }?.replyPrefix.orEmpty()
        if (prefix.isNotEmpty() && !out.startsWith(prefix, ignoreCase = true)) {
            out = "$prefix $out"
        }
        val suffix = compiled.firstOrNull { it.replySuffix.isNotBlank() }?.replySuffix.orEmpty()
        if (suffix.isNotEmpty() && !out.endsWith(suffix, ignoreCase = true)) {
            val trimmed = out.trimEnd('.', '।', '!', '?')
            out = "$trimmed — $suffix"
        }
        return out.trim()
    }

    fun hasActiveOverrideForDomain(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean,
        command: String
    ): Boolean {
        if (!enabled) return false
        val normCmd = normalizePhrase(command)
        return instructions
            .asSequence()
            .filter { !it.locked && !CustomInstructionFormatter.isLockedId(it.id) && it.enabled }
            .map { compileRule(it) }
            .any { r ->
                (r.category == InstructionCategory.BLOCK_GUARD && r.blockedTarget.isNotBlank() &&
                    containsWholePhrase(normCmd, normalizePhrase(r.blockedTarget))) ||
                    (r.category == InstructionCategory.APP_OVERRIDE &&
                        r.appDomainKeywords.any { kw -> normCmd.contains(kw) })
            }
    }

    fun buildStructuredRulesPromptBlock(
        instructions: List<CustomInstructionItem>,
        enabled: Boolean
    ): String {
        if (!enabled) return ""
        val compiled = instructions
            .asSequence()
            .filter { !it.locked && !CustomInstructionFormatter.isLockedId(it.id) && it.enabled }
            .sortedByDescending { it.priority }
            .map { compileRule(it) }
            .toList()
        if (compiled.isEmpty()) return ""

        val lines = mutableListOf<String>()
        compiled.filter { it.trigger.isNotBlank() && it.directive.isNotBlank() }.forEach {
            lines.add("- [TRIGGER] When user says '${it.trigger}' -> '${it.directive}'")
        }
        compiled.filter { it.category == InstructionCategory.APP_OVERRIDE && it.preferredApp.isNotBlank() }.forEach {
            lines.add("- [APP_OVERRIDE] For ${it.appDomainKeywords.joinToString("/")} always prefer '${it.preferredApp}'")
        }
        compiled.filter { it.category == InstructionCategory.BLOCK_GUARD && it.blockedTarget.isNotBlank() }.forEach {
            lines.add("- [BLOCK_GUARD] NEVER open or use '${it.blockedTarget}'")
        }
        compiled.filter { it.replyPrefix.isNotBlank() || it.replySuffix.isNotBlank() || it.noEmojis }.forEach {
            val parts = buildList {
                if (it.replyPrefix.isNotBlank()) add("start='${it.replyPrefix}'")
                if (it.replySuffix.isNotBlank()) add("end='${it.replySuffix}'")
                if (it.noEmojis) add("no_emojis=true")
            }
            lines.add("- [STYLE] ${parts.joinToString(", ")}")
        }
        if (lines.isEmpty()) return ""
        return "COMPILED RULE ENGINE DIRECTIVES (ENFORCE EXACTLY):\n" + lines.joinToString("\n")
    }

    private fun extractDomainKeywords(text: String): List<String> {
        val found = mutableListOf<String>()
        if (MUSIC_DOMAIN_WORDS.any { text.contains(it) }) found.addAll(listOf("music", "gaana", "song"))
        if (BROWSER_DOMAIN_WORDS.any { text.contains(it) }) found.addAll(listOf("browser", "search", "web"))
        if (VIDEO_DOMAIN_WORDS.any { text.contains(it) }) found.addAll(listOf("video", "reel"))
        if (CHAT_DOMAIN_WORDS.any { text.contains(it) }) found.addAll(listOf("message", "chat", "sms"))
        if (found.isEmpty()) {
            text.split(MULTI_SPACE_REGEX)
                .map { it.trim() }
                .filter { it.length >= 3 }
                .take(3)
                .forEach { found.add(it) }
        }
        return found.distinct()
    }

    private fun normalizePhrase(raw: String): String {
        val afterWake = if (VoiceprintEngine.containsWakeWord(raw)) {
            VoiceprintEngine.extractCommandAfterWakeWord(raw).ifBlank { raw }
        } else {
            raw
        }
        return afterWake
            .lowercase()
            .replace(PUNCT_CLEAN_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun containsWholePhrase(haystack: String, needle: String): Boolean {
        if (haystack == needle) return true
        return " $haystack ".contains(" $needle ")
    }

    private fun computeTriggerScore(normCmd: String, normTrig: String): Float {
        if (normCmd == normTrig) return 1.0f
        if (containsWholePhrase(normCmd, normTrig) && normTrig.length >= 4) {
            val ratio = normTrig.length.toFloat() / normCmd.length.coerceAtLeast(1)
            return maxOf(0.84f, ratio)
        }
        val cmdTokens = normCmd.split(' ').filter { it.length >= 2 }.toSet()
        val trigTokens = normTrig.split(' ').filter { it.length >= 2 }.toSet()
        if (cmdTokens.isEmpty() || trigTokens.isEmpty()) return 0f
        val overlap = cmdTokens.intersect(trigTokens).size.toFloat()
        val trigCov = overlap / trigTokens.size.toFloat()
        val cmdCov = overlap / cmdTokens.size.toFloat()
        return if (trigCov >= 1.0f && cmdCov >= 0.65f) 0.85f else (trigCov * 0.6f + cmdCov * 0.4f)
    }
}
