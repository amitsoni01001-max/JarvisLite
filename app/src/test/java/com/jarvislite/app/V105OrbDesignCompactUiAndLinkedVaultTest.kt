package com.jarvislite.app

import com.jarvislite.app.model.LinkedAppDataVaultHelper
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppMatcher
import com.jarvislite.app.model.LinkedAppNotificationEntry
import com.jarvislite.app.model.LinkedAppScreenCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V105OrbDesignCompactUiAndLinkedVaultTest {

    @Test
    fun linkedAppItemHasBackwardCompatibleZeroOpenDefaults() {
        val item = LinkedAppItem(packageName = "com.example.shop", appName = "My Shop")
        assertTrue(item.syncNotifications)
        assertTrue(item.autoCacheOnVisit)
        assertEquals("", item.dataEndpointUrl)
        assertEquals("", item.dataEndpointHeader)
        assertFalse(item.isWebSource)

        val web = LinkedAppItem(packageName = "web:my_shop", appName = "My Shop API")
        assertTrue(web.isWebSource)
    }

    @Test
    fun endpointUrlValidatorAllowsOnlySafePublicHttpsAndBlocksSsrfOrPayments() {
        assertTrue(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://api.myshop.example/v1/status.json"))
        assertTrue(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://example.org/data?limit=5"))

        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("http://api.myshop.example/data"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://localhost/data"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://127.0.0.1/status"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://192.168.1.10/status"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://10.0.0.5/internal"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://172.16.4.2/internal"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://169.254.169.254/latest/meta-data"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://razorpay.com/checkout"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://netbanking.hdfcbank.com/login"))
        assertFalse(LinkedAppDataVaultHelper.isSafeDataEndpointUrl("https://user:pass@example.com/secret"))
    }

    @Test
    fun sanitizerMasksOtpsCardsCvvsAndPinsWhilePreservingNormalMessages() {
        val rawOtp = "Your OTP is 482910 for login. Order #5542 dispatched."
        val maskedOtp = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(rawOtp)
        assertFalse(maskedOtp.contains("482910"))
        assertTrue(maskedOtp.contains("[REDACTED]"))
        assertTrue(maskedOtp.contains("Order #5542 dispatched"))

        val leadingOtp = "739104 is your verification code for ExampleApp"
        val maskedLeading = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(leadingOtp)
        assertFalse(maskedLeading.contains("739104"))
        assertTrue(maskedLeading.contains("[REDACTED]"))

        val cardRaw = "Card 4532 1234 5678 9012 charged, CVV: 842, UPI PIN 1234"
        val maskedCard = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(cardRaw)
        assertFalse(maskedCard.contains("4532 1234 5678 9012"))
        assertTrue(maskedCard.contains("[CARD-REDACTED]"))
        assertFalse(maskedCard.contains("842"))
        assertFalse(maskedCard.contains("1234"))

        val cleanMsg = "Rahul: Kal 10 baje meeting hai aur 25 boxes deliver ho gaye."
        assertEquals(cleanMsg, LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(cleanMsg))
    }

    @Test
    fun parseHeaderLineAcceptsValidHeadersAndRejectsInjection() {
        assertEquals("Authorization" to "Bearer abc123", LinkedAppDataVaultHelper.parseHeaderLine("Authorization: Bearer abc123"))
        assertEquals("X-Api-Key" to "secret-key", LinkedAppDataVaultHelper.parseHeaderLine("  X-Api-Key : secret-key  "))
        assertNull(LinkedAppDataVaultHelper.parseHeaderLine("Authorization: bad\r\nX-Evil: 1"))
        assertNull(LinkedAppDataVaultHelper.parseHeaderLine("Host: evil.com"))
        assertNull(LinkedAppDataVaultHelper.parseHeaderLine("MalformedHeaderNoColon"))
        assertNull(LinkedAppDataVaultHelper.parseHeaderLine("EmptyVal:"))
    }

    @Test
    fun backgroundContextPromptCombinesEndpointNotificationsAndPassiveCache() {
        val now = 1_000_000L
        val app = LinkedAppItem(
            packageName = "com.example.shop",
            appName = "ShopBook",
            alias = "Meri Dukaan",
            usageNotes = "Daily sales",
            dataEndpointUrl = "https://api.example.com/stock.json"
        )
        val notifs = listOf(
            LinkedAppNotificationEntry(
                id = "n1",
                packageName = app.packageName,
                title = "Order Update",
                text = "Order #99 ready for dispatch",
                sender = "Warehouse",
                timestampMs = now - 120_000L,
                isActive = true
            )
        )
        val cache = LinkedAppScreenCache(
            packageName = app.packageName,
            summaryText = "Today Revenue: 42 items | Pending: 3",
            capturedAtMs = now - 300_000L
        )
        val ctx = LinkedAppDataVaultHelper.formatBackgroundContextForPrompt(
            app = app,
            notifications = notifs,
            screenCache = cache,
            endpointText = """{"stock":120}""",
            nowMs = now
        )
        assertTrue(ctx.contains("ZERO-OPEN LINKED APP DATA"))
        assertTrue(ctx.contains("""{"stock":120}"""))
        assertTrue(ctx.contains("Order #99 ready for dispatch"))
        assertTrue(ctx.contains("2m ago"))
        assertTrue(ctx.contains("Today Revenue: 42 items"))
        assertTrue(ctx.contains("5m ago"))
    }

    @Test
    fun zeroOpenBriefingAndExpandedVoiceReadQueriesWork() {
        assertTrue(LinkedAppDataVaultHelper.detectAllLinkedAppsBriefingRequest("mere sabhi linked apps ka update do"))
        assertTrue(LinkedAppDataVaultHelper.detectAllLinkedAppsBriefingRequest("All linked apps summary"))
        assertFalse(LinkedAppDataVaultHelper.detectAllLinkedAppsBriefingRequest("YouTube kholo"))

        assertTrue(LinkedAppDataVaultHelper.isExplicitOpenAndLiveReadRequest("ShopBook khol kar dekho"))
        assertTrue(LinkedAppDataVaultHelper.isExplicitOpenAndLiveReadRequest("open and read WhatsApp"))
        assertFalse(LinkedAppDataVaultHelper.isExplicitOpenAndLiveReadRequest("WhatsApp par naye message batao"))

        assertTrue(LinkedAppMatcher.isLinkablePackage("web:my_shop", "My Shop"))
        assertFalse(LinkedAppMatcher.isLinkablePackage("web:hdfc_bank", "HDFC Bank"))
        assertFalse(LinkedAppMatcher.isLinkablePackage("web:paytm", "Paytm Wallet"))

        val apps = listOf(
            LinkedAppItem(packageName = "com.whatsapp", appName = "WhatsApp", alias = "WhatsApp"),
            LinkedAppItem(packageName = "in.swiggy.android", appName = "Swiggy", alias = "Swiggy"),
            LinkedAppItem(packageName = "com.example.shop", appName = "ShopApp", alias = "Shop App")
        )
        assertNotNull(LinkedAppMatcher.detectReadInfoRequest("WhatsApp par naye message batao", apps))
        assertEquals("WhatsApp", LinkedAppMatcher.detectReadInfoRequest("WhatsApp par naye message batao", apps)?.first?.appName)
        assertEquals("Swiggy", LinkedAppMatcher.detectReadInfoRequest("Swiggy ka order status kya hai", apps)?.first?.appName)
        assertEquals("ShopApp", LinkedAppMatcher.detectReadInfoRequest("mere shop app ka data batao", apps)?.first?.appName)
    }
}
