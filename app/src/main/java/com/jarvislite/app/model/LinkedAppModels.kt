package com.jarvislite.app.model

import com.jarvislite.app.safety.SensitiveAppBlocklist

/**
 * A user-linked personal (non-banking/non-UPI) Android app or HTTPS personal data source
 * that J.A.R.V.I.S. can read strictly by voice WITHOUT opening the app (via Notification
 * Bridge, Passive Screen Cache, and optional Live HTTPS API/JSON endpoint), as well as
 * open by alias or control step-by-step when requested.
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
    val linkedAtMs: Long = 0L,
    val syncNotifications: Boolean = true,
    val autoCacheOnVisit: Boolean = true,
    val dataEndpointUrl: String = "",
    val dataEndpointHeader: String = ""
) {
    val displayLabel: String
        get() = alias.trim().ifBlank { appName.trim() }.ifBlank { packageName }

    val isWebSource: Boolean
        get() = packageName.startsWith("web:", ignoreCase = true)
}

/**
 * Captured notification summary entry for a linked personal app (sanitized of OTPs/cards/PINs).
 */
data class LinkedAppNotificationEntry(
    val id: String,
    val packageName: String,
    val title: String,
    val text: String,
    val subText: String = "",
    val sender: String = "",
    val timestampMs: Long,
    val isActive: Boolean = true
)

/**
 * Passive accessibility snapshot text cached automatically whenever the user naturally visits a linked app.
 */
data class LinkedAppScreenCache(
    val packageName: String,
    val summaryText: String,
    val capturedAtMs: Long
)

/**
 * Compact UI badge summary showing what zero-open background data Jarvis holds for a linked app.
 */
data class LinkedAppVaultSummary(
    val packageName: String,
    val activeNotifCount: Int,
    val recentNotifCount: Int,
    val lastNotifPreview: String,
    val lastNotifAtMs: Long,
    val hasScreenCache: Boolean,
    val screenCacheAtMs: Long,
    val hasEndpoint: Boolean
)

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
    const val MAX_ENDPOINT_URL_CHARS = 320
    const val MAX_ENDPOINT_HEADER_CHARS = 240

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
        "message",
        "messages",
        "notification",
        "notifications",
        "kya aaya",
        "kya aya",
        "naya kya",
        "new message",
        "last message",
        "unread",
        "order",
        "delivery",
        "mail",
        "email",
        "kitna",
        "kitne",
        "report",
        "से जानकारी",
        "की जानकारी",
        "जानकारी लो",
        "जानकारी बताओ",
        "का डेटा",
        "डेटा बताओ",
        "का स्टेटस",
        "में क्या है",
        "पढ़कर",
        "पढ़ कर",
        "देखकर",
        "देख कर",
        "मैसेज",
        "नोटिफिकेशन",
        "क्या आया",
        "नया क्या",
        "ऑर्डर",
        "रिपोर्ट"
    )

    fun isLinkablePackage(
        packageName: String,
        appName: String,
        selfPackage: String = "com.jarvislite.app"
    ): Boolean {
        val pkg = packageName.trim()
        val label = appName.trim()
        if (pkg.isEmpty() || pkg.equals(selfPackage, ignoreCase = true)) return false
        if (pkg.startsWith("web:", ignoreCase = true)) {
            val slug = pkg.substringAfter(':').trim()
            if (slug.isEmpty()) return false
            if (SensitiveAppBlocklist.isBlockedPackage(slug)) return false
            if (label.isNotEmpty() && SensitiveAppBlocklist.isSensitiveAppName(label)) return false
            return true
        }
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

    fun sanitizeEndpointUrl(raw: String): String {
        return raw.replace(Regex("[\\r\\n\\t]+"), "").trim().take(MAX_ENDPOINT_URL_CHARS)
    }

    fun sanitizeEndpointHeader(raw: String): String {
        return raw.replace(Regex("[\\r\\n]+"), "").trim().take(MAX_ENDPOINT_HEADER_CHARS)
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
     * Detects requests to read info/data/messages/status from an enabled Personal Linked App.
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
            appendLine("LINKED PERSONAL APPS (User-connected apps for zero-open vault reading & control):")
            enabled.forEachIndexed { idx, app ->
                val aliasPart = app.alias.trim().takeIf { it.isNotEmpty() }?.let { " (alias: '$it')" }.orEmpty()
                val readFlag = if (app.allowReadInfo) "YES" else "NO"
                val ctrlFlag = if (app.allowControl) "YES" else "NO"
                val bgCaps = buildList {
                    if (app.syncNotifications) add("Notif")
                    if (app.autoCacheOnVisit) add("Cache")
                    if (app.dataEndpointUrl.isNotBlank()) add("API")
                }.joinToString("+").ifBlank { "None" }
                append("${idx + 1}. ${app.appName}$aliasPart -> open_app target: \"pkg:${app.packageName}\" [READ_INFO: $readFlag, CONTROL: $ctrlFlag] [ZERO_OPEN: $bgCaps]")
                val notes = sanitizeNotes(app.usageNotes)
                if (notes.isNotEmpty()) {
                    append(" — Notes: $notes")
                }
                if (idx < enabled.lastIndex) appendLine()
            }
            appendLine()
            append("Rules for Linked Personal Apps: ")
            append("Prefer zero-open background data (Notifications/Cache/API) when answering data questions. ")
            append("When opening an Android app explicitly, ALWAYS use open_app with exact target \"pkg:<packageName>\". ")
            append("If live visual reading is needed inside a linked app with READ_INFO: YES, emit 2 steps: ")
            append("step 1 open_app(\"pkg:<packageName>\", delay_ms=2600), ")
            append("step 2 screen_action(\"read_screen:<user question>\"). ")
            append("NEVER tap/type inside a linked app with CONTROL: NO, and NEVER read info from one with READ_INFO: NO.")
        }
    }
}

