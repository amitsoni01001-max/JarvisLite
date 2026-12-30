package com.jarvislite.app

import com.jarvislite.app.ai.CommandPatternLearner
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.LearnedCommandPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandPatternLearnerTest {

    @Test
    fun normalizesWakeWordsFillersAndPunctuation() {
        assertEquals(
            "youtube kholo",
            CommandPatternLearner.normalizePhrase("Hey Jarvis, please YouTube kholo!")
        )
        assertEquals(
            "torch on",
            CommandPatternLearner.normalizePhrase("जार्विस जरा torch on?")
        )
    }

    @Test
    fun learnsRepeatableCommandsAndSkipsNoneAndDynamicCoords() {
        val openYt = AssistantAction(ActionType.OPEN_APP, "open_app", "YouTube", "Opening YouTube.", "{}")
        val tapXy = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "tap_xy:500,300", "Tapping.", "{}")
        val noneAct = AssistantAction(ActionType.NONE, "none", "", "Hello.", "{}")

        var list = emptyList<LearnedCommandPattern>()
        list = CommandPatternLearner.recordExecution(list, "yt lagao", openYt, nowMs = 100L)
        assertEquals(1, list.size)
        assertEquals(1, list[0].hitCount)

        // Not established yet (only 1 hit).
        assertNull(CommandPatternLearner.findBestMatch("yt lagao", list, requireEstablished = true))

        // Second hit promotes pattern to instant recall.
        list = CommandPatternLearner.recordExecution(list, "Jarvis yt lagao please", openYt, nowMs = 200L)
        assertEquals(1, list.size)
        assertEquals(2, list[0].hitCount)

        val matched = CommandPatternLearner.findBestMatch("yt lagao", list, requireEstablished = true)
        assertNotNull(matched)
        assertEquals(ActionType.OPEN_APP, matched!!.action)
        assertEquals("YouTube", matched.target)

        // Dynamic coordinates and NONE actions must not be learned.
        val afterTap = CommandPatternLearner.recordExecution(list, "yahan dabao", tapXy, nowMs = 300L)
        val afterNone = CommandPatternLearner.recordExecution(afterTap, "kaise ho", noneAct, nowMs = 400L)
        assertEquals(1, afterNone.size)

        val prompt = CommandPatternLearner.formatForPrompt(list, enabled = true)
        assertTrue(prompt.contains("LEARNED COMMAND PATTERNS"))
        assertTrue(prompt.contains("open_app(\"YouTube\")"))

        // Digit-mismatch and polarity-conflict guards must prevent dangerous wrong fuzzy matches.
        val timer5 = AssistantAction(ActionType.SET_TIMER, "set_timer", "300", "Timer set.", "{}")
        val torchOn = AssistantAction(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", "Torch on.", "{}")
        var guarded = emptyList<LearnedCommandPattern>()
        guarded = CommandPatternLearner.recordExecution(guarded, "5 minute timer", timer5, nowMs = 1L)
        guarded = CommandPatternLearner.recordExecution(guarded, "5 minute timer", timer5, nowMs = 2L)
        guarded = CommandPatternLearner.recordExecution(guarded, "torch on", torchOn, nowMs = 3L)
        guarded = CommandPatternLearner.recordExecution(guarded, "torch on", torchOn, nowMs = 4L)
        assertNull(CommandPatternLearner.findBestMatch("2 minute timer", guarded, requireEstablished = true))
        assertNull(CommandPatternLearner.findBestMatch("torch off", guarded, requireEstablished = true))
        assertNotNull(CommandPatternLearner.findBestMatch("5 minute timer", guarded, requireEstablished = true))
    }

    @Test
    fun skipsScreenVisionForDeviceCommandsAndKeepsForScreenQueries() {
        assertFalse(CommandPatternLearner.needsScreenVision("torch on"))
        assertFalse(CommandPatternLearner.needsScreenVision("volume up"))
        assertFalse(CommandPatternLearner.needsScreenVision("open youtube"))
        assertFalse(CommandPatternLearner.needsScreenVision("5 minute timer"))

        assertTrue(CommandPatternLearner.needsScreenVision("screen par kya dikh raha hai"))
        assertTrue(CommandPatternLearner.needsScreenVision("pehle video par tap karo"))
        assertTrue(CommandPatternLearner.needsScreenVision("scroll down"))
        assertTrue(CommandPatternLearner.needsScreenVision("tell me a joke about iron man"))
    }

    @Test
    fun customInstructionHelpersKeepFastPathForPersonaOnlyRules() {
        val personaOnly = listOf(
            CustomInstructionItem("1", "Mujhe hamesha 'Boss' bol kar address karo", enabled = true),
            CustomInstructionItem("2", "Reply hamesha short Hinglish me do", enabled = true)
        )
        val torchAction = LocalCommandParser.parse("torch on")
        assertFalse(
            CustomInstructionFormatter.ruleMayAffectCommand(personaOnly, true, "torch on", torchAction)
        )
        assertEquals(
            "Boss",
            CustomInstructionFormatter.extractPreferredAddressName(personaOnly, true)
        )

        val appOverride = listOf(
            CustomInstructionItem("1", "Music ke liye hamesha Spotify kholo", enabled = true)
        )
        val ytSong = LocalCommandParser.parse("play Arijit song on youtube")
        assertTrue(
            CustomInstructionFormatter.ruleMayAffectCommand(appOverride, true, "play Arijit song", ytSong)
        )
    }

    @Test
    fun skipsScreenVisionAndRespectsPolarityForCaptureCommands() {
        assertFalse(CommandPatternLearner.needsScreenVision("screenshot lo"))
        assertFalse(CommandPatternLearner.needsScreenVision("screen recording start karo"))
        assertFalse(CommandPatternLearner.needsScreenVision("screen recording band karo"))
        assertFalse(CommandPatternLearner.needsScreenVision("screen cast on karo"))

        val recStart = AssistantAction(ActionType.SCREEN_RECORD, "screen_record", "start", "Starting.", "{}")
        var patterns = emptyList<LearnedCommandPattern>()
        patterns = CommandPatternLearner.recordExecution(patterns, "screen recording start karo", recStart, nowMs = 1L)
        patterns = CommandPatternLearner.recordExecution(patterns, "screen recording start karo", recStart, nowMs = 2L)
        assertNotNull(CommandPatternLearner.findBestMatch("screen recording start karo", patterns, requireEstablished = true))
        assertNull(CommandPatternLearner.findBestMatch("screen recording stop karo", patterns, requireEstablished = true))
        assertNull(CommandPatternLearner.findBestMatch("screen recording band karo", patterns, requireEstablished = true))

        val shot = AssistantAction(ActionType.TAKE_SCREENSHOT, "take_screenshot", "", "Taking.", "{}")
        val withShot = CommandPatternLearner.recordExecution(patterns, "screenshot lo", shot, nowMs = 3L)
        assertEquals(2, withShot.size)
    }
}
