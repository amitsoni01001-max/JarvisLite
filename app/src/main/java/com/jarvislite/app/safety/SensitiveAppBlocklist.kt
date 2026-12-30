package com.jarvislite.app.safety

/**
 * Hardcoded blocklist of payment, UPI, investment, and banking applications.
 * When any package on this list is in the foreground, MyControlAccessibilityService
 * MUST immediately ignore all screen reading and click actions.
 */
object SensitiveAppBlocklist {

    val BLOCKED_PACKAGES: Map<String, String> = linkedMapOf(
        // UPI & Payment apps
        "com.phonepe.app" to "PhonePe",
        "com.phonepe.app.business" to "PhonePe Business",
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.google.android.apps.walletnfcrel" to "Google Wallet",
        "net.one97.paytm" to "Paytm",
        "com.paytm.business" to "Paytm Business",
        "com.paytmmoney" to "Paytm Money",
        "in.org.npci.upiapp" to "BHIM UPI",
        "com.dreamplug.androidapp" to "CRED",
        "com.bharatpe.app" to "BharatPe",
        "com.mobikwik_new" to "MobiKwik",
        "com.freecharge.android" to "Freecharge",
        "com.nextbillion.groww" to "Groww",
        "com.zerodha.kite3" to "Zerodha Kite",

        // Major Indian banking apps
        "com.sbi.lotusintouch" to "SBI YONO",
        "com.sbi.SBIFreedomPlus" to "SBI YONO Lite",
        "com.sbi.upi" to "BHIM SBI Pay",
        "com.snapwork.hdfc" to "HDFC Bank",
        "com.hdfcbank.payzapp" to "HDFC PayZapp",
        "com.csam.icici.bank.imobile" to "ICICI iMobile Pay",
        "com.axis.mobile" to "Axis Mobile",
        "com.msf.kbank.mobile" to "Kotak Mobile Banking",
        "com.kotak811mobilebankingapp.instantsavingsupiloan" to "Kotak811",
        "com.bankofbaroda.mconnect" to "bob World (Bank of Baroda)",
        "com.Version1" to "PNB One",
        "com.canarabank.mobility" to "Canara ai1",
        "com.infrasoft.uboi" to "Union Bank Vyom",
        "com.idfcfirstbank.optimus" to "IDFC FIRST Bank",
        "com.fss.indus" to "IndusMobile",
        "com.rblbank.mobank" to "RBL MoBank"
    )

    private val BLOCKED_PACKAGE_KEYWORDS = listOf(
        "phonepe",
        "paytm",
        "paisa",
        ".upi",
        "upiapp",
        "bhim",
        "banking",
        "mobilebank",
        "netbanking",
        "hdfc",
        "icici",
        "kotak",
        "axis.mobile",
        "sbi."
    )

    private val SENSITIVE_APP_NAME_KEYWORDS = listOf(
        "phonepe",
        "phone pe",
        "gpay",
        "g pay",
        "google pay",
        "googlepay",
        "paytm",
        "bhim",
        "upi",
        "cred",
        "bharatpe",
        "mobikwik",
        "freecharge",
        "groww",
        "zerodha",
        "kite",
        "bank",
        "banking",
        "yono",
        "sbi",
        "hdfc",
        "icici",
        "axis",
        "kotak",
        "baroda",
        "pnb",
        "canara",
        "indusind",
        "idfc",
        "rbl",
        "payzapp",
        "imobile",
        "razorpay",
        "payu",
        "billdesk",
        "ccavenue",
        "cashfree",
        "netbanking",
        "paypal",
        "stripe",
        "settings",
        "phone",
        "dialer",
        "messages"
    )

