package com.jarvislite.app

import com.jarvislite.app.accessibility.ParsedScreenTarget
import com.jarvislite.app.ai.GeminiModelCatalog
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ChatReplyMode
import com.jarvislite.app.model.ConversationReplyHelper
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.TaskStepTimingPolicy
import com.jarvislite.app.model.UiWindowSignature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V98UpgradeTest {

    @Test
    fun geminiModelCatalogHasLatestModelsAndSafeThinkingGuardrails() {
        assertEquals("gemini-helium", GeminiModelCatalog.DEFAULT_MODEL_ID)
        val ids = GeminiModelCatalog.CURATED_MODELS.map { it.id }
        assertTrue(ids.contains("gemini-helium"))
        assertTrue(ids.contains("gemini-4-hydrogen"))
        assertTrue(ids.contains("gemini-4-neon"))
        assertTrue(ids.contains("gemini-4-carbon"))
        assertTrue(ids.contains("gemini-3.8-flash"))
        assertTrue(ids.contains("gemini-3.5-flash-lite"))

        // Guardrail: NEVER emit "minimal" for Hydrogen, Neon, Carbon, or 3.8 Flash (HTTP 400).
        listOf(
            "gemini-4-hydrogen",
            "gemini-4-neon",
            "gemini-4-carbon",
            "gemini-3.8-flash",
            "gemini-3.7-flash"
        ).forEach { model ->
            assertNotEquals("minimal", GeminiModelCatalog.thinkingLevelFor(model, isDetailedChat = false, isTaskPlanning = false))
            assertNotEquals("minimal", GeminiModelCatalog.thinkingLevelFor(model, isDetailedChat = true, isTaskPlanning = false))
            assertNotEquals("minimal", GeminiModelCatalog.thinkingLevelFor(model, isDetailedChat = false, isTaskPlanning = true))
        }

        assertEquals("minimal", GeminiModelCatalog.thinkingLevelFor("gemini-helium", isDetailedChat = false, isTaskPlanning = false))
        assertEquals("low", GeminiModelCatalog.thinkingLevelFor("gemini-helium", isDetailedChat = true, isTaskPlanning = false))
        assertEquals("medium", GeminiModelCatalog.thinkingLevelFor("gemini-4-hydrogen", isDetailedChat = false, isTaskPlanning = true))
        assertEquals("minimal", GeminiModelCatalog.thinkingLevelFor("gemini-3.5-flash-lite", isDetailedChat = false, isTaskPlanning = false))
        assertNull(GeminiModelCatalog.thinkingLevelFor("gemini-custom-future-exp"))

        assertTrue(GeminiModelCatalog.shouldOmitTemperature("gemini-helium"))
        assertTrue(GeminiModelCatalog.shouldOmitTemperature("gemini-4-hydrogen"))
        assertTrue(GeminiModelCatalog.shouldOmitTemperature("gemini-3.8-flash"))
        assertTrue(GeminiModelCatalog.shouldOmitTemperature("gemini-2.5-flash-lite"))

        assertEquals(8192, GeminiModelCatalog.maxOutputTokensFor(isDetailedChat = true, isTaskPlanning = false))
        assertEquals(8192, GeminiModelCatalog.maxOutputTokensFor(isDetailedChat = false, isTaskPlanning = true))
        assertEquals(4096, GeminiModelCatalog.maxOutputTokensFor(isDetailedChat = false, isTaskPlanning = false))

        assertTrue(GeminiModelCatalog.isSupportedChatModelId("gemini-helium"))
        assertTrue(GeminiModelCatalog.isSupportedChatModelId("models/gemini-4-hydrogen"))
        assertFalse(GeminiModelCatalog.isSupportedChatModelId("gemini-3.8-flash-tts"))
        assertFalse(GeminiModelCatalog.isSupportedChatModelId("gemini-embedding-2"))
        assertFalse(GeminiModelCatalog.isSupportedChatModelId("gemini-nano-banana-3-image"))
        assertFalse(GeminiModelCatalog.isSupportedChatModelId("gemini-live-1"))
    }

    @Test
    fun taskStepTimingPolicyWaitsPatientlyForTransitionsAndTargets() {
        val before = UiWindowSignature("com.google.android.youtube", 12, 1001, false)
        val same = UiWindowSignature("com.google.android.youtube", 12, 1001, false)
        val changedPkg = UiWindowSignature("com.android.settings", 12, 1001, false)
        val changedHash = UiWindowSignature("com.google.android.youtube", 12, 2002, false)
        val changedCount = UiWindowSignature("com.google.android.youtube", 15, 1001, false)

        assertTrue(before.isStableMatch(same))
        assertFalse(before.hasChangedFrom(same))
        assertTrue(changedPkg.hasChangedFrom(before))
        assertTrue(changedHash.hasChangedFrom(before))
        assertTrue(changedCount.hasChangedFrom(before))

        assertTrue(TaskStepTimingPolicy.shouldWaitForScreenChange(ActionType.OPEN_APP, "YouTube"))
        assertTrue(TaskStepTimingPolicy.shouldWaitForScreenChange(ActionType.SCREEN_ACTION, "click_text:Search"))
        assertFalse(TaskStepTimingPolicy.shouldWaitForScreenChange(ActionType.SCREEN_ACTION, "read_screen:status"))
        assertFalse(TaskStepTimingPolicy.shouldWaitForScreenChange(ActionType.TOGGLE_FLASHLIGHT, "on"))

        assertTrue(
            TaskStepTimingPolicy.minTransitionWaitMs(ActionType.OPEN_APP, "YouTube", ActionType.SCREEN_ACTION) >= 2200L
        )
        assertTrue(
            TaskStepTimingPolicy.minTransitionWaitMs(ActionType.SCREEN_ACTION, "click_text:Search", ActionType.SCREEN_ACTION) >= 1300L
        )
        assertTrue(
            TaskStepTimingPolicy.maxTargetAppearanceWaitMs(ParsedScreenTarget.ClickText("Arijit"), afterAppLaunch = true) >
                TaskStepTimingPolicy.maxTargetAppearanceWaitMs(ParsedScreenTarget.ClickText("Arijit"), afterAppLaunch = false)
        )

        val doneMarker = AssistantAction(ActionType.NONE, "none", "step_already_done", "", "{}")
        val regularNone = AssistantAction(ActionType.NONE, "none", "", "Hello", "{}")
        assertTrue(TaskStepTimingPolicy.isStepAlreadyDoneMarker(doneMarker))
        assertFalse(TaskStepTimingPolicy.isStepAlreadyDoneMarker(regularNone))
    }

    @Test
    fun conversationReplyHelperPreservesLongChatsAndChunksForTts() {
        assertTrue(ConversationReplyHelper.looksLikeLongConversationPrompt("AI kaise kaam karta hai detail me samjhao"))
        assertTrue(ConversationReplyHelper.looksLikeLongConversationPrompt("Write a productivity plan for my day"))
        assertFalse(ConversationReplyHelper.looksLikeLongConversationPrompt("note likho buy milk"))
        assertFalse(ConversationReplyHelper.looksLikeLongConversationPrompt("torch on"))

        assertTrue(ConversationReplyHelper.shouldPreserveFullReply(ActionType.NONE, ChatReplyMode.AUTO))
        assertTrue(ConversationReplyHelper.shouldPreserveFullReply(ActionType.NONE, ChatReplyMode.DETAILED))
        assertFalse(ConversationReplyHelper.shouldPreserveFullReply(ActionType.NONE, ChatReplyMode.SHORT))
        assertFalse(ConversationReplyHelper.shouldPreserveFullReply(ActionType.OPEN_APP, ChatReplyMode.DETAILED))

        val longReply = (1..8).joinToString("\n\n") { idx ->
            "Paragraph $idx: Sir, yahan poori detail hai taaki aap subah se raat tak apna kaam achhe se plan kar sakein aur har milestone samay par poora ho."
        }
        assertTrue(longReply.length > 900)
        val preserved = ConversationReplyHelper.formatConversationalReply(longReply, "Mr. Amit", ChatReplyMode.AUTO)
        assertEquals(longReply, preserved)

        val shortened = ConversationReplyHelper.formatConversationalReply(longReply, "Mr. Amit", ChatReplyMode.SHORT)
        assertTrue(shortened.length <= 210)

        val chunks = ConversationReplyHelper.splitForTtsChunks(longReply, maxChunkChars = 520)
        assertTrue(chunks.size >= 2)
        assertTrue(chunks.all { it.length <= 520 })
        assertTrue(chunks.joinToString(" ").contains("Paragraph 1:"))
        assertTrue(chunks.joinToString(" ").contains("Paragraph 8:"))

        assertTrue(OrbHudButtonId.CHAT in OrbHudButtonId.entries)
        assertFalse(OrbHudButtonId.CHAT in OrbHudConfig.DEFAULT_ENABLED_BUILT_INS)
        assertTrue(OrbHudConfig().toggleBuiltIn(OrbHudButtonId.CHAT).isBuiltInEnabled(OrbHudButtonId.CHAT))
        assertEquals(ChatReplyMode.DETAILED, ChatReplyMode.fromWireName("detailed"))
        assertEquals(ChatReplyMode.AUTO, ChatReplyMode.fromWireName("unknown"))
    }
}
