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
    fun requiresConfirmationForClicksCallAndWhatsAppWhileAllowingSafeScroll() {
        val click = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "click_text:Subscribe", "Clicking", "{}")
        val scroll = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "scroll_down", "Scrolling", "{}")
        val back = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "go_back", "Going back", "{}")
        val call = AssistantAction(ActionType.MAKE_CALL, "make_call", "Mom", "Calling Mom", "{}")
        val wa = AssistantAction(ActionType.SEND_WHATSAPP, "send_whatsapp", "Rahul|Hi", "Messaging", "{}")

        assertTrue(SafetyPolicy.evaluate(click, "com.google.android.youtube", false) is SafetyDecision.RequireConfirmation)
        assertTrue(SafetyPolicy.evaluate(scroll, "com.google.android.youtube", false) is SafetyDecision.Allow)
        assertTrue(SafetyPolicy.evaluate(back, "com.google.android.youtube", false) is SafetyDecision.Allow)
        assertTrue(SafetyPolicy.evaluate(call, "com.jarvislite.app", false) is SafetyDecision.RequireConfirmation)
        assertTrue(SafetyPolicy.evaluate(wa, "com.jarvislite.app", false) is SafetyDecision.RequireConfirmation)
    }

    @Test
    fun hardBlocksEvenScrollInsideBlockedPaymentApps() {
        val scroll = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "scroll_down", "Scrolling", "{}")
        val decision = SafetyPolicy.evaluate(scroll, "com.phonepe.app", false)
        assertTrue(decision is SafetyDecision.HardBlock)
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
    fun requiresConfirmationOnlyWhenVoiceConfidenceIsLowForSafeApps() {
        val clearCam = AssistantAction(
            action = ActionType.OPEN_APP,
            rawActionName = "open_app",
            target = "Camera",
            spokenReply = "Opening Camera, sir.",
            rawJson = "{}",
            isLowConfidence = false
        )
        val unclearCam = clearCam.copy(isLowConfidence = true)

        assertTrue(SafetyPolicy.evaluate(clearCam, "com.jarvislite.app", false) is SafetyDecision.Allow)
        assertTrue(SafetyPolicy.evaluate(unclearCam, "com.jarvislite.app", false) is SafetyDecision.RequireConfirmation)
    }

    @Test
    fun allowsSafeFlashlightAndBatteryCheckWithoutPromptWhenStrictModeOff() {
        val torch = AssistantAction(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", "Flashlight on.", "{}")
        val battery = AssistantAction(ActionType.DEVICE_STATUS, "device_status", "battery", "Battery check", "{}")
        assertTrue(SafetyPolicy.evaluate(torch, "com.jarvislite.app", false) is SafetyDecision.Allow)
        assertTrue(SafetyPolicy.evaluate(battery, "com.jarvislite.app", false) is SafetyDecision.Allow)
    }

    @Test
    fun screenCastRespectsHardBlockAndSensitiveTargetsWhileAllowingSafeTaps() {
        val tap = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "tap_xy:500,500", "Tapping", "{}")
        val sensitiveFlagTap = tap.copy(isSensitiveScreenTarget = true)

        // Banking/UPI remains hard-blocked even when Live Screen Cast is ON.
        assertTrue(
            SafetyPolicy.evaluate(
                action = tap,
                foregroundPackage = "com.phonepe.app",
                confirmAllActions = false,
                screenCastEnabled = true,
                targetElementLabel = "Send"
            ) is SafetyDecision.HardBlock
        )

        // Non-sensitive tap on safe app runs directly when Live Screen Cast is ON.
        assertTrue(
            SafetyPolicy.evaluate(
                action = tap,
                foregroundPackage = "com.google.android.youtube",
                confirmAllActions = false,
                screenCastEnabled = true,
                targetElementLabel = "Like"
            ) is SafetyDecision.Allow
        )

        // Sensitive element label or Gemini sensitive_target flag ALWAYS asks confirmation.
        assertTrue(
            SafetyPolicy.evaluate(
                action = tap,
                foregroundPackage = "com.amazon.mShop.android.shopping",
                confirmAllActions = false,
                screenCastEnabled = true,
                targetElementLabel = "Buy Now"
            ) is SafetyDecision.RequireConfirmation
        )
        assertTrue(
            SafetyPolicy.evaluate(
                action = sensitiveFlagTap,
                foregroundPackage = "com.google.android.youtube",
                confirmAllActions = false,
                screenCastEnabled = true,
                targetElementLabel = "Confirm"
            ) is SafetyDecision.RequireConfirmation
        )

        // When Live Screen Cast is OFF, UI clicks/taps still require confirmation.
        val click = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "click_text:Subscribe", "Clicking", "{}")
        assertTrue(
            SafetyPolicy.evaluate(
                action = click,
                foregroundPackage = "com.google.android.youtube",
                confirmAllActions = false,
                screenCastEnabled = false
            ) is SafetyDecision.RequireConfirmation
        )
    }

    @Test
    fun hardBlocksScreenshotAndScreenRecordStartOnPaymentAppsButAllowsStop() {
        val shot = AssistantAction(ActionType.TAKE_SCREENSHOT, "take_screenshot", "", "Taking screenshot.", "{}")
        val recStart = AssistantAction(ActionType.SCREEN_RECORD, "screen_record", "start", "Starting recording.", "{}")
        val recStop = AssistantAction(ActionType.SCREEN_RECORD, "screen_record", "stop", "Stopping recording.", "{}")

        assertTrue(SafetyPolicy.evaluate(shot, "com.phonepe.app", false) is SafetyDecision.HardBlock)
        assertTrue(SafetyPolicy.evaluate(shot, "com.google.android.apps.nbu.paisa.user", false) is SafetyDecision.HardBlock)
        assertTrue(SafetyPolicy.evaluate(recStart, "com.sbi.lotusintouch", false) is SafetyDecision.HardBlock)
        assertTrue(SafetyPolicy.evaluate(recStart, "com.phonepe.app", false) is SafetyDecision.HardBlock)

        // Safe apps allow screenshot and recording start.
        assertTrue(SafetyPolicy.evaluate(shot, "com.google.android.youtube", false) is SafetyDecision.Allow)
        assertTrue(SafetyPolicy.evaluate(recStart, "com.google.android.youtube", false) is SafetyDecision.Allow)

        // Stopping an active recording MUST always be allowed, even on a banking app.
        assertTrue(SafetyPolicy.evaluate(recStop, "com.phonepe.app", false) is SafetyDecision.Allow)
    }
}
