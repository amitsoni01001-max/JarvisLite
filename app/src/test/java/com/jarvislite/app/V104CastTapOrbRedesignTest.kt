package com.jarvislite.app

import com.jarvislite.app.accessibility.ParsedScreenTarget
import com.jarvislite.app.accessibility.ScreenActionTargetParser
import com.jarvislite.app.accessibility.ScreenTextMatcher
import com.jarvislite.app.accessibility.TapCandidate
import com.jarvislite.app.ai.CommandPatternLearner
import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.ScreenElementInfo
import com.jarvislite.app.model.ScreenSnapshot
import com.jarvislite.app.scanner.VisualPromptBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V104CastTapOrbRedesignTest {

    @Test
    fun orbHudDefaultsStrictlyToFourCoreOptionsAndSupportsCustomization() {
        assertEquals(
            listOf(
                OrbHudButtonId.SPEAK,
                OrbHudButtonId.CAST,
                OrbHudButtonId.AUTO,
                OrbHudButtonId.KILL
            ),
            OrbHudConfig.DEFAULT_ENABLED_BUILT_INS
        )
        val defaults = OrbHudConfig()
        assertFalse(defaults.showLegend)
        assertFalse(defaults.showTaskChipOnOrb)
        assertTrue(OrbHudConfig.CURRENT_SCHEMA_VERSION >= 2)

        for (extra in listOf(
            OrbHudButtonId.NOTES,
            OrbHudButtonId.SCANNER,
            OrbHudButtonId.CHAT,
            OrbHudButtonId.ASK_SCREEN
        )) {
            assertFalse(defaults.isBuiltInEnabled(extra))
            val on = defaults.toggleBuiltIn(extra)
            assertTrue(on.isBuiltInEnabled(extra))
            val off = on.toggleBuiltIn(extra)
            assertFalse(off.isBuiltInEnabled(extra))
        }
    }

    @Test
    fun screenTextMatcherSanitizesResourceIdsAndMatchesIconOnlyNodes() {
        assertEquals("send", ScreenTextMatcher.sanitizeResourceIdHint("com.whatsapp:id/ic_send_button"))
        assertEquals("more options", ScreenTextMatcher.sanitizeResourceIdHint("android:id/btn_more_options"))
        assertEquals("", ScreenTextMatcher.sanitizeResourceIdHint("com.app:id/container"))

        val candidates = listOf(
            TapCandidate(
                index = 0,
                text = "",
                contentDescription = "",
                hintText = "",
                clickableOrHasClickableAncestor = true,
                visibleAndOnScreen = true,
                areaPx = 1800,
                resourceIdHint = "send",
                centerYNorm = 880
            ),
            TapCandidate(
                index = 1,
                text = "Cancel",
                contentDescription = "",
                hintText = "",
                clickableOrHasClickableAncestor = true,
                visibleAndOnScreen = true,
                areaPx = 1800,
                resourceIdHint = "cancel",
                centerYNorm = 880
            )
        )
        assertEquals(0, ScreenTextMatcher.findBestMatch("send", candidates)?.index)
        assertEquals(0, ScreenTextMatcher.findBestMatch("भेजो", candidates)?.index)
    }

    @Test
    fun screenTextMatcherSupportsHindiSynonymsTyposOrdinalsAndSpatialBias() {
        val ui = listOf(
            TapCandidate(0, "Like", "", "", true, true, 1600, centerYNorm = 200),
            TapCandidate(1, "Notifications", "", "", true, true, 1600, centerYNorm = 110),
            TapCandidate(2, "Close", "", "", true, true, 1600, centerYNorm = 90),
            TapCandidate(3, "Search", "", "", true, true, 1600, centerYNorm = 100),
            TapCandidate(4, "Like", "", "", true, true, 1600, centerYNorm = 620),
            TapCandidate(5, "Follow", "", "", true, true, 1600, centerYNorm = 300),
            TapCandidate(6, "Follow", "", "", true, true, 1600, centerYNorm = 820),
            TapCandidate(7, "Back", "", "", true, true, 1600, centerYNorm = 80),
            TapCandidate(8, "Back", "", "", true, true, 1600, centerYNorm = 900),
            TapCandidate(9, "Settings", "", "", true, true, 1600, centerYNorm = 140),
            TapCandidate(10, "Settings", "", "", true, true, 1600, centerYNorm = 860)
        )

        assertEquals(0, ScreenTextMatcher.findBestMatch("दिल", ui)?.index)
        assertEquals(1, ScreenTextMatcher.findBestMatch("घंटी", ui)?.index)
        assertEquals(2, ScreenTextMatcher.findBestMatch("बंद", ui)?.index)
        assertEquals(3, ScreenTextMatcher.findBestMatch("sarch", ui)?.index)

        assertEquals(4, ScreenTextMatcher.findBestMatch("second like", ui)?.index)
        assertEquals(6, ScreenTextMatcher.findBestMatch("last follow", ui)?.index)
        assertEquals(7, ScreenTextMatcher.findBestMatch("top back", ui)?.index)
        assertEquals(10, ScreenTextMatcher.findBestMatch("bottom settings", ui)?.index)
    }

    @Test
    fun screenActionTargetParserAndLocalCommandParserHandleLongPressAndFillerStripping() {
        val parsed = ScreenActionTargetParser.parse("long_press_text:Message")
        assertEquals(ParsedScreenTarget.LongPressText("Message"), parsed)
        val elem = ScreenElementInfo(
            id = 5,
            label = "Message",
            classNameShort = "TextView",
            centerXNorm = 400,
            centerYNorm = 500,
            clickable = true,
            editable = false,
            scrollable = false
        )
        assertEquals("Message", ScreenActionTargetParser.findNearestElementLabel(listOf(elem), parsed))

        val sub = LocalCommandParser.parse("Subscribe button par tap karo")
        assertNotNull(sub)
        assertEquals(ActionType.SCREEN_ACTION, sub?.action)
        assertEquals("click_text:Subscribe", sub?.target)

        val search = LocalCommandParser.parse("Search icon dabao")
        assertEquals("click_text:Search", search?.target)

        val holdHi = LocalCommandParser.parse("Settings ko hold karo")
        assertEquals("long_press_text:Settings", holdHi?.target)

        val holdEn = LocalCommandParser.parse("long press Chat")
        assertEquals("long_press_text:Chat", holdEn?.target)

        // Vague visual targets stay null so Gemini Vision can inspect the HD screenshot.
        assertNull(LocalCommandParser.parse("first video par tap karo"))
        assertNull(LocalCommandParser.parse("red button dabao"))
        assertNull(LocalCommandParser.parse("button par tap karo"))
    }

    @Test
    fun geminiLiveScreenCastRoutingPromptBoundsAndFollowUpContextWork() {
        assertTrue(CommandPatternLearner.isLiveScreenVisualQuestion("is screen par kya likha hai"))
        assertTrue(CommandPatternLearner.isLiveScreenVisualQuestion("explain this chart"))
        assertTrue(CommandPatternLearner.isLiveScreenVisualQuestion("translate this"))
        assertTrue(CommandPatternLearner.isLiveScreenVisualQuestion("solve this question"))
        assertTrue(CommandPatternLearner.isLiveScreenVisualQuestion("ye kaun hai"))

        assertFalse(CommandPatternLearner.isLiveScreenVisualQuestion("Subscribe par tap karo"))
        assertFalse(CommandPatternLearner.isLiveScreenVisualQuestion("scroll down"))
        assertFalse(CommandPatternLearner.isLiveScreenVisualQuestion("open YouTube"))
        assertFalse(CommandPatternLearner.isLiveScreenVisualQuestion("torch on"))

        val snap = ScreenSnapshot(
            packageName = "com.example.shop",
            screenWidth = 1080,
            screenHeight = 2400,
            elements = listOf(
                ScreenElementInfo(
                    id = 1,
                    label = "Buy Now",
                    classNameShort = "Button",
                    centerXNorm = 500,
                    centerYNorm = 850,
                    clickable = true,
                    editable = false,
                    scrollable = false,
                    leftNorm = 100,
                    topNorm = 800,
                    rightNorm = 900,
                    bottomNorm = 900,
                    resourceIdHint = "checkout"
                )
            ),
            screenshotJpeg = byteArrayOf(1, 2, 3),
            capturedAtMs = 1000L
        )
        val ctx = snap.toPromptContext()
        assertTrue(ctx.contains("HD attached"))
        assertTrue(ctx.contains("reading-order IDs"))
        assertTrue(ctx.contains("[100,800,900,900]"))
        assertTrue(ctx.contains("id=checkout"))

        val prompt = VisualPromptBuilder.buildLiveScreenPrompt(
            question = "Is there a discount?",
            appLabel = "Shop",
            localeTag = "en-IN",
            honorific = "Mr. Amit",
            recentScreenHistory = listOf("What is this?" to "A receipt")
        )
        assertTrue(prompt.contains("What is this?"))
        assertTrue(prompt.contains("A receipt"))
        assertTrue(prompt.contains("Mr. Amit"))
    }
}