/**
 * Pure-Kotlin security, sanitization, and prompt helpers for Zero-Open Linked App Data Vault.
 */
object LinkedAppDataVaultHelper {

    private val HOST_REGEX = Regex("^[a-z0-9.-]+\\.[a-z]{2,}$")
    private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
    private val HEADER_NAME_REGEX = Regex("^[A-Za-z0-9-]+$")

    private val OTP_REGEX = Regex(
        "(?i)\\b(otp|one[\\s-]?time[\\s-]?password|verification\\s*code|security\\s*code|login\\s*code|auth\\s*code|cvv|cvc|upi\\s*pin|mpin|atm\\s*pin)\\b([^\\d]{0,18})\\d{3,8}"
    )
    private val LEADING_OTP_REGEX = Regex(
        "(?i)\\b\\d{4,8}\\b(\\s+(?:is\\s+your|is\\s+the)\\s+(?:otp|verification\\s*code|code|pin))"
    )
    private val CARD_NUMBER_REGEX = Regex("\\b(?:\\d[ -]?){13,19}\\b")

    private val ALL_APPS_BRIEFING_TRIGGERS = listOf(
        "linked apps ka update",
        "linked app ka update",
        "sabhi linked apps",
        "saare linked apps",
        "sare linked apps",
        "mere personal apps",
        "all linked apps",
        "linked apps summary",
        "linked apps briefing",
        "personal apps update",
        "लिंक्ड ऐप्स",
        "सभी लिंक्ड",
        "सारे लिंक्ड",
        "मेरे पर्सनल ऐप्स"
    )

    private val EXPLICIT_OPEN_AND_READ_TRIGGERS = listOf(
        "khol kar dekho",
        "kholkar dekho",
        "khol kar padho",
        "kholkar padho",
        "open karke",
        "open and read",
        "open and check",
        "live open",
        "refresh screen",
        "खोलकर देखो",
        "खोल कर देखो",
        "खोलकर पढ़ो"
    )

