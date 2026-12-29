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
        "settings",
        "phone",
        "dialer",
        "messages"
    )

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

    fun isSensitiveAppName(appName: String): Boolean {
        val normalized = appName.trim().lowercase()
        if (normalized.isEmpty()) return false
        return SENSITIVE_APP_NAME_KEYWORDS.any { keyword -> normalized.contains(keyword) }
    }

    fun displayList(): List<Pair<String, String>> {
        return BLOCKED_PACKAGES.entries.map { it.value to it.key }
    }
}
