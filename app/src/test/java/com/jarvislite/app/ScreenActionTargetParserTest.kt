package com.jarvislite.app

import com.jarvislite.app.accessibility.ParsedScreenTarget
import com.jarvislite.app.accessibility.ScreenActionTargetParser
import com.jarvislite.app.model.ScreenElementInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenActionTargetParserTest {

    @Test
    fun parsesTapAndLongPressCoordinatesWithClamping() {
        assertEquals(
            ParsedScreenTarget.TapXY(500, 320),
            ScreenActionTargetParser.parse("tap_xy:500,320")
        )
        assertEquals(
            ParsedScreenTarget.TapXY(1000, 0),
            ScreenActionTargetParser.parse("tap_xy:1200,-50")
        )
        assertEquals(
            ParsedScreenTarget.LongPressXY(250, 600),
            ScreenActionTargetParser.parse("long_press_xy:250,600")
        )
        assertTrue(ScreenActionTargetParser.parse("tap_xy:invalid") is ParsedScreenTarget.Unsupported)
    }

    @Test
    fun parsesTapIdAndClickText() {
        assertEquals(
            ParsedScreenTarget.TapId(4),
            ScreenActionTargetParser.parse("tap_id:4")
        )
        assertEquals(
            ParsedScreenTarget.TapId(7),
            ScreenActionTargetParser.parse("tap_id:#7")
        )
        assertTrue(ScreenActionTargetParser.parse("tap_id:0") is ParsedScreenTarget.Unsupported)
        assertEquals(
            ParsedScreenTarget.ClickText("Subscribe"),
            ScreenActionTargetParser.parse("click_text:Subscribe")
        )
        assertEquals(
            ParsedScreenTarget.ClickText("Play All"),
            ScreenActionTargetParser.parse("click_text Play All")
        )
    }

    @Test
    fun parsesTypeTextAndTypeIntoWithOptionalEnter() {
        assertEquals(
            ParsedScreenTarget.TypeText("hello world", true),
            ScreenActionTargetParser.parse("type_text:hello world|enter")
        )
        assertEquals(
            ParsedScreenTarget.TypeText("hello world", false),
            ScreenActionTargetParser.parse("type_text:hello world")
        )
        assertEquals(
            ParsedScreenTarget.TypeInto(480, 72, "Arijit Singh", true),
            ScreenActionTargetParser.parse("type_into:480,72|Arijit Singh|enter")
        )
        assertTrue(ScreenActionTargetParser.parse("type_into:480,72") is ParsedScreenTarget.Unsupported)
    }

    @Test
    fun parsesNavigationGesturesAndClassifiesSafety() {
        val navTargets = listOf(
            "scroll_down" to ParsedScreenTarget.ScrollDown,
            "scroll_up" to ParsedScreenTarget.ScrollUp,
            "swipe_left" to ParsedScreenTarget.SwipeLeft,
            "swipe_right" to ParsedScreenTarget.SwipeRight,
            "go_back" to ParsedScreenTarget.GoBack,
            "go_home" to ParsedScreenTarget.GoHome,
            "open_recents" to ParsedScreenTarget.OpenRecents,
            "open_notifications" to ParsedScreenTarget.OpenNotifications,
            "open_quick_settings" to ParsedScreenTarget.OpenQuickSettings
        )

        for ((raw, expected) in navTargets) {
            val parsed = ScreenActionTargetParser.parse(raw)
            assertEquals(expected, parsed)
            assertTrue("Expected $raw to be safe navigation", ScreenActionTargetParser.isSafeNavigation(parsed))
        }

        assertFalse(ScreenActionTargetParser.isSafeNavigation(ParsedScreenTarget.TapXY(500, 500)))
        assertFalse(ScreenActionTargetParser.isSafeNavigation(ParsedScreenTarget.ClickText("Like")))
        assertFalse(ScreenActionTargetParser.isSafeNavigation(ParsedScreenTarget.TypeText("hi", false)))
    }

    @Test
    fun findsNearestElementLabelByIdTextOrCoordinates() {
        val elements = listOf(
            ScreenElementInfo(id = 1, label = "Search", classNameShort = "Button", centerXNorm = 850, centerYNorm = 80, clickable = true, editable = false, scrollable = false),
            ScreenElementInfo(id = 2, label = "Buy Now", classNameShort = "Button", centerXNorm = 500, centerYNorm = 880, clickable = true, editable = false, scrollable = false),
            ScreenElementInfo(id = 3, label = "Like", classNameShort = "Button", centerXNorm = 180, centerYNorm = 620, clickable = true, editable = false, scrollable = false)
        )

        assertEquals(
            "Buy Now",
            ScreenActionTargetParser.findNearestElementLabel(elements, ParsedScreenTarget.TapId(2))
        )
        assertEquals(
            "Subscribe",
            ScreenActionTargetParser.findNearestElementLabel(elements, ParsedScreenTarget.ClickText("Subscribe"))
        )
        assertEquals(
            "Like",
            ScreenActionTargetParser.findNearestElementLabel(elements, ParsedScreenTarget.TapXY(195, 635))
        )
        assertNull(
            ScreenActionTargetParser.findNearestElementLabel(elements, ParsedScreenTarget.TapXY(500, 200))
        )
    }
}
