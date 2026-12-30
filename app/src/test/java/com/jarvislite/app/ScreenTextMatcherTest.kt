package com.jarvislite.app

import com.jarvislite.app.accessibility.ParsedScreenTarget
import com.jarvislite.app.accessibility.ScreenActionTargetParser
import com.jarvislite.app.accessibility.ScreenTextMatcher
import com.jarvislite.app.accessibility.TapCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTextMatcherTest {

    @Test
    fun exactMatchBeatsLongerSubstring() {
        val candidates = listOf(
            TapCandidate(0, "Home screen settings guide tutorial", "", "", false, true, 5000),
            TapCandidate(1, "Home", "", "", true, true, 1200)
        )
        val match = ScreenTextMatcher.findBestMatch("Home", candidates)
        assertNotNull(match)
        assertEquals(1, match!!.index)
    }

    @Test
    fun visibleClickableNodeBeatsHiddenOffScreenNode() {
        val candidates = listOf(
            TapCandidate(0, "Subscribe", "", "", false, false, 1000),
            TapCandidate(1, "Subscribe", "", "", true, true, 1000)
        )
        val match = ScreenTextMatcher.findBestMatch("Subscribe", candidates)
        assertNotNull(match)
        assertEquals(1, match!!.index)
    }

    @Test
    fun matchesDevanagariUiWordsAndTyposAndStripsFiller() {
        val candidates = listOf(
            TapCandidate(0, "Subscribe", "", "", true, true, 1200),
            TapCandidate(1, "", "Search", "", true, true, 900)
        )
        assertEquals(0, ScreenTextMatcher.findBestMatch("सब्सक्राइब", candidates)?.index)
        assertEquals(1, ScreenTextMatcher.findBestMatch("सर्च", candidates)?.index)
        assertEquals(0, ScreenTextMatcher.findBestMatch("Subsribe", candidates)?.index)
        assertEquals(0, ScreenTextMatcher.findBestMatch("Subscribe button", candidates)?.index)
    }

    @Test
    fun parsesTypeIntoLabelTargetWithEnter() {
        val parsed = ScreenActionTargetParser.parse("type_into_label:Search|Arijit|enter")
        assertTrue(parsed is ParsedScreenTarget.TypeIntoLabel)
        val typed = parsed as ParsedScreenTarget.TypeIntoLabel
        assertEquals("Search", typed.fieldQuery)
        assertEquals("Arijit", typed.text)
        assertTrue(typed.pressEnter)
    }
}
