package com.jarvislite.app.model

import com.jarvislite.app.safety.SensitiveAppBlocklist

/**
 * A user-linked personal (non-banking/non-UPI) Android app that J.A.R.V.I.S.
 * can open by alias, read on-screen information from, and control step-by-step.
 */
data class LinkedAppItem(
    val packageName: String,
    val appName: String,
    val alias: String = "",
    val allowReadInfo: Boolean = true,
    val allowControl: Boolean = true,
    val usageNotes: String = "",
    val pinnedToOrb: Boolean = true,
    val enabled: Boolean = true,
    val linkedAtMs: Long = 0L
) {
    val displayLabel: String
        get() = alias.trim().ifBlank { appName.trim() }.ifBlank { packageName }
}

/**
 * An installed launcher app entry presented in the Personal Linked Apps picker.
 */
data class InstalledAppCandidate(
    val packageName: String,
    val appName: String,
    val isBlockedSensitive: Boolean,
    val isAlreadyLinked: Boolean
)

/**
 * Pure-Kotlin matcher, validator, and prompt formatter for Personal Linked Apps.
 * Enforces SensitiveAppBlocklist so banking/UPI apps can never be linked.
 */
object LinkedAppMatcher {

    const val MAX_LINKED_APPS = 20
    const val MAX_ALIAS_CHARS = 36
    const val MAX_NOTES_CHARS = 180

    private val GENERIC_SELF_APP_PHRASES = listOf(
        "mera personal app",
        "mere personal app",
        "mera linked app",
        "mere linked app",
        "personal app",
        "linked app",
        "mera app",
        "mere app",
        "my personal app",
        "my linked app",
        "my app",
        "मेरा पर्सनल ऐप",
        "पर्सनल ऐप",
        "मेरा ऐप",
        "लिंक्ड ऐप"
    )

    private val READ_INFO_TRIGGERS = listOf(
        "se jankari",
        "ki jankari",
        "ka jankari",
        "jankari lo",
        "jankari batao",
        "jankari do",
        "se info",
        "ki info",
        "info batao",
        "info do",
        "ka data",
        "data batao",
        "data dekho",
        "ka status",
        "status batao",
        "status dekho",
        "ka update",
        "update batao",
        "updates batao",
        "me kya hai",
        "mein kya hai",
        "par kya hai",
        "pe kya hai",
        "padh kar",
        "padhkar",
        "dekh kar",
        "dekhkar",
        "check ",
        "read ",
        "summary",
        "summarize",
        "what's in",
        "whats in",
        "info from",
        "data from",
        "status from",
        "से जानकारी",
        "की जानकारी",
        "जानकारी लो",
        "जानकारी बताओ",
        "का डेटा",
        "का स्टेटस",
        "में क्या है",
        "पढ़कर",
        "पढ़ कर",
        "देखकर",
        "देख कर"
    )

    fun isLinkablePackage(
        packageName: String,
        appName: String,
        selfPackage: String = "com.jarvislite.app"
    ): Boolean {
        val pkg = packageName.trim()
        val label = appName.trim()
        if (pkg.isEmpty() || pkg.equals(selfPackage, ignoreCase = true)) return false
        if (SensitiveAppBlocklist.isBlockedPackage(pkg)) return false
        if (label.isNotEmpty() && SensitiveAppBlocklist.isSensitiveAppName(label)) return false
        return true
    }

    fun sanitizeAlias(raw: String): String {
        return raw
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .take(MAX_ALIAS_CHARS)
            .trim()
    }

    fun sanitizeNotes(raw: String): String {
        return raw
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .take(MAX_NOTES_CHARS)
            .trim()
    }