    /**
     * Validates that a custom endpoint URL is strictly public HTTPS and not a banking/payment/SSRF target.
     */
    fun isSafeDataEndpointUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > LinkedAppMatcher.MAX_ENDPOINT_URL_CHARS) return false
        if (trimmed.any { it.isWhitespace() || it == '\r' || it == '\n' }) return false
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false

        val withoutScheme = trimmed.substring(8)
        val withoutQuery = withoutScheme.substringBefore('?').substringBefore('#')
        val authority = withoutQuery.substringBefore('/')
        if (authority.isEmpty() || authority.contains('@')) return false
        val host = authority.substringBefore(':').lowercase().trim('.')
        if (host.isEmpty()) return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".localhost") || host.endsWith(".internal")) {
            return false
        }
        if (host.startsWith("[") || host.contains(':')) return false // reject IPv6 literals for simplicity/safety

        val ipMatch = IPV4_REGEX.matchEntire(host)
        if (ipMatch != null) {
            val a = ipMatch.groupValues[1].toIntOrNull() ?: return false
            val b = ipMatch.groupValues[2].toIntOrNull() ?: return false
            if (a == 0 || a == 10 || a == 127) return false
            if (a == 169 && b == 254) return false
            if (a == 172 && b in 16..31) return false
            if (a == 192 && b == 168) return false
            if (a >= 224) return false
        } else if (!HOST_REGEX.matches(host)) {
            return false
        }

        if (SensitiveAppBlocklist.isBlockedPaymentUrl(trimmed)) return false
        return true
    }

    /**
     * Masks OTPs, card numbers, CVVs, and UPI PINs while keeping normal orders/messages/reports intact.
     */
    fun sanitizeSensitiveDataFromText(raw: String): String {
        if (raw.isBlank()) return ""
        var clean = raw
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        clean = OTP_REGEX.replace(clean) { m -> "${m.groupValues[1]}${m.groupValues[2]}[REDACTED]" }
        clean = LEADING_OTP_REGEX.replace(clean) { m -> "[REDACTED]${m.groupValues[1]}" }
        clean = CARD_NUMBER_REGEX.replace(clean) { m ->
            val digits = m.value.count(Char::isDigit)
            if (digits in 13..19) "[CARD-REDACTED]" else m.value
        }
        return clean.trim()
    }

    /**
     * Parses a single optional HTTP auth header formatted as "Header-Name: Value".
     */
    fun parseHeaderLine(rawHeader: String): Pair<String, String>? {
        val trimmed = rawHeader.trim()
        if (trimmed.isEmpty() || trimmed.contains('\r') || trimmed.contains('\n')) return null
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx <= 0) return null
        val name = trimmed.substring(0, colonIdx).trim()
        val value = trimmed.substring(colonIdx + 1).trim()
        if (name.isEmpty() || value.isEmpty()) return null
        if (!HEADER_NAME_REGEX.matches(name)) return null
        if (name.equals("Host", ignoreCase = true) || name.equals("Content-Length", ignoreCase = true)) return null
        return name to value
    }

    fun detectAllLinkedAppsBriefingRequest(command: String): Boolean {
        val lower = command.trim().lowercase()
        if (lower.isEmpty()) return false
        return ALL_APPS_BRIEFING_TRIGGERS.any { lower.contains(it) }
    }

    fun isExplicitOpenAndLiveReadRequest(command: String): Boolean {
        val lower = command.trim().lowercase()
        if (lower.isEmpty()) return false
        return EXPLICIT_OPEN_AND_READ_TRIGGERS.any { lower.contains(it) }
    }

    fun formatRelativeAge(timestampMs: Long, nowMs: Long): String {
        if (timestampMs <= 0L) return "unknown"
        val diffSec = ((nowMs - timestampMs).coerceAtLeast(0L)) / 1000L
        return when {
            diffSec < 60L -> "just now"
            diffSec < 3600L -> "${diffSec / 60L}m ago"
            diffSec < 86400L -> "${diffSec / 3600L}h ago"
            else -> "${diffSec / 86400L}d ago"
        }
    }

    fun formatBackgroundContextForPrompt(
        app: LinkedAppItem,
        notifications: List<LinkedAppNotificationEntry>,
        screenCache: LinkedAppScreenCache?,
        endpointText: String?,
        nowMs: Long
    ): String = buildString {
        appendLine("ZERO-OPEN LINKED APP DATA FOR '${app.displayLabel}' (${app.packageName}):")
        val notes = LinkedAppMatcher.sanitizeNotes(app.usageNotes)
        if (notes.isNotEmpty()) {
            appendLine("User Notes: $notes")
        }
        val cleanEndpoint = endpointText?.trim().orEmpty()
        if (cleanEndpoint.isNotEmpty()) {
            appendLine("\n[LIVE HTTPS API / JSON DATA]:")
            appendLine(cleanEndpoint.take(3000))
        }
        if (notifications.isNotEmpty()) {
            appendLine("\n[RECENT NOTIFICATIONS (${notifications.size})]:")
            notifications.take(15).forEachIndexed { idx, n ->
                val age = formatRelativeAge(n.timestampMs, nowMs)
                val stateTag = if (n.isActive) "LIVE" else "recent"
                val senderPart = if (n.sender.isNotBlank()) "${n.sender}: " else ""
                val titlePart = if (n.title.isNotBlank()) "${n.title} — " else ""
                val subPart = if (n.subText.isNotBlank()) " (${n.subText})" else ""
                appendLine("${idx + 1}. [$stateTag, $age] $senderPart$titlePart${n.text}$subPart")
            }
        }
        if (screenCache != null && screenCache.summaryText.isNotBlank()) {
            val age = formatRelativeAge(screenCache.capturedAtMs, nowMs)
            appendLine("\n[LAST VISITED SCREEN CACHE ($age)]:")
            appendLine(screenCache.summaryText.take(1800))
        }
    }.trimEnd()
}
