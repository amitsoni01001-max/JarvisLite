package com.jarvislite.app.ai

/**
 * Pure-Kotlin actionable Jarvis Operating Manual / Playbook.
 * When toggled ON, its directives are injected into Gemini prompts and enable smooth
 * non-financial device/screen control while unconditionally excluding ALL banking/UPI apps
 * AND money/payment/checkout websites.
 */
object JarvisOperatingManual {

    const val MAX_CUSTOM_NOTES_CHARS = 800

    data class ManualChapter(
        val id: String,
        val titleHinglish: String,
        val titleEnglish: String,
        val summaryHinglish: String,
        val summaryEnglish: String
    )

    val CHAPTERS: List<ManualChapter> = listOf(
        ManualChapter(
            id = "multi_step",
            titleHinglish = "1. 12-Step Command Execution",
            titleEnglish = "1. 12-Step Command Execution",
            summaryHinglish = "Ek hi lambi baat me 2 se 12 kaam tak bolein ('pehle ... phir ... uske baad ...', ya 'YouTube kholne se pehle torch on karo aur volume 50% karo'). Jarvis sahi kram me ek-ek step poora karega aur app khulne ke baad tap/type se pehle 2.4s ruk kar retry bhi karega.",
            summaryEnglish = "Speak 2 to 12 tasks in one breath ('first ... then ... after that ...', or reversed Hindi 'se pehle' clauses). Jarvis executes every step in logical order, waits 2.4s after launching an app before UI actions, and retries once if a screen is still loading."
        ),
        ManualChapter(
            id = "full_control",
            titleHinglish = "2. Full Non-Financial Control",
            titleEnglish = "2. Full Non-Financial Control",
            summaryHinglish = "Manual ON hone par sabhi normal apps aur websites par app launch, scroll, swipe, tap, typing, media, timer, alarm, camera, notes, screenshot aur settings bina baar-baar popup ke tezi se chalenge.",
            summaryEnglish = "When active, Jarvis performs app launches, scrolling, swiping, tapping, typing, media control, timers, alarms, camera, notes, screenshots, and settings smoothly across all non-financial apps and sites without unnecessary popups."
        ),
        ManualChapter(
            id = "money_shield",
            titleHinglish = "3. Money, Banking & Payment Site Ban",
            titleEnglish = "3. Money, Banking & Payment Site Ban",
            summaryHinglish = "PhonePe, GPay, Paytm, BHIM, CRED, trading/banking apps AUR Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, NetBanking, UPI PIN, Card/CVV ya checkout websites hamesha 100% hard-blocked rahengi.",
            summaryEnglish = "PhonePe, GPay, Paytm, BHIM, CRED, trading/banking apps AND Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, netbanking, UPI PIN, card/CVV, or checkout payment websites are always 100% hard-blocked."
        ),
        ManualChapter(
            id = "rules_priority",
            titleHinglish = "4. Saved Custom Instructions Priority",
            titleEnglish = "4. Saved Custom Instructions Priority",
            summaryHinglish = "Aapke saved rules (naam, bhasha, tone, pasand ke apps aur custom triggers) hamesha default style se upar rahenge — lekin money shield ya mandatory call/WhatsApp confirmation ko kabhi bypass nahi karenge.",
            summaryEnglish = "Your saved Custom Instructions (name, language, tone, preferred apps, and trigger shortcuts) always take top priority over default style, while never overriding the Money Shield or mandatory confirmations."
        ),
        ManualChapter(
            id = "natural_voice",
            titleHinglish = "5. Iron Man Female J.A.R.V.I.S. Voice & Tone",
            titleEnglish = "5. Iron Man Female J.A.R.V.I.S. Voice & Tone",
            summaryHinglish = "Jarvis Iron Man movie ke jaise shaant, smart aur aadarbhari bhasha me ladki ki awaaz (Female TTS) me bolegi — 'जी सर', 'बिल्कुल सर', 'हो गया सर' — aur hamesha seedha, spasht jawab degi.",
            summaryEnglish = "Jarvis speaks in the calm, intelligent, poised style of J.A.R.V.I.S. from the Iron Man movies, delivered in a natural female voice ('Right away, Sir', 'जी सर') with zero robotic shorthand."
        )
    )

    fun sanitizeCustomNotes(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .take(MAX_CUSTOM_NOTES_CHARS)
            .trim()
    }

    fun buildPromptBlock(
        enabled: Boolean,
        customNotes: String = "",
        localeTag: String = "hi-IN"
    ): String {
        if (!enabled) return ""
        val isHindi = localeTag.trim().lowercase().startsWith("hi")
        val languageLine = if (isHindi) {
            "Adopt the calm, intelligent, respectful Iron Man movie J.A.R.V.I.S. persona speaking in a graceful female voice: polished everyday Hindi (Devanagari script) with feminine grammar ('सुन रही हूँ', 'कर रही हूँ', 'तैयार हूँ') and polite 'सर' (e.g., 'जी सर', 'बिल्कुल सर', 'हो गया सर') unless User Saved Rules request another name or language. Avoid heavy jargon or clipped abbreviations like 'Vol-' or 'Rec Stop'."
        } else {
            "Adopt the calm, intelligent, poised Iron Man movie J.A.R.V.I.S. persona speaking in a refined female voice: crisp, respectful English using 'Sir' (e.g., 'Right away, Sir', 'Certainly, Sir', 'All systems ready, Sir') unless User Saved Rules request another name or language. Avoid clipped abbreviations like 'Vol-' or 'Rec Stop'."
        }
        val cleanNotes = sanitizeCustomNotes(customNotes)

        return buildString {
            appendLine("JARVIS OPERATING MANUAL (ACTIVE — FOLLOW AS CORE OPERATING PLAYBOOK):")
            appendLine("1. MULTI-STEP COMMAND INTAKE (UP TO 12 STEPS): When the user requests 2 to 12 tasks in one sentence or breath, output ALL tasks in the \"steps\" array (max 12) in exact logical execution order. Never stop at 2 steps when more are asked. Respect reversed Hindi clauses ('<B> se pehle <A>' runs A first, then B). Set delay_ms=2400 on any open_app step that is followed by a screen_action, screenshot, or recording step.")
            appendLine("2. FULL NON-FINANCIAL DEVICE & SCREEN CONTROL: Operate all non-money apps and websites decisively (launch apps, tap visible buttons, type in search/input fields, scroll, swipe, manage media/timers/alarms/camera/notes/settings, take screenshots).")
            appendLine("3. ABSOLUTE MONEY, BANKING & PAYMENT SITE EXCLUSION: NEVER read, tap, type, submit, screenshot, record, or automate any banking, UPI, wallet, or trading app OR any money/payment/checkout/netbanking/card/CVV/UPI-PIN/OTP website (including Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, NPCI, online bank portals, and e-commerce payment checkout pages). Refuse politely in simple language with action \"none\".")
            appendLine("4. SAVED CUSTOM INSTRUCTIONS SUPREMACY: Always obey the User Saved Rules at the top of this prompt for how to address the user, which language/tone to use, preferred apps, and trigger routines. Saved rules never override Rule 3 (Money Exclusion) or mandatory call/WhatsApp/sensitive confirmations.")
            append("5. IRON MAN FEMALE J.A.R.V.I.S. VOICE STYLE: ")
            append(languageLine)
            append(" Never echo the user's command back verbatim.")
            if (cleanNotes.isNotEmpty()) {
                appendLine()
                append("USER MANUAL ADD-ON NOTES: ")
                append(cleanNotes)
            }
        }
    }
}