    val BROWSER_PACKAGES: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.microsoft.emmx",
        "com.brave.browser",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.sec.android.app.sbrowser",
        "com.mi.globalbrowser",
        "com.android.browser",
        "com.duckduckgo.mobile.android",
        "com.kiwibrowser.browser",
        "com.vivaldi.browser",
        "com.UCMobile.intl",
        "com.heytap.browser",
        "com.vivo.browser",
        "com.coloros.browser"
    )

    val BLOCKED_PAYMENT_SITE_DOMAINS: Map<String, String> = linkedMapOf(
        "razorpay.com" to "Razorpay",
        "payu.in" to "PayU",
        "payubiz.in" to "PayU",
        "billdesk.com" to "BillDesk",
        "ccavenue.com" to "CCAvenue",
        "cashfree.com" to "Cashfree",
        "instamojo.com" to "Instamojo",
        "stripe.com" to "Stripe",
        "paypal.com" to "PayPal",
        "juspay.in" to "Juspay",
        "easebuzz.in" to "Easebuzz",
        "paytm.com" to "Paytm",
        "paytm.in" to "Paytm",
        "phonepe.com" to "PhonePe",
        "pay.google.com" to "Google Pay",
        "npci.org.in" to "NPCI",
        "bhimupi.org.in" to "BHIM UPI",
        "bharatpe.com" to "BharatPe",
        "mobikwik.com" to "MobiKwik",
        "freecharge.in" to "Freecharge",
        "cred.club" to "CRED",
        "amazonpay.in" to "Amazon Pay",
        "onlinesbi.sbi" to "SBI NetBanking",
        "sbi.co.in" to "SBI",
        "hdfcbank.com" to "HDFC Bank",
        "icicibank.com" to "ICICI Bank",
        "axisbank.com" to "Axis Bank",
        "kotak.com" to "Kotak Bank",
        "pnbindia.in" to "PNB",
        "netpnb.com" to "PNB NetBanking",
        "bankofbaroda.in" to "Bank of Baroda",
        "bobibanking.com" to "BoB NetBanking",
        "canarabank.com" to "Canara Bank",
        "unionbankofindia.co.in" to "Union Bank",
        "idfcfirstbank.com" to "IDFC FIRST Bank",
        "indusind.com" to "IndusInd Bank",
        "rblbank.com" to "RBL Bank",
        "yesbank.in" to "YES Bank",
        "federalbank.co.in" to "Federal Bank",
        "bandhanbank.com" to "Bandhan Bank",
        "zerodha.com" to "Zerodha",
        "groww.in" to "Groww",
        "upstox.com" to "Upstox",
        "angelone.in" to "Angel One",
        "incometax.gov.in" to "Income Tax Portal",
        "epfindia.gov.in" to "EPFO Portal"
    )

    private val BLOCKED_PAYMENT_URL_PATH_KEYWORDS = listOf(
        "/checkout",
        "/payment",
        "/payments",
        "/pay/",
        "/upi",
        "/netbanking",
        "/ibanking",
        "/fundtransfer",
        "/securepay",
        "/payselect",
        "/billing/pay",
        "/gateway",
        "/3dsecure"
    )

    private val BLOCKED_PAYMENT_PAGE_SIGNALS = listOf(
        "enter upi pin",
        "upi pin",
        "enter cvv",
        "cvv / cvc",
        "debit card number",
        "credit card number",
        "enter card number",
        "net banking",
        "netbanking",
        "payment gateway",
        "complete your payment",
        "proceed to pay",
        "pay securely",
        "select payment method",
        "choose payment option",
        "powered by razorpay",
        "razorpay trusted",
        "billdesk payment",
        "payu payment",
        "paytm payment",
        "authorize payment",
        "confirm payment"
    )

    private val HOST_VALID_REGEX = Regex("^[a-z0-9.-]+\\.[a-z]{2,}$")

    fun isBrowserPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return packageName.trim().lowercase() in BROWSER_PACKAGES
    }

    fun isBlockedPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val normalized = packageName.trim().lowercase()
        if (BLOCKED_PACKAGES.keys.any { it.lowercase() == normalized }) {
            return true
        }
        return BLOCKED_PACKAGE_KEYWORDS.any { keyword -> normalized.contains(keyword) }
    }

    fun describeBlockedPackage(packageName: String?): String {
        if (packageName.isNullOrBlank()) return "Unknown sensitive app"
        val normalized = packageName.trim().lowercase()
        val exact = BLOCKED_PACKAGES.entries.firstOrNull { it.key.lowercase() == normalized }
        if (exact != null) {
            return "${exact.value} (${exact.key})"
        }
        return "Protected financial app ($packageName)"
    }

    fun isBlockedPaymentUrl(rawUrlOrHost: String?): Boolean {
        return describeBlockedPaymentUrl(rawUrlOrHost) != null
    }

    fun describeBlockedPaymentUrl(rawUrlOrHost: String?): String? {
        if (rawUrlOrHost.isNullOrBlank()) return null
        val trimmed = rawUrlOrHost.trim().lowercase()
        if (trimmed.any { it.isWhitespace() } || !trimmed.contains('.')) return null

        val withoutScheme = trimmed.substringAfter("://", trimmed)
        val withoutQuery = withoutScheme.substringBefore('?').substringBefore('#')
        val authority = withoutQuery.substringBefore('/')
        val host = authority.substringAfterLast('@').substringBefore(':').trim('.')
        if (!HOST_VALID_REGEX.matches(host)) return null

        val path = if (withoutQuery.contains('/')) {
            "/" + withoutQuery.substringAfter('/')
        } else {
            ""
        }

        val matchedDomain = BLOCKED_PAYMENT_SITE_DOMAINS.entries.firstOrNull { (domain, _) ->
            host == domain || host.endsWith(".$domain")
        }
        if (matchedDomain != null) {
            return "Payment/Banking site (${matchedDomain.value})"
        }

        val matchedPath = BLOCKED_PAYMENT_URL_PATH_KEYWORDS.firstOrNull { kw ->
            path.contains(kw) || (kw == "/pay/" && path.endsWith("/pay"))
        }
        if (matchedPath != null) {
            return "Payment checkout page ($host)"
        }
        return null
    }

    fun detectBlockedPaymentSiteInTexts(texts: Iterable<String>): String? {
        val cleaned = mutableListOf<String>()
        for (raw in texts) {
            val t = raw.trim()
            if (t.isEmpty()) continue
            val urlHit = describeBlockedPaymentUrl(t)
            if (urlHit != null) return urlHit
            cleaned.add(t.lowercase())
        }
        for (lower in cleaned) {
            val matchedSignal = BLOCKED_PAYMENT_PAGE_SIGNALS.firstOrNull { signal ->
                lower.contains(signal)
            }
            if (matchedSignal != null) {
                return "Payment checkout page ($matchedSignal)"
            }
        }
        return null
    }

    fun isSensitiveAppName(appName: String): Boolean {
        val normalized = appName.trim().lowercase()
        if (normalized.isEmpty()) return false
        return SENSITIVE_APP_NAME_KEYWORDS.any { keyword -> normalized.contains(keyword) }
    }

    fun displayList(): List<Pair<String, String>> {
        return BLOCKED_PACKAGES.entries.map { it.value to it.key }
    }
}