    private fun normalize(text: String): String {
        return text
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}.]+"), " ")
            .trim()
    }

    fun findLinkedApp(
        query: String,
        linkedApps: List<LinkedAppItem>
    ): LinkedAppItem? {
        val enabled = linkedApps.filter { it.enabled && isLinkablePackage(it.packageName, it.appName) }
        if (enabled.isEmpty()) return null

        val rawTrimmed = query.trim()
        if (rawTrimmed.isEmpty()) return null

        // 1. Exact package match (supports optional "pkg:" prefix).
        val pkgCandidate = rawTrimmed.removePrefix("pkg:").removePrefix("PKG:").trim()
        enabled.firstOrNull { it.packageName.equals(pkgCandidate, ignoreCase = true) }?.let { return it }

        val normQuery = normalize(rawTrimmed)
        if (normQuery.isEmpty()) return null

        // 2. Exact or contains match on user alias.
        enabled.firstOrNull {
            val a = normalize(it.alias)
            a.isNotEmpty() && a == normQuery
        }?.let { return it }
        enabled.firstOrNull {
            val a = normalize(it.alias)
            a.length >= 2 && (normQuery.contains(a) || (normQuery.length >= 3 && a.contains(normQuery)))
        }?.let { return it }

        // 3. Exact or strong contains match on app name.
        enabled.firstOrNull {
            val n = normalize(it.appName)
            n.isNotEmpty() && n == normQuery
        }?.let { return it }
        enabled.firstOrNull {
            val n = normalize(it.appName)
            n.length >= 3 && (normQuery.contains(n) || (normQuery.length >= 4 && n.contains(normQuery)))
        }?.let { return it }

        // 4. Generic Hindi/English self-app phrases when exactly 1 enabled linked app exists.
        if (enabled.size == 1 && GENERIC_SELF_APP_PHRASES.any { normQuery.contains(normalize(it)) }) {
            return enabled.first()
        }

        return null
    }

    /**
     * Detects requests to read live info/data/status from an enabled Personal Linked App.
     * Returns (linkedApp, userQuestion) or null if the command doesn't match a read-info intent.
     */
    fun detectReadInfoRequest(
        command: String,
        linkedApps: List<LinkedAppItem>
    ): Pair<LinkedAppItem, String>? {
        val clean = command.trim()
        if (clean.isEmpty()) return null
        val lower = clean.lowercase()
        val hasReadIntent = READ_INFO_TRIGGERS.any { trigger -> lower.contains(trigger) }
        if (!hasReadIntent) return null

        val enabled = linkedApps.filter { it.enabled && isLinkablePackage(it.packageName, it.appName) }
        if (enabled.isEmpty()) return null

        val normCmd = normalize(clean)

        // Prioritize explicit alias match, then app name, then generic self-app phrase when count==1.
        val matched = enabled.firstOrNull { item ->
            val a = normalize(item.alias)
            a.length >= 2 && normCmd.contains(a)
        } ?: enabled.firstOrNull { item ->
            val n = normalize(item.appName)
            n.length >= 3 && normCmd.contains(n)
        } ?: if (enabled.size == 1 && GENERIC_SELF_APP_PHRASES.any { normCmd.contains(normalize(it)) }) {
            enabled.first()
        } else {
            null
        } ?: return null

        return matched to clean
    }

    fun formatForPrompt(linkedApps: List<LinkedAppItem>): String {
        val enabled = linkedApps
            .filter { it.enabled && isLinkablePackage(it.packageName, it.appName) }
            .take(MAX_LINKED_APPS)
        if (enabled.isEmpty()) return ""

        return buildString {
            appendLine("LINKED PERSONAL APPS (User-connected apps for info reading & control):")
            enabled.forEachIndexed { idx, app ->
                val aliasPart = app.alias.trim().takeIf { it.isNotEmpty() }?.let { " (alias: '$it')" }.orEmpty()
                val readFlag = if (app.allowReadInfo) "YES" else "NO"
                val ctrlFlag = if (app.allowControl) "YES" else "NO"
                append("${idx + 1}. ${app.appName}$aliasPart -> open_app target: \"pkg:${app.packageName}\" [READ_INFO: $readFlag, CONTROL: $ctrlFlag]")
                val notes = sanitizeNotes(app.usageNotes)
                if (notes.isNotEmpty()) {
                    append(" — Notes: $notes")
                }
                if (idx < enabled.lastIndex) appendLine()
            }
            appendLine()
            append("Rules for Linked Personal Apps: ")
            append("ALWAYS use open_app with exact target \"pkg:<packageName>\" to open a linked app. ")
            append("To read info/data/status from a linked app with READ_INFO: YES, emit 2 steps: ")
            append("step 1 open_app(\"pkg:<packageName>\", delay_ms=2600), ")
            append("step 2 screen_action(\"read_screen:<user question>\"). ")
            append("NEVER tap/type inside a linked app with CONTROL: NO, and NEVER read info from one with READ_INFO: NO.")
        }
    }
}
