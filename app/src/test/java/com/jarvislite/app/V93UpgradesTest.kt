package com.jarvislite.app

import com.jarvislite.app.ai.ActionParser
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.JarvisOperatingManual
import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.ai.MultiStepCommandParser
import com.jarvislite.app.ai.PreferredSpeechLanguage
import com.jarvislite.app.ai.ShortReplyFormatter
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.PlannedStep
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import com.jarvislite.app.safety.SensitiveAppBlocklist
import com.jarvislite.app.voice.VoiceprintEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V93UpgradesTest {

    @Test
    fun parsesFourStepCommandIncludingMergedTypingSubmit() {
        val cmd = "Pehle torch on karo, phir volume 50 percent karo, phir YouTube kholo, phir Search me Arijit likho aur search karo"
        val parsed = MultiStepCommandParser.parse(cmd)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.steps.size)
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, parsed.steps[0].action)
        assertEquals("on", parsed.steps[0].target)
        assertEquals(ActionType.ADJUST_VOLUME, parsed.steps[1].action)
        assertEquals("set:50", parsed.steps[1].target)
        assertEquals(ActionType.OPEN_APP, parsed.steps[2].action)
        assertEquals("youtube", parsed.steps[2].target.lowercase())
        assertEquals(2400L, parsed.steps[2].delayAfterMs)
        assertEquals(ActionType.SCREEN_ACTION, parsed.steps[3].action)
        assertEquals("type_into_label:Search|Arijit|enter", parsed.steps[3].target)
    }

    @Test
    fun parsesMultiClauseReversedSePehleAndNumberedSequence() {
        val reversed = MultiStepCommandParser.parse(
            "YouTube kholne se pehle torch on karo aur volume 50 percent karo"
        )
        assertNotNull(reversed)
        assertEquals(3, reversed!!.steps.size)
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, reversed.steps[0].action)
        assertEquals(ActionType.ADJUST_VOLUME, reversed.steps[1].action)
        assertEquals("set:50", reversed.steps[1].target)
        assertEquals(ActionType.OPEN_APP, reversed.steps[2].action)

        val numbered = MultiStepCommandParser.parse("1. torch on karo 2. volume down 3. camera kholo")
        assertNotNull(numbered)
        assertEquals(3, numbered!!.steps.size)
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, numbered.steps[0].action)
        assertEquals(ActionType.ADJUST_VOLUME, numbered.steps[1].action)
        assertEquals(ActionType.OPEN_APP, numbered.steps[2].action)
        assertEquals("camera", numbered.steps[2].target.lowercase())
    }

    @Test
    fun actionParserSupportsMoreThanSixStepsUpToTwelve() {
        val stepsJson = (1..8).joinToString(",") { idx ->
            val act = if (idx % 2 == 1) "toggle_flashlight" else "adjust_volume"
            val tgt = if (idx % 2 == 1) "on" else "up"
            """{"action":"$act","target":"$tgt","delay_ms":500}"""
        }
        val payload = """{"action":"none","target":"","spoken_reply":"Done","steps":[$stepsJson]}"""
        val parsed = ActionParser.parseActionJson(payload).getOrThrow()
        assertEquals(8, parsed.steps.size)
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, parsed.action)
    }

    @Test
    fun detectsAndStripsExpandedAndFuzzyWakeWordVariants() {
        assertTrue(VoiceprintEngine.containsWakeWord("Hai Jarvis torch on karo"))
        assertTrue(VoiceprintEngine.containsWakeWord("हाय जार्विस यूट्यूब खोलो"))
        assertTrue(VoiceprintEngine.containsWakeWord("Jervis volume kam karo"))
        assertTrue(VoiceprintEngine.containsWakeWord("Hey Jarvus torch on"))
        assertFalse(VoiceprintEngine.containsWakeWord("customer service call"))

        assertEquals("torch on karo", VoiceprintEngine.extractCommandAfterWakeWord("Hai Jarvis torch on karo"))
        assertEquals("यूट्यूब खोलो", VoiceprintEngine.extractCommandAfterWakeWord("हाय जार्विस यूट्यूब खोलो"))
        assertEquals("volume kam karo", VoiceprintEngine.extractCommandAfterWakeWord("Jervis volume kam karo"))
        assertEquals("torch on", VoiceprintEngine.extractCommandAfterWakeWord("Hey Jarvus torch on"))
    }

    @Test
    fun operatingManualPromptHonorsToggleAndCustomNotes() {
        assertEquals("", JarvisOperatingManual.buildPromptBlock(enabled = false, customNotes = "Extra"))

        val activePrompt = JarvisOperatingManual.buildPromptBlock(
            enabled = true,
            customNotes = "Subah alarm ke baad weather batao",
            localeTag = "hi-IN"
        )
        assertTrue(activePrompt.contains("max 12"))
        assertTrue(activePrompt.contains("FULL NON-FINANCIAL DEVICE & SCREEN CONTROL"))
        assertTrue(activePrompt.contains("ABSOLUTE MONEY, BANKING & PAYMENT SITE EXCLUSION"))
        assertTrue(activePrompt.contains("Subah alarm ke baad weather batao"))
    }

    @Test
    fun paymentSiteShieldBlocksPaymentSitesWithoutFalsePositives() {
        assertTrue(SensitiveAppBlocklist.isBlockedPaymentUrl("https://checkout.razorpay.com/v1/checkout.js"))
        assertTrue(SensitiveAppBlocklist.isBlockedPaymentUrl("onlinesbi.sbi/retail/login"))
        assertTrue(SensitiveAppBlocklist.isBlockedPaymentUrl("netbanking.hdfcbank.com"))
        assertTrue(SensitiveAppBlocklist.isBlockedPaymentUrl("https://www.flipkart.com/checkout/init"))
        assertNotNull(SensitiveAppBlocklist.detectBlockedPaymentSiteInTexts(listOf("Please enter CVV to proceed")))
        assertNotNull(SensitiveAppBlocklist.detectBlockedPaymentSiteInTexts(listOf("Enter UPI PIN")))

        // Zero false positives on regular sites & Google searches mentioning bank names
        assertFalse(SensitiveAppBlocklist.isBlockedPaymentUrl("https://www.youtube.com/watch?v=123"))
        assertFalse(SensitiveAppBlocklist.isBlockedPaymentUrl("https://www.google.com/search?q=sbi+share+price"))
        assertNull(SensitiveAppBlocklist.detectBlockedPaymentSiteInTexts(listOf("YouTube", "Subscribe", "Arijit Singh")))
    }

    @Test
    fun safetyPolicyHardBlocksPaymentSitesAndAllowsNonSensitiveManualControl() {
        val tapSubscribe = AssistantAction(
            action = ActionType.SCREEN_ACTION,
            rawActionName = "screen_action",
            target = "click_text:Subscribe",
            spokenReply = "Tapped",
            rawJson = "{}"
        )
        val shot = AssistantAction(
            action = ActionType.TAKE_SCREENSHOT,
            rawActionName = "take_screenshot",
            target = "",
            spokenReply = "Screenshot",
            rawJson = "{}"
        )

        // Hard block on payment website even with full control + Screen Cast ON
        assertTrue(
            SafetyPolicy.evaluate(
                action = tapSubscribe,
                foregroundPackage = "com.android.chrome",
                confirmAllActions = false,
                screenCastEnabled = true,
                operatingManualFullControl = true,
                blockedPaymentSiteLabel = "Payment/Banking site (Razorpay)"
            ) is SafetyDecision.HardBlock
        )
        assertTrue(
            SafetyPolicy.evaluate(
                action = shot,
                foregroundPackage = "com.android.chrome",
                confirmAllActions = false,
                screenCastEnabled = true,
                operatingManualFullControl = true,
                blockedPaymentSiteLabel = "Payment checkout page (enter cvv)"
            ) is SafetyDecision.HardBlock
        )

        // Non-sensitive click runs cleanly when Operating Manual Full Control is ON
        assertTrue(
            SafetyPolicy.evaluate(
                action = tapSubscribe,
                foregroundPackage = "com.google.android.youtube",
                confirmAllActions = false,
                screenCastEnabled = false,
                operatingManualFullControl = true
            ) is SafetyDecision.Allow
        )

        // When both Operating Manual and Screen Cast are OFF, click asks confirmation
        assertTrue(
            SafetyPolicy.evaluate(
                action = tapSubscribe,
                foregroundPackage = "com.google.android.youtube",
                confirmAllActions = false,
                screenCastEnabled = false,
                operatingManualFullControl = false
            ) is SafetyDecision.RequireConfirmation
        )
    }

    @Test
    fun customInstructionsExtractionReminderAndRoutingWorkStrictly() {
        val rules = listOf(
            CustomInstructionItem("1", "Mujhe hamesha Amit ji bol kar address karo", enabled = true),
            CustomInstructionItem("2", "Hamesha saral Hindi me jawab do", enabled = true)
        )
        assertEquals("Amit ji", CustomInstructionFormatter.extractPreferredAddressName(rules, enabled = true))
        assertEquals(
            PreferredSpeechLanguage.HINDI_DEVANAGARI,
            CustomInstructionFormatter.extractPreferredLanguage(rules, enabled = true)
        )
        val reminder = CustomInstructionFormatter.formatTurnReminder(rules, enabled = true)
        assertTrue(reminder.contains("OBEY USER SAVED RULES STRICTLY"))
        assertTrue(reminder.contains("Amit ji"))

        val devanagariRule = listOf(CustomInstructionItem("d", "मुझे अमित जी बोलो", enabled = true))
        assertEquals("अमित जी", CustomInstructionFormatter.extractPreferredAddressName(devanagariRule, enabled = true))

        val engRule = listOf(CustomInstructionItem("e", "Always reply only English", enabled = true))
        assertEquals(PreferredSpeechLanguage.ENGLISH, CustomInstructionFormatter.extractPreferredLanguage(engRule, enabled = true))

        val conditionalRule = listOf(
            CustomInstructionItem("c", "Jab main office mode bolun to volume mute karo", enabled = true)
        )
        val volAction = LocalCommandParser.parse("volume down")
        assertTrue(
            CustomInstructionFormatter.ruleMayAffectCommand(conditionalRule, true, "volume down", volAction)
        )

        val personaRule = listOf(
            CustomInstructionItem("p", "Har jawab me Jai Hind bolo", enabled = true)
        )
        assertTrue(
            CustomInstructionFormatter.ruleMayAffectCommand(personaRule, true, "torch on", LocalCommandParser.parse("torch on"))
        )
    }

    @Test
    fun naturalSpokenFormatterProducesSimpleHindiAndEnglishReplies() {
        val hiTorch = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.TOGGLE_FLASHLIGHT,
            target = "on",
            fallbackReply = "Torch ON.",
            localeTag = "hi-IN",
            preferredAddress = "Amit ji"
        )
        assertTrue(hiTorch.contains("टॉर्च चालू"))
        assertTrue(hiTorch.contains("Amit ji"))

        val enTorch = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.TOGGLE_FLASHLIGHT,
            target = "on",
            fallbackReply = "Torch ON.",
            localeTag = "en-IN"
        )
        assertTrue(enTorch.contains("Torch is on") && enTorch.contains("Sir"))

        val hiMulti = ShortReplyFormatter.formatNaturalMultiStepSummary(
            completedSteps = listOf(
                PlannedStep(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", ""),
                PlannedStep(ActionType.ADJUST_VOLUME, "adjust_volume", "set:50", ""),
                PlannedStep(ActionType.OPEN_APP, "open_app", "YouTube", "")
            ),
            totalRequested = 3,
            localeTag = "hi-IN"
        )
        assertTrue(hiMulti.contains("सभी 3 काम") && hiMulti.contains("सर"))
        assertTrue(hiMulti.contains("टॉर्च चालू"))
        assertTrue(hiMulti.contains("आवाज़ 50 प्रतिशत"))
    }
}
