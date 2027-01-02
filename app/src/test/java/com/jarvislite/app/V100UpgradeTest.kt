package com.jarvislite.app

import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.ai.ReminderIntentKind
import com.jarvislite.app.ai.ReminderParser
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AppleNoteItem
import com.jarvislite.app.model.NoteFolder
import com.jarvislite.app.model.NoteVoiceHelper
import com.jarvislite.app.model.NoteVoiceIntentKind
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.ReminderCategory
import com.jarvislite.app.model.ReminderItem
import com.jarvislite.app.scanner.ScanMode
import com.jarvislite.app.scanner.VisualPromptBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V100UpgradeTest {

    @Test
    fun reminderParser_supportsVoiceDeleteSpecificLastAllAndComplete() {
        val delSpecific = ReminderParser.parseVoiceOrTarget("dawai ka reminder hatao")
        assertNotNull(delSpecific)
        assertEquals(ReminderIntentKind.DELETE_QUERY, delSpecific?.intentKind)
        assertTrue(delSpecific?.matchQuery?.contains("dawai", ignoreCase = true) == true)
        assertTrue(delSpecific?.toStructuredTarget()?.startsWith("delete:") == true)

        val delLast = ReminderParser.parseVoiceOrTarget("aakhiri reminder delete karo")
        assertNotNull(delLast)
        assertEquals(ReminderIntentKind.DELETE_LAST, delLast?.intentKind)
        assertEquals("delete:last", delLast?.toStructuredTarget())

        val delAll = ReminderParser.parseVoiceOrTarget("saare reminder delete karo")
        assertNotNull(delAll)
        assertEquals(ReminderIntentKind.DELETE_ALL, delAll?.intentKind)
        assertEquals("delete:all", delAll?.toStructuredTarget())

        val done = ReminderParser.parseVoiceOrTarget("meeting reminder done kar do")
        assertNotNull(done)
        assertEquals(ReminderIntentKind.COMPLETE_QUERY, done?.intentKind)
        assertTrue(done?.matchQuery?.contains("meeting", ignoreCase = true) == true)
        assertTrue(done?.toStructuredTarget()?.startsWith("complete:") == true)

        val list = ReminderParser.parseVoiceOrTarget("mere reminders dikhao")
        assertNotNull(list)
        assertTrue(list?.isListQuery == true)
        assertEquals(ReminderIntentKind.LIST, list?.intentKind)
    }

    @Test
    fun reminderParser_findMatchingReminder_matchesTitleAndCategory() {
        val items = listOf(
            ReminderItem(id = "r1", title = "Morning Dawai", triggerAtMs = 1000L, category = ReminderCategory.HEALTH),
            ReminderItem(id = "r2", title = "Client Call", triggerAtMs = 2000L, category = ReminderCategory.WORK)
        )
        assertEquals("r1", ReminderParser.findMatchingReminder(items, "dawai")?.id)
        assertEquals("r2", ReminderParser.findMatchingReminder(items, "client")?.id)
        assertEquals("r1", ReminderParser.findMatchingReminder(items, "health")?.id)
    }

    @Test
    fun noteVoiceHelper_parsesAllVoiceIntentsAndSanitizes() {
        val add = NoteVoiceHelper.parseVoiceCommand("note likho buy milk")
        assertNotNull(add)
        assertEquals(NoteVoiceIntentKind.ADD, add?.kind)
        assertEquals("add:buy milk", add?.toWireTarget())

        val append = NoteVoiceHelper.parseVoiceCommand("shopping note mein eggs add karo")
        assertNotNull(append)
        assertEquals(NoteVoiceIntentKind.APPEND, append?.kind)
        assertEquals("shopping", append?.titleHint)
        assertEquals("eggs", append?.content)

        val readAll = NoteVoiceHelper.parseVoiceCommand("mere notes dikhao")
        assertNotNull(readAll)
        assertEquals(NoteVoiceIntentKind.READ_ALL, readAll?.kind)
        assertEquals("read", readAll?.toWireTarget())

        val query = NoteVoiceHelper.parseVoiceCommand("shopping note mein kya likha hai")
        assertNotNull(query)
        assertEquals(NoteVoiceIntentKind.QUERY, query?.kind)
        assertEquals("shopping", query?.query)

        val open = NoteVoiceHelper.parseVoiceCommand("notes kholo")
        assertNotNull(open)
        assertEquals(NoteVoiceIntentKind.OPEN_PAGE, open?.kind)

        val delMatch = NoteVoiceHelper.parseVoiceCommand("grocery note delete karo")
        assertNotNull(delMatch)
        assertEquals(NoteVoiceIntentKind.DELETE_MATCH, delMatch?.kind)
        assertEquals("grocery", delMatch?.query)

        val delLast = NoteVoiceHelper.parseVoiceCommand("last note hatao")
        assertNotNull(delLast)
        assertEquals(NoteVoiceIntentKind.DELETE_LAST, delLast?.kind)

        val clearAll = NoteVoiceHelper.parseVoiceCommand("sab notes delete karo")
        assertNotNull(clearAll)
        assertEquals(NoteVoiceIntentKind.CLEAR_ALL, clearAll?.kind)

        val dirty = AppleNoteItem(id = " ", title = "  My\nTitle\t ", body = "Line 1\r\nLine 2   ", folder = NoteFolder.IDEAS)
        val clean = dirty.sanitized()
        assertFalse(clean.id.isBlank())
        assertEquals("My Title", clean.title)
        assertEquals("Line 1\nLine 2", clean.body)

        val matches = NoteVoiceHelper.findMatchingNotes(listOf(clean), "line 2")
        assertEquals(1, matches.size)
        val prompt = NoteVoiceHelper.formatNotesForPrompt(listOf(clean))
        assertTrue(prompt.contains("My Title"))
        assertTrue(prompt.contains("Ideas"))
    }

    @Test
    fun localCommandParser_routesDirectOrbScanAndKeepsScreenAndScreenshotSeparate() {
        val directScan = LocalCommandParser.parse("ye scan karo")
        assertNotNull(directScan)
        assertEquals(ActionType.OPEN_SCANNER, directScan?.action)
        assertTrue(directScan?.target?.contains("orb:") == true || directScan?.target?.contains("lidar") == true)

        val lidarScan = LocalCommandParser.parse("3d lidar scan karo")
        assertNotNull(lidarScan)
        assertEquals(ActionType.OPEN_SCANNER, lidarScan?.action)
        assertTrue(lidarScan?.target?.contains("lidar") == true)

        val screenshot = LocalCommandParser.parse("screenshot lo")
        assertNotNull(screenshot)
        assertEquals(ActionType.TAKE_SCREENSHOT, screenshot?.action)

        val remDel = LocalCommandParser.parse("dawai ka reminder hatao")
        assertNotNull(remDel)
        assertEquals(ActionType.SET_REMINDER, remDel?.action)
        assertTrue(remDel?.target?.startsWith("delete:") == true)

        val noteAdd = LocalCommandParser.parse("note likho buy milk")
        assertNotNull(noteAdd)
        assertEquals(ActionType.QUICK_NOTE, noteAdd?.action)
        assertEquals("add:buy milk", noteAdd?.target)

        val noteRead = LocalCommandParser.parse("mere notes dikhao")
        assertNotNull(noteRead)
        assertEquals(ActionType.QUICK_NOTE, noteRead?.action)
        assertEquals("read", noteRead?.target)
    }

    @Test
    fun scanModeLidar3d_andOrbHudNotes_areConfiguredProperly() {
        assertEquals(ScanMode.LIDAR_3D, ScanMode.fromId("lidar"))
        assertEquals(ScanMode.LIDAR_3D, ScanMode.fromId("3d"))
        assertEquals(ScanMode.LENS_SEARCH, ScanMode.fromId("lens"))
        assertEquals(ScanMode.OCR_TEXT, ScanMode.fromId("ocr"))
        assertEquals(ScanMode.SMART_SOLVE, ScanMode.fromId("solve"))
        assertEquals(ScanMode.DOCUMENT, ScanMode.fromId("document"))

        val lidarPrompt = VisualPromptBuilder.buildScannerPrompt(
            mode = ScanMode.LIDAR_3D,
            userQuestion = "",
            localeTag = "en-IN",
            honorific = "Mr. Amit"
        )
        assertTrue(lidarPrompt.contains("LiDAR", ignoreCase = true))
        assertTrue(lidarPrompt.contains("spatial", ignoreCase = true))
        assertTrue(lidarPrompt.contains("Mr. Amit"))

        assertTrue(OrbHudButtonId.entries.contains(OrbHudButtonId.NOTES))
        assertFalse(OrbHudConfig.DEFAULT_ENABLED_BUILT_INS.contains(OrbHudButtonId.NOTES))
        assertTrue(OrbHudConfig().toggleBuiltIn(OrbHudButtonId.NOTES).isBuiltInEnabled(OrbHudButtonId.NOTES))
    }
}
