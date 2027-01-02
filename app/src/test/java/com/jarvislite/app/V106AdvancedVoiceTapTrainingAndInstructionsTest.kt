package com.jarvislite.app

import com.jarvislite.app.accessibility.ParsedScreenTarget
import com.jarvislite.app.accessibility.ScreenActionTargetParser
import com.jarvislite.app.ai.AdvancedInstructionEngine
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.InstructionMatchResult
import com.jarvislite.app.ai.MultiStepCommandParser
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ChatReplyMode
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.InstructionCategory
import com.jarvislite.app.model.OrbChatDisplayHelper
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.ScreenElementInfo
import com.jarvislite.app.model.TapTrainingMatcher
import com.jarvislite.app.model.TrainedTapMacro
import com.jarvislite.app.model.TrainedTapStep
import com.jarvislite.app.voice.VoiceCommandNormalizer
import com.jarvislite.app.voice.VoiceMetaCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V106AdvancedVoiceTapTrainingAndInstructionsTest {

    @Test
    fun advancedInstructions_triggerRewriteAndDirectReply() {
        val rewriteRule = CustomInstructionItem(
            id = "r1",
            text = "Jab good morning bolu to Torch off karo aur Battery status batao",
            enabled = true
        )
        val replyRule = CustomInstructionItem(
            id = "r2",
            text = "Jab kaun ho tum bolu to reply: Main Jarvis hoon Boss!",
            enabled = true
        )
        val compiled1 = AdvancedInstructionEngine.compileRule(rewriteRule)
        assertEquals(InstructionCategory.TRIGGER_ACTION, compiled1.category)
        assertEquals("good morning", compiled1.trigger.lowercase())

        val rewriteMatch = AdvancedInstructionEngine.evaluateBeforeExecution(
            command = "Jarvis good morning",
            instructions = listOf(rewriteRule, replyRule),
            enabled = true
        )
        assertTrue(rewriteMatch is InstructionMatchResult.RewriteToCommand)
        val rw = rewriteMatch as InstructionMatchResult.RewriteToCommand
        assertTrue(rw.runAsTask)
        assertTrue(rw.rewrittenCommand.contains("Torch off", ignoreCase = true))

        val replyMatch = AdvancedInstructionEngine.evaluateBeforeExecution(
            command = "kaun ho tum",
            instructions = listOf(rewriteRule, replyRule),
            enabled = true
        )
        assertTrue(replyMatch is InstructionMatchResult.DirectReply)
        assertEquals("Main Jarvis hoon Boss!", (replyMatch as InstructionMatchResult.DirectReply).replyText)
    }

    @Test
    fun advancedInstructions_appOverrideAndBlockGuardAndReplyStyle() {
        val blockRule = CustomInstructionItem(
            id = "b1",
            text = "Kabhi Instagram mat kholo",
            enabled = true
        )
        val musicRule = CustomInstructionItem(
            id = "m1",
            text = "Music ke liye hamesha Spotify kholo",
            enabled = true
        )
        val styleRule = CustomInstructionItem(
            id = "s1",
            text = "Har jawab ke end me Ready Boss bolo",
            enabled = true
        )
        val noEmojiRule = CustomInstructionItem(
            id = "s2",
            text = "Emoji mat lagao",
            enabled = true
        )

        val blocked = AdvancedInstructionEngine.evaluateBeforeExecution(
            command = "open instagram",
            instructions = listOf(blockRule, musicRule),
            enabled = true
        )
        assertTrue(blocked is InstructionMatchResult.BlockCommand)

        val ytAction = AssistantAction(ActionType.PLAY_YOUTUBE, "play_youtube", "Arijit Singh", "Playing", "{}")
        val (overridden, firedRule) = AdvancedInstructionEngine.applyAppOverrides(
            ytAction, listOf(musicRule), enabled = true
        )
        assertNotNull(firedRule)
        assertEquals(ActionType.OPEN_APP, overridden.action)
        assertEquals("Spotify", overridden.target)

        val styled = AdvancedInstructionEngine.enforceReplyRules(
            reply = "Battery 85% hai 🚀.",
            instructions = listOf(styleRule, noEmojiRule),
            enabled = true
        )
        assertFalse(styled.contains("🚀"))
        assertTrue(styled.endsWith("Ready Boss"))
        assertTrue(CustomInstructionFormatter.formatForPrompt(listOf(blockRule, musicRule), true).contains("[BLOCK_GUARD]"))
    }

    @Test
    fun tapTraining_matching5StepMacroAndSecurityBlocklist() {
        assertFalse(TapTrainingMatcher.isSafeToRecordPackage("com.phonepe.app", "com.jarvislite.app"))
        assertFalse(TapTrainingMatcher.isSafeToRecordPackage("com.jarvislite.app", "com.jarvislite.app"))
        assertTrue(TapTrainingMatcher.isSafeToRecordPackage("com.google.android.youtube", "com.jarvislite.app"))

        val macro = TrainedTapMacro(
            id = "tap_1",
            name = "Trending Shorts",
            voiceTrigger = "trending shorts chalao",
            aliases = listOf("shorts kholo"),
            startPackageName = "com.google.android.youtube",
            startAppLabel = "YouTube",
            steps = listOf(
                TrainedTapStep(0, "com.google.android.youtube", "YouTube", "Shorts", "", "com.google.android.youtube:id/shorts_tab", 300, 950),
                TrainedTapStep(1, "com.google.android.youtube", "YouTube", "Search", "", "", 910, 80),
                TrainedTapStep(2, actionKind = "scroll_down"),
                TrainedTapStep(3, "com.google.android.youtube", "YouTube", "Like", "", "", 920, 620, actionKind = "long_press"),
                TrainedTapStep(4, actionKind = "go_back")
            )
        )
        val matched = TapTrainingMatcher.findBestMacro("Jarvis trending shorts chalao please", listOf(macro))
        assertNotNull(matched)
        assertEquals("tap_1", matched?.id)

        val execAction = TapTrainingMatcher.toExecutableAssistantAction(macro, "hi-IN")
        assertEquals(6, execAction.steps.size) // 1 OPEN_APP + 5 recorded steps
        assertEquals(ActionType.OPEN_APP, execAction.steps[0].action)
        assertEquals("pkg:com.google.android.youtube", execAction.steps[0].target)

        val parsedTap = ScreenActionTargetParser.parse(execAction.steps[1].target)
        assertTrue(parsedTap is ParsedScreenTarget.TrainedTap)
        val t = parsedTap as ParsedScreenTarget.TrainedTap
        assertEquals(300, t.xNorm)
        assertEquals(950, t.yNorm)
        assertEquals("Shorts", t.labelHint)
        assertEquals("com.google.android.youtube:id/shorts_tab", t.viewId)
        assertFalse(t.longPress)
        assertEquals(
            "Shorts",
            ScreenActionTargetParser.findNearestElementLabel(
                listOf(
                    ScreenElementInfo(
                        id = 1,
                        label = "Other",
                        classNameShort = "TextView",
                        centerXNorm = 100,
                        centerYNorm = 100,
                        clickable = true,
                        editable = false,
                        scrollable = false
                    )
                ),
                t
            )
        )

        val parsedLong = ScreenActionTargetParser.parse(execAction.steps[4].target)
        assertTrue((parsedLong as ParsedScreenTarget.TrainedTap).longPress)
    }

    @Test
    fun voiceCommandNormalizer_typoFixAndMetaCommands() {
        assertEquals(
            "jarvis whatsapp open youtube",
            VoiceCommandNormalizer.normalizeVoiceTranscript("uh haan jarves watsapp open open utube").lowercase()
        )
        assertEquals(VoiceMetaCommand.CancelOrStop, VoiceCommandNormalizer.detectMetaCommand("Jarvis ruko"))
        assertEquals(VoiceMetaCommand.RepeatLastCommand, VoiceCommandNormalizer.detectMetaCommand("dobara karo"))
        val saveRule = VoiceCommandNormalizer.detectMetaCommand("Instruction save karo Hamesha short reply do")
        assertTrue(saveRule is VoiceMetaCommand.SaveVoiceInstruction)
        assertTrue((saveRule as VoiceMetaCommand.SaveVoiceInstruction).ruleText.contains("short reply", ignoreCase = true))

        val trainCmd = VoiceCommandNormalizer.detectMetaCommand("tap training shuru karo Morning News")
        assertTrue(trainCmd is VoiceMetaCommand.StartTapTraining)

        val depthCmd = VoiceCommandNormalizer.detectMetaCommand("detail me baat karo")
        assertEquals(VoiceMetaCommand.SetReplyDepth(ChatReplyMode.DETAILED), depthCmd)

        val askCmd = VoiceCommandNormalizer.detectMetaCommand("ask screen is photo ka matlab batao")
        assertTrue(askCmd is VoiceMetaCommand.AskScreenCommand)
        assertNull(VoiceCommandNormalizer.detectMetaCommand("battery kitni hai"))
    }

    @Test
    fun orbChatDisplayHelper_andDefaults() {
        assertFalse(OrbChatDisplayHelper.shouldShowExpandedOrbChat("Torch ON ho gaya, Boss.", true, ChatReplyMode.AUTO))
        assertTrue(OrbChatDisplayHelper.shouldShowExpandedOrbChat("Line 1\nLine 2", false, ChatReplyMode.AUTO))
        assertTrue(OrbChatDisplayHelper.shouldShowExpandedOrbChat("x".repeat(120), true, ChatReplyMode.AUTO))

        val cleaned = OrbChatDisplayHelper.cleanMarkdownForOrbDisplay("## Plan\n* Step 1\n- Step 2\n```txt\nHi\n```")
        assertTrue(cleaned.contains("• Step 1"))
        assertFalse(cleaned.contains("```"))
        assertFalse(cleaned.contains("## "))

        val digest = OrbChatDisplayHelper.buildSpokenDigestForLongReply("word ".repeat(100), isDetailedMode = false)
        assertTrue(digest.endsWith("..."))
        assertTrue(digest.length <= 290)

        // Default Orb HUD keeps strictly the clean 4 built-ins while exposing TAP_TRAIN as opt-in
        assertEquals(4, OrbHudConfig.DEFAULT_ENABLED_BUILT_INS.size)
        assertTrue(OrbHudButtonId.TAP_TRAIN !in OrbHudConfig.DEFAULT_ENABLED_BUILT_INS)
        assertNotNull(OrbHudButtonId.fromId("tap_train"))
    }

    @Test
    fun multiStepCommandParser_hindiParticipleKholKar() {
        val parsed = MultiStepCommandParser.parse("YouTube khol kar Arijit search karo")
        assertNotNull(parsed)
        assertEquals(2, parsed!!.steps.size)
        assertEquals(ActionType.OPEN_APP, parsed.steps[0].action)
        assertEquals(ActionType.SEARCH_WEB, parsed.steps[1].action)
    }
}
