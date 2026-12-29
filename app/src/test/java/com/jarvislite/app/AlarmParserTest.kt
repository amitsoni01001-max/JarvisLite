package com.jarvislite.app

import com.jarvislite.app.executor.AlarmParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmParserTest {

    @Test
    fun parses24hAndLabel() {
        val alarm = AlarmParser.parse("07:30|Gym")
        assertNotNull(alarm)
        assertEquals(7, alarm!!.hour24)
        assertEquals(30, alarm.minute)
        assertEquals("Gym", alarm.label)
    }

    @Test
    fun parsesAmPmTimes() {
        assertEquals("07:00", AlarmParser.parse("7 am")?.formatted24h())
        assertEquals("19:30", AlarmParser.parse("7:30 pm")?.formatted24h())
        assertEquals("00:00", AlarmParser.parse("12 am")?.formatted24h())
        assertEquals("12:15", AlarmParser.parse("12:15 pm")?.formatted24h())
    }

    @Test
    fun parsesHinglishAndDevanagariTimes() {
        assertEquals("06:00", AlarmParser.parse("subah 6 baje")?.formatted24h())
        assertEquals("17:30", AlarmParser.parse("shaam 5:30")?.formatted24h())
        assertEquals("22:00", AlarmParser.parse("रात १० बजे")?.formatted24h())
        assertEquals("07:00", AlarmParser.parse("सुबह 7 बजे")?.formatted24h())
    }

    @Test
    fun rejectsInvalidTime() {
        assertNull(AlarmParser.parse("invalid"))
        assertNull(AlarmParser.parse("25:99"))
    }
}
