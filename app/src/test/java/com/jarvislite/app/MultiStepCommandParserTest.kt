package com.jarvislite.app

import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.ai.MultiStepCommandParser
import com.jarvislite.app.ai.ShortReplyFormatter
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.PlannedStep
import com.jarvislite.app.voice.VoiceprintEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiStepCommandParserTest {

    @Test
    fun parsesSequentialHindiMultiStepCommand() {
        val parsed = MultiStepCommandParser.parse("pehle torch on karo phir volume 50 percent karo")
        assertNotNull(parsed)
        assertEquals(2, parsed!!.steps.size)
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, parsed.steps[0].action)
        assertEquals("on", parsed.steps[0].target)
        assertEquals(ActionType.ADJUST_VOLUME, parsed.steps[1].action)
        assertEquals("set:50", parsed.steps[1].target)
    }

    @Test
    fun reversesHindiSePehleClauseOrder() {
        val parsed = MultiStepCommandParser.parse("YouTube kholne se pehle volume kam karo")
        assertNotNull(parsed)
        assertEquals(2, parsed!!.steps.size)
        assertEquals(ActionType.ADJUST_VOLUME, parsed.steps[0].action)
        assertEquals("down", parsed.steps[0].target)
        assertEquals(ActionType.OPEN_APP, parsed.steps[1].action)
        assertEquals("youtube", parsed.steps[1].target)
    }

    @Test
    fun sortsExplicitBaadMeAndPehlePriorities() {
        val parsed = MultiStepCommandParser.parse("baad me YouTube kholo aur pehle torch on karo")
        assertNotNull(parsed)
        assertEquals(2, parsed!!.steps.size)
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, parsed.steps[0].action)
        assertEquals("on", parsed.steps[0].target)
        assertEquals(ActionType.OPEN_APP, parsed.steps[1].action)
        assertEquals("youtube", parsed.steps[1].target)
    }

    @Test
    fun protectsNotePayloadFromBeingSplit() {
        assertNull(MultiStepCommandParser.parse("note likho buy milk and eggs"))
    }

    @Test
    fun extractsCommandAfterWakeWordInEnglishAndHindi() {
        assertEquals("torch on karo", VoiceprintEngine.extractCommandAfterWakeWord("Jarvis torch on karo"))
        assertEquals("", VoiceprintEngine.extractCommandAfterWakeWord("Hey Jarvis"))
        assertEquals("यूट्यूब खोलो", VoiceprintEngine.extractCommandAfterWakeWord("जार्विस यूट्यूब खोलो"))
        assertEquals("torch on karo", VoiceprintEngine.extractCommandAfterWakeWord("torch on karo jarvis"))
    }

    @Test
    fun producesUltraShortSingleAndMultiStepReplies() {
        val torch = ShortReplyFormatter.formatFinalActionReply(ActionType.TOGGLE_FLASHLIGHT, "on", "Okay sir turning torch on now.")
        assertEquals("Torch ON.", torch)
        assertTrue(torch.split(' ').size <= 5)

        val yt = ShortReplyFormatter.formatFinalActionReply(ActionType.OPEN_APP, "youtube", "Opening YouTube for you right now sir.")
        assertEquals("Youtube open.", yt)

        val summary = ShortReplyFormatter.formatMultiStepSummary(
            listOf(
                PlannedStep(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", "Torch ON."),
                PlannedStep(ActionType.ADJUST_VOLUME, "adjust_volume", "set:50", "Volume 50%.")
            ),
            totalRequested = 2
        )
        assertEquals("Done (2/2): Torch ON, Vol 50%.", summary)
    }

    @Test
    fun parsesV92HindiTapTypeAndTypeIntoLabelCommands() {
        assertEquals("click_text:Subscribe", LocalCommandParser.parse("Subscribe dabao")?.target)
        assertEquals("click_text:लाइक", LocalCommandParser.parse("लाइक दबाओ")?.target)
        assertEquals("type_text:hello world", LocalCommandParser.parse("hello world type karo")?.target)
        assertEquals("type_into_label:Search|Arijit", LocalCommandParser.parse("Search me Arijit likho")?.target)
        assertEquals(
            "type_into_label:Search|Arijit|enter",
            LocalCommandParser.parse("Search me Arijit type karo aur search karo")?.target
        )

        // Negative & compatibility guards
        assertNull(LocalCommandParser.parse("tap the first video"))
        assertEquals(ActionType.SEARCH_WEB, LocalCommandParser.parse("Google par weather search karo")?.action)
        assertEquals(ActionType.QUICK_NOTE, LocalCommandParser.parse("note likho buy milk")?.action)
    }
}
