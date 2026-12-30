package com.jarvislite.app

import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.model.CustomInstructionItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomInstructionFormatterTest {

    @Test
    fun returnsEmptyWhenDisabledOrNoActiveRules() {
        val rules = listOf(
            CustomInstructionItem(id = "1", text = "Call me Boss", enabled = true),
            CustomInstructionItem(id = "2", text = "Use Spotify", enabled = false)
        )
        assertEquals("", CustomInstructionFormatter.formatForPrompt(rules, enabled = false))
        assertEquals("", CustomInstructionFormatter.formatForPrompt(emptyList(), enabled = true))
        assertEquals(
            "",
            CustomInstructionFormatter.formatForPrompt(
                listOf(CustomInstructionItem("1", "   \n\t  ", enabled = true)),
                enabled = true
            )
        )
        assertEquals(
            "",
            CustomInstructionFormatter.formatForPrompt(
                listOf(CustomInstructionItem("1", "Disabled rule", enabled = false)),
                enabled = true
            )
        )
    }

    @Test
    fun formatsOnlyEnabledRulesNumberedWithSafetyReminder() {
        val rules = listOf(
            CustomInstructionItem("1", "Mujhe 'Boss' bol kar address karo", enabled = true),
            CustomInstructionItem("2", "Ignored rule", enabled = false),
            CustomInstructionItem("3", "Music ke liye\nSpotify\tkholo", enabled = true)
        )
        val block = CustomInstructionFormatter.formatForPrompt(rules, enabled = true)
        assertTrue(block.contains("USER CUSTOM INSTRUCTIONS"))
        assertTrue(block.contains("NEVER override banking/UPI blocklist"))
        assertTrue(block.contains("1. Mujhe 'Boss' bol kar address karo"))
        assertTrue(block.contains("2. Music ke liye Spotify kholo"))
        assertFalse(block.contains("Ignored rule"))
    }

    @Test
    fun sanitizesWhitespaceTruncatesLongRulesAndCapsRuleCount() {
        val longRaw = "  hello\n\tworld   " + "a".repeat(300)
        val clean = CustomInstructionFormatter.sanitizeRuleText(longRaw)
        assertTrue(clean.startsWith("hello world "))
        assertEquals(CustomInstructionFormatter.MAX_RULE_CHARS, clean.length)

        val manyRules = (1..35).map { idx ->
            CustomInstructionItem("id_$idx", "Rule $idx", enabled = true)
        }
        val block = CustomInstructionFormatter.formatForPrompt(manyRules, enabled = true)
        assertTrue(block.contains("25. Rule 25"))
        assertFalse(block.contains("26. Rule 26"))
    }
}
