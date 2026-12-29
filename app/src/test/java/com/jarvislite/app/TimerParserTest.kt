package com.jarvislite.app

import com.jarvislite.app.executor.TimerParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TimerParserTest {

    @Test
    fun parsesPlainSecondsAndOptionalLabel() {
        val timer = TimerParser.parse("300|Chai")
        assertNotNull(timer)
        assertEquals(300, timer!!.seconds)
        assertEquals("Chai", timer.label)
    }

    @Test
    fun parsesMinutesAndHoursCompound() {
        assertEquals(300, TimerParser.parse("5m")?.seconds)
        assertEquals(5400, TimerParser.parse("1h 30m")?.seconds)
        assertEquals(150, TimerParser.parse("2 min 30 sec")?.seconds)
    }

    @Test
    fun parsesHinglishAndDevanagariDurations() {
        assertEquals(4500, TimerParser.parse("1 ghanta 15 minute")?.seconds)
        assertEquals(300, TimerParser.parse("५ मिनट")?.seconds)
        assertEquals(3660, TimerParser.parse("1 घंटा 1 मिनट")?.seconds)
    }

    @Test
    fun rejectsZeroOrInvalidValues() {
        assertNull(TimerParser.parse("0"))
        assertNull(TimerParser.parse("-10"))
        assertNull(TimerParser.parse("abc"))
    }
}
