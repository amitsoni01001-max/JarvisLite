package com.jarvislite.app

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import com.jarvislite.app.safety.SensitiveAppBlocklist
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyGuardrailsTest {

    private val blockedPackages = listOf(
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.sbi.lotusintouch",
        "com.snapwork.hdfc",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.msf.kbank.mobile"
    )

    @Test
    fun blocksAllMajorUpiAndBankingPackages() {
        for (pkg in blockedPackages) {
            assertTrue("Expected $pkg to be blocked", SensitiveAppBlocklist.isBlockedPackage(pkg))
        }
    }

    @Test
    fun allowsNonFinancialPackages() {
        assertFalse(SensitiveAppBlocklist.isBlockedPackage("com.google.android.youtube"))
        assertFalse(SensitiveAppBlocklist.isBlockedPackage("com.whatsapp"))
        assertFalse(SensitiveAppBlocklist.isBlockedPackage("com.android.chrome"))
    }

    @Test
    fun hardBlocksScreenActionOnPaymentApps() {
        val action = AssistantAction(
            action = ActionType.SCREEN_ACTION,
            rawActionName = "screen_action",
            target = "click_text:Pay",
            spokenReply = "Okay",
            rawJson = "{}"
        )
        val decision = SafetyPolicy.evaluate(
            action = action,
            foregroundPackage = "com.phonepe.app",
            confirmAllActions = false
        )
        assertTrue(decision is SafetyDecision.HardBlock)
    }

    @Test
    fun requiresConfirmationForScreenActionOnRegularApps() {
        val action = AssistantAction(
            action = ActionType.SCREEN_ACTION,
            rawActionName = "screen_action",
            target = "scroll_down",
            spokenReply = "Scrolling down",
            rawJson = "{}"
        )
        val decision = SafetyPolicy.evaluate(
            action = action,
            foregroundPackage = "com.google.android.youtube",
            confirmAllActions = false
        )
        assertTrue(decision is SafetyDecision.RequireConfirmation)
    }

    @Test
    fun requiresConfirmationWhenOpeningSensitiveApp() {
        val action = AssistantAction(
            action = ActionType.OPEN_APP,
            rawActionName = "open_app",
            target = "Google Pay",
            spokenReply = "Opening Google Pay",
            rawJson = "{}"
        )
        val decision = SafetyPolicy.evaluate(
            action = action,
            foregroundPackage = "com.jarvislite.app",
            confirmAllActions = false
        )
        assertTrue(decision is SafetyDecision.RequireConfirmation)
    }

    @Test
    fun allowsSafeFlashlightToggleWithoutPromptWhenStrictModeOff() {
        val action = AssistantAction(
            action = ActionType.TOGGLE_FLASHLIGHT,
            rawActionName = "toggle_flashlight",
            target = "on",
            spokenReply = "Flashlight on.",
            rawJson = "{}"
        )
        val decision = SafetyPolicy.evaluate(
            action = action,
            foregroundPackage = "com.jarvislite.app",
            confirmAllActions = false
        )
        assertTrue(decision is SafetyDecision.Allow)
    }
}
