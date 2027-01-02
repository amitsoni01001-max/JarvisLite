package com.jarvislite.app

import com.jarvislite.app.accessibility.ParsedScreenTarget
import com.jarvislite.app.accessibility.ScreenActionTargetParser
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.MultiStepCommandParser
import com.jarvislite.app.ai.ShortReplyFormatter
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppMatcher
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.PlannedStep
import com.jarvislite.app.model.TaskPlanFormatter
import com.jarvislite.app.model.TaskRunStatus
import com.jarvislite.app.model.TaskStepStatus
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V97UpgradeTest {

    @Test
    fun lockedRulesPersistAtTopAndIgnoreOptionalToggle() {
        val duplicateLocked = CustomInstructionItem(
            id = CustomInstructionFormatter.LOCKED_RULE_ADDRESS_ID,
            text = "Override attempt",
            enabled = false,
            locked = false
        )
        val userRules = (1..30).map { idx ->
            CustomInstructionItem(id = "u_$idx", text = "User custom rule $idx", enabled = true)
        }
        val ensured = CustomInstructionFormatter.ensureLockedRules(listOf(duplicateLocked) + userRules)
        assertEquals(CustomInstructionFormatter.MAX_RULES, ensured.size)
        assertTrue(ensured[0].locked)
        assertTrue(ensured[1].locked)
        assertTrue(ensured[0].enabled)
        assertTrue(ensured[1].enabled)
        assertEquals(CustomInstructionFormatter.LOCKED_RULE_ADDRESS_ID, ensured[0].id)
        assertEquals(CustomInstructionFormatter.LOCKED_RULE_PERSONA_ID, ensured[1].id)
        assertFalse(ensured[2].locked)
        assertEquals("User custom rule 1", ensured[2].text)

        // Even when global optional toggle is OFF, locked built-in rules remain active in prompt & reminder
        val unlockedDisabled = CustomInstructionItem(id = "u_off", text = "Speak Punjabi only", enabled = true)
        val prompt = CustomInstructionFormatter.formatForPrompt(ensured.take(2) + unlockedDisabled, enabled = false)
        assertTrue(prompt.contains("Boss"))
        assertTrue(prompt.contains("Mr. Amit"))
        assertFalse(prompt.contains("Speak Punjabi only"))

        val reminder = CustomInstructionFormatter.formatTurnReminder(
            ensured.take(2) + unlockedDisabled,
            enabled = false,
            suggestedHonorific = "मिस्टर अमित"
        )
        assertTrue(reminder.contains("मिस्टर अमित"))
        assertFalse(reminder.contains("Speak Punjabi only"))
    }

    @Test
    fun dynamicHonorificRotatesAndUnlockedSingleNameOverrides() {
        val lockedOnly = CustomInstructionFormatter.LOCKED_BUILTIN_RULES
        val hi0 = CustomInstructionFormatter.pickDynamicHonorific(lockedOnly, enabled = true, localeTag = "hi-IN", turnCounter = 0, hourOfDay = 0)
        val hi1 = CustomInstructionFormatter.pickDynamicHonorific(lockedOnly, enabled = true, localeTag = "hi-IN", turnCounter = 1, hourOfDay = 0)
        val hi2 = CustomInstructionFormatter.pickDynamicHonorific(lockedOnly, enabled = true, localeTag = "hi-IN", turnCounter = 2, hourOfDay = 0)
        assertEquals(setOf("बॉस", "सर", "मिस्टर अमित"), setOf(hi0, hi1, hi2))

        val en0 = CustomInstructionFormatter.pickDynamicHonorific(lockedOnly, enabled = true, localeTag = "en-IN", turnCounter = 0, hourOfDay = 0)
        val en1 = CustomInstructionFormatter.pickDynamicHonorific(lockedOnly, enabled = true, localeTag = "en-IN", turnCounter = 1, hourOfDay = 0)
        val en2 = CustomInstructionFormatter.pickDynamicHonorific(lockedOnly, enabled = true, localeTag = "en-IN", turnCounter = 2, hourOfDay = 0)
        assertEquals(setOf("Boss", "Sir", "Mr. Amit"), setOf(en0, en1, en2))

        val overrideRule = CustomInstructionItem(id = "u1", text = "Call me Captain", enabled = true)
        assertEquals(
            "Captain",
            CustomInstructionFormatter.pickDynamicHonorific(lockedOnly + overrideRule, enabled = true, localeTag = "en-IN", turnCounter = 1, hourOfDay = 0)
        )

        // applyNaturalAddress must not double-prefix when a rotated honorific is already present
        assertEquals("Boss, Torch ON ho gaya.", ShortReplyFormatter.applyNaturalAddress("Boss, Torch ON ho gaya.", "Sir"))
        assertEquals("मिस्टर अमित, done.", ShortReplyFormatter.applyNaturalAddress("done.", "मिस्टर अमित"))
    }

    @Test
    fun ruleMayAffectCommandIgnoresLockedBuiltinsAndCatchesUnlockedRules() {
        val openAction = AssistantAction(action = ActionType.OPEN_APP, rawActionName = "open_app", target = "YouTube", spokenReply = "", rawJson = "{}")
        assertFalse(
            CustomInstructionFormatter.ruleMayAffectCommand(
                CustomInstructionFormatter.LOCKED_BUILTIN_RULES,
                enabled = true,
                command = "youtube kholo",
                localAction = openAction
            )
        )

        val overrideMusic = CustomInstructionItem(id = "u1", text = "Gaana ke liye hamesha Spotify use karo", enabled = true)
        val ytAction = AssistantAction(action = ActionType.PLAY_YOUTUBE, rawActionName = "play_youtube", target = "song", spokenReply = "", rawJson = "{}")
        assertTrue(
            CustomInstructionFormatter.ruleMayAffectCommand(
                CustomInstructionFormatter.LOCKED_BUILTIN_RULES + overrideMusic,
                enabled = true,
                command = "gaana bajao",
                localAction = ytAction
            )
        )

        val customTone = CustomInstructionItem(id = "u2", text = "Har jawab me emoji mat lagao", enabled = true)
        assertTrue(
            CustomInstructionFormatter.ruleMayAffectCommand(
                CustomInstructionFormatter.LOCKED_BUILTIN_RULES + customTone,
                enabled = true,
                command = "torch on karo",
                localAction = AssistantAction(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", "", "{}")
            )
        )
    }

    @Test
    fun linkedAppMatcherBlocksFinancialAppsAndSupportsAliasesAndReadInfo() {
        assertFalse(LinkedAppMatcher.isLinkablePackage("com.phonepe.app", "PhonePe"))
        assertFalse(LinkedAppMatcher.isLinkablePackage("com.google.android.apps.nbu.paisa.user", "Google Pay"))
        assertFalse(LinkedAppMatcher.isLinkablePackage("net.one97.paytm", "Paytm"))
        assertFalse(LinkedAppMatcher.isLinkablePackage("com.jarvislite.app", "JarvisLite"))
        assertFalse(LinkedAppMatcher.isLinkablePackage("com.example.custom", "HDFC Banking"))
        assertTrue(LinkedAppMatcher.isLinkablePackage("com.example.shopbook", "ShopBook"))

        val shopApp = LinkedAppItem(
            packageName = "com.example.shopbook",
            appName = "ShopBook",
            alias = "Meri Dukaan",
            allowReadInfo = true,
            allowControl = true,
            usageNotes = "Check daily stock",
            enabled = true
        )
        val list = listOf(shopApp)
        assertEquals(shopApp, LinkedAppMatcher.findLinkedApp("pkg:com.example.shopbook", list))
        assertEquals(shopApp, LinkedAppMatcher.findLinkedApp("meri dukaan kholo", list))
        assertEquals(shopApp, LinkedAppMatcher.findLinkedApp("shopbook open karo", list))
        assertEquals(shopApp, LinkedAppMatcher.findLinkedApp("mera app kholo", list))

        val readReq = LinkedAppMatcher.detectReadInfoRequest("meri dukaan se aaj ki jankari lo", list)
        assertNotNull(readReq)
        assertEquals(shopApp, readReq?.first)

        assertNull(LinkedAppMatcher.detectReadInfoRequest("meri dukaan kholo", list))

        val prompt = LinkedAppMatcher.formatForPrompt(list)
        assertTrue(prompt.contains("pkg:com.example.shopbook"))
        assertTrue(prompt.contains("[READ_INFO: YES, CONTROL: YES]"))
        assertTrue(prompt.contains("read_screen:"))
    }

    @Test
    fun orbHudConfigClampsOpacityTogglesBuiltInsAndCapsCustomButtons() {
        val base = OrbHudConfig(opacityPercent = 10)
        assertEquals(OrbHudConfig.MIN_OPACITY_PERCENT, base.sanitized().opacityPercent)
        assertEquals(OrbHudConfig.MAX_OPACITY_PERCENT, base.withOpacity(150).opacityPercent)

        val panelAlphaMin = base.withOpacity(45).computePanelBgAlpha()
        val panelAlphaMax = base.withOpacity(95).computePanelBgAlpha()
        val btnAlphaMin = base.withOpacity(45).computeButtonBgAlpha()
        val btnAlphaMax = base.withOpacity(95).computeButtonBgAlpha()
        assertTrue(panelAlphaMin in 0..255 && panelAlphaMax in 0..255 && panelAlphaMax > panelAlphaMin)
        assertTrue(btnAlphaMin in 0..255 && btnAlphaMax in 0..255 && btnAlphaMax > btnAlphaMin)

        assertFalse(base.isBuiltInEnabled(OrbHudButtonId.TORCH))
        val toggledOn = base.toggleBuiltIn(OrbHudButtonId.TORCH)
        assertTrue(toggledOn.isBuiltInEnabled(OrbHudButtonId.TORCH))
        val toggledOff = toggledOn.toggleBuiltIn(OrbHudButtonId.TORCH)
        assertFalse(toggledOff.isBuiltInEnabled(OrbHudButtonId.TORCH))

        var cfg = OrbHudConfig()
        for (i in 1..15) {
            cfg = cfg.addCustomButton(
                label = "Btn $i",
                command = "open app $i",
                idGen = { "btn_$i" }
            )
        }
        assertEquals(OrbHudConfig.MAX_CUSTOM_BUTTONS, cfg.customButtons.size)
        assertEquals("btn_15", cfg.customButtons.last().id)
        val afterRemove = cfg.removeCustomButton("btn_15")
        assertEquals(OrbHudConfig.MAX_CUSTOM_BUTTONS - 1, afterRemove.customButtons.size)
    }

    @Test
    fun taskReliabilityHelpersDetectParticiplesReadScreenSafetyAndRetrySkip() {
        assertTrue(MultiStepCommandParser.looksMultiStep("YouTube khol kar Arijit search karo"))
        assertTrue(MultiStepCommandParser.looksMultiStep("mera app me ja kar data dekho"))
        assertTrue(MultiStepCommandParser.looksMultiStep("सेटिंग्स खोलकर स्क्रीनशॉट लो"))

        val parsed = ScreenActionTargetParser.parse("read_screen:aaj ka status")
        assertEquals(ParsedScreenTarget.ReadScreen("aaj ka status"), parsed)
        assertTrue(ScreenActionTargetParser.isSafeNavigation(parsed))

        val readAction = AssistantAction(
            action = ActionType.SCREEN_ACTION,
            rawActionName = "screen_action",
            target = "read_screen:status",
            spokenReply = "",
            rawJson = "{}"
        )
        val blockedBank = SafetyPolicy.evaluate(
            action = readAction,
            foregroundPackage = "com.phonepe.app",
            confirmAllActions = false,
            screenCastEnabled = true
        )
        assertTrue(blockedBank is SafetyDecision.HardBlock)

        val blockedSite = SafetyPolicy.evaluate(
            action = readAction,
            foregroundPackage = "com.android.chrome",
            confirmAllActions = false,
            screenCastEnabled = true,
            blockedPaymentSiteLabel = "razorpay.com"
        )
        assertTrue(blockedSite is SafetyDecision.HardBlock)

        val allowedPersonal = SafetyPolicy.evaluate(
            action = readAction,
            foregroundPackage = "com.example.shopbook",
            confirmAllActions = false,
            screenCastEnabled = true
        )
        assertTrue(allowedPersonal is SafetyDecision.Allow)

        // Retry / Skip helpers restore subsequent steps cleanly
        val steps = listOf(
            PlannedStep(ActionType.OPEN_APP, "open_app", "pkg:com.example.shopbook", ""),
            PlannedStep(ActionType.SCREEN_ACTION, "screen_action", "click_text:Report", ""),
            PlannedStep(ActionType.SCREEN_ACTION, "screen_action", "read_screen:today", "")
        )
        var plan = TaskPlanFormatter.createPlanning(1L, "Check report", "hi-IN", 10L)
        plan = TaskPlanFormatter.populatePlan(plan, "Check report", steps, "hi-IN")
        plan = TaskPlanFormatter.markStepCompleted(plan, 1, "Opened")
        plan = TaskPlanFormatter.markStepFailed(plan, 2, "Button not found", 20L)
        assertEquals(TaskRunStatus.FAILED, plan.status)
        assertEquals(TaskStepStatus.SKIPPED, plan.steps[2].status)

        val retried = TaskPlanFormatter.prepareRetryFromStep(plan, 2)
        assertEquals(TaskRunStatus.RUNNING, retried.status)
        assertEquals(TaskStepStatus.COMPLETED, retried.steps[0].status)
        assertEquals(TaskStepStatus.PENDING, retried.steps[1].status)
        assertEquals(TaskStepStatus.PENDING, retried.steps[2].status)

        val skipped = TaskPlanFormatter.prepareSkipFailedStep(plan, 2)
        assertEquals(TaskRunStatus.RUNNING, skipped.status)
        assertEquals(TaskStepStatus.SKIPPED, skipped.steps[1].status)
        assertEquals(TaskStepStatus.PENDING, skipped.steps[2].status)
        assertEquals(3, skipped.currentStepNumber)

        val formattedRead = TaskPlanFormatter.formatStepTitle(steps[2], "hi-IN")
        assertTrue(formattedRead.contains("today"))
    }
}
