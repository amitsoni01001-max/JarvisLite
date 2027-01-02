package com.jarvislite.app

import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.ai.ReminderParser
import com.jarvislite.app.ai.ShortReplyFormatter
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.PlannedStep
import com.jarvislite.app.model.ReminderCategory
import com.jarvislite.app.model.ReminderItem
import com.jarvislite.app.model.ReminderRepeatMode
import com.jarvislite.app.model.ReminderScheduleHelper
import com.jarvislite.app.model.TaskPlanFormatter
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import com.jarvislite.app.scanner.ScanMode
import com.jarvislite.app.scanner.VisualPromptBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class V99UpgradeTest {

    @Test
    fun reminderScheduleHelperHandlesRecurrenceLeadTimeAndSanitization() {
        val raw = ReminderItem(
            id = "r1",
            title = "   Dawai   khana\t  ",
            triggerAtMs = 1_000_000L,
            snoozeMinutes = 12,
            leadMinutes = 7,
            customDaysOfWeek = setOf(Calendar.MONDAY, 99, -1)
        ).sanitized()
        assertEquals("Dawai khana", raw.title)
        assertEquals(10, raw.snoozeMinutes) // nearest valid option in 5,10,15,30
        assertEquals(0, raw.leadMinutes) // invalid lead resets to 0
        assertEquals(setOf(Calendar.MONDAY), raw.customDaysOfWeek)

        // Friday 18:00 -> WEEKDAYS next occurrence after 19:00 must jump to Monday 18:00
        val fridayCal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 18, 0, 0) // Jan 1, 2027 is Friday
            set(Calendar.MILLISECOND, 0)
        }
        val weekdayItem = ReminderItem(
            id = "wk1",
            title = "Standup",
            triggerAtMs = fridayCal.timeInMillis,
            repeatMode = ReminderRepeatMode.WEEKDAYS,
            leadMinutes = 10
        )
        val afterFri = fridayCal.timeInMillis + 3_600_000L
        val nextOccurrence = ReminderScheduleHelper.computeNextOccurrenceMs(weekdayItem, afterFri)
        assertNotNull(nextOccurrence)
        val nextCal = Calendar.getInstance().apply { timeInMillis = nextOccurrence!! }
        assertEquals(Calendar.MONDAY, nextCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(18, nextCal.get(Calendar.HOUR_OF_DAY))

        val effective = ReminderScheduleHelper.computeEffectiveAlarmMs(weekdayItem, afterFri)
        assertEquals(nextOccurrence!! - 10 * 60_000L, effective)

        // Past ONCE reminder returns null
        val pastOnce = ReminderItem(
            id = "once1",
            title = "Old",
            triggerAtMs = afterFri - 10_000L,
            repeatMode = ReminderRepeatMode.ONCE
        )
        assertNull(ReminderScheduleHelper.computeNextOccurrenceMs(pastOnce, afterFri))

        // Disabled reminder returns null
        assertNull(ReminderScheduleHelper.computeEffectiveAlarmMs(weekdayItem.copy(enabled = false), afterFri))
        assertEquals("Mon, Wed", ReminderScheduleHelper.formatDayChips(setOf(Calendar.WEDNESDAY, Calendar.MONDAY)))
    }

    @Test
    fun reminderParserSupportsHindiEnglishStructuredAndListQueries() {
        val nowCal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 2, 10, 0, 0) // Saturday 10:00 AM
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis

        val listReq = ReminderParser.parseVoiceOrTarget("mere reminders dikhao", nowMs)
        assertNotNull(listReq)
        assertTrue(listReq!!.isListQuery)

        val relReq = ReminderParser.parseVoiceOrTarget("20 minute baad dawai khana yaad dilana", nowMs)
        assertNotNull(relReq)
        assertEquals(nowMs + 20 * 60_000L, relReq!!.triggerAtMs)
        assertEquals(ReminderCategory.HEALTH, relReq.category)
        assertTrue(relReq.title.contains("Dawai", ignoreCase = true))

        val dailyReq = ReminderParser.parseVoiceOrTarget("har roz raat 10 baje medicine ka reminder lagao", nowMs)
        assertNotNull(dailyReq)
        assertEquals(ReminderRepeatMode.DAILY, dailyReq!!.repeatMode)
        assertEquals(ReminderCategory.HEALTH, dailyReq.category)
        val dailyCal = Calendar.getInstance().apply { timeInMillis = dailyReq.triggerAtMs }
        assertEquals(22, dailyCal.get(Calendar.HOUR_OF_DAY))

        val structReq = ReminderParser.parseVoiceOrTarget("+15m|Client Call|once|work", nowMs)
        assertNotNull(structReq)
        assertEquals("Client Call", structReq!!.title)
        assertEquals(ReminderCategory.WORK, structReq.category)
        assertEquals(nowMs + 15 * 60_000L, structReq.triggerAtMs)

        val kalReq = ReminderParser.parseVoiceOrTarget("kal subah 9 baje report submit ka reminder set karo", nowMs)
        assertNotNull(kalReq)
        val kalCal = Calendar.getInstance().apply { timeInMillis = kalReq!!.triggerAtMs }
        assertEquals(3, kalCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, kalCal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun localCommandParserAndSafetyPolicyHandleRemindersScannerAndSms() {
        val remAction = LocalCommandParser.parse("15 minute baad meeting ka reminder lagao")
        assertNotNull(remAction)
        assertEquals(ActionType.SET_REMINDER, remAction!!.action)
        assertTrue(SafetyPolicy.evaluate(remAction, "com.android.launcher", confirmAllActions = false) is SafetyDecision.Allow)

        val docScan = LocalCommandParser.parse("document scan karo")
        assertNotNull(docScan)
        assertEquals(ActionType.OPEN_SCANNER, docScan!!.action)
        assertEquals("document", docScan.target)

        val lensScan = LocalCommandParser.parse("kuch scan karke search karo")
        assertNotNull(lensScan)
        assertEquals(ActionType.OPEN_SCANNER, lensScan!!.action)
        assertEquals("lens", lensScan.target)

        val ocrScan = LocalCommandParser.parse("ocr scan kholo")
        assertNotNull(ocrScan)
        assertEquals(ActionType.OPEN_SCANNER, ocrScan!!.action)
        assertEquals("ocr", ocrScan.target)

        val smsAction = LocalCommandParser.parse("Rahul ko SMS bhejo hello kaise ho")
        assertNotNull(smsAction)
        assertEquals(ActionType.SEND_SMS, smsAction!!.action)
        assertEquals("Rahul|hello kaise ho", smsAction.target)
        assertTrue(
            SafetyPolicy.evaluate(smsAction, "com.android.launcher", confirmAllActions = false)
                is SafetyDecision.RequireConfirmation
        )

        // Ensure existing camera / WhatsApp / screenshot actions are not hijacked
        assertEquals(ActionType.TAKE_SCREENSHOT, LocalCommandParser.parse("screenshot lo")?.action)
        assertEquals(ActionType.OPEN_CAMERA, LocalCommandParser.parse("selfie camera")?.action)
        assertEquals(ActionType.SEND_WHATSAPP, LocalCommandParser.parse("Rahul ko whatsapp message hi")?.action)

        // Ensure Financial Shield stays 100% hard-blocked on live screen actions
        val readAction = AssistantAction(ActionType.SCREEN_ACTION, "screen_action", "read_screen:total", "", "{}")
        assertTrue(
            SafetyPolicy.evaluate(readAction, "com.phonepe.app", confirmAllActions = false, screenCastEnabled = true)
                is SafetyDecision.HardBlock
        )
        assertTrue(
            SafetyPolicy.evaluate(
                readAction,
                "com.android.chrome",
                confirmAllActions = false,
                screenCastEnabled = true,
                blockedPaymentSiteLabel = "razorpay.com"
            ) is SafetyDecision.HardBlock
        )
    }

    @Test
    fun scannerModelsFormattersAndOrbDefaultsAreConsistent() {
        assertEquals(ScanMode.DOCUMENT, ScanMode.fromId("document"))
        assertEquals(ScanMode.LENS_SEARCH, ScanMode.fromId("visual_search"))
        assertEquals(ScanMode.OCR_TEXT, ScanMode.fromId("ocr"))
        assertEquals(ScanMode.SMART_SOLVE, ScanMode.fromId("math_solve"))

        val scanPrompt = VisualPromptBuilder.buildScannerPrompt(ScanMode.LENS_SEARCH, "Yeh dawai kya hai?", "hi-IN", "बॉस")
        assertTrue(scanPrompt.contains("बॉस"))
        assertTrue(scanPrompt.contains("OTP"))

        val screenPrompt = VisualPromptBuilder.buildLiveScreenPrompt("Explain chart", "Chrome", "en-IN", "Mr. Amit")
        assertTrue(screenPrompt.contains("Chrome"))
        assertTrue(screenPrompt.contains("Mr. Amit"))
        assertTrue(screenPrompt.contains("UPI PIN"))

        // ShortReplyFormatter & TaskPlanFormatter cover new actions
        assertEquals("Reminder set.", ShortReplyFormatter.formatFinalActionReply(ActionType.SET_REMINDER, "2027-01-02 10:00|Test", ""))
        assertEquals("Scanner open.", ShortReplyFormatter.formatFinalActionReply(ActionType.OPEN_SCANNER, "document", ""))
        assertEquals("SMS open.", ShortReplyFormatter.formatFinalActionReply(ActionType.SEND_SMS, "Rahul|Hi", ""))

        val hiRem = TaskPlanFormatter.formatStepTitle(PlannedStep(ActionType.SET_REMINDER, "set_reminder", "list", ""), "hi-IN")
        assertEquals("Reminders dikhao", hiRem)
        val enScan = TaskPlanFormatter.formatStepTitle(PlannedStep(ActionType.OPEN_SCANNER, "open_scanner", "lens", ""), "en-IN")
        assertEquals("Open Visual Lens", enScan)

        // Orb HUD keeps v9.9 shortcuts available for customization (clean 4-option default in v10.0.4)
        assertTrue(OrbHudButtonId.ASK_SCREEN in OrbHudButtonId.entries)
        assertTrue(OrbHudButtonId.SCANNER in OrbHudButtonId.entries)
        assertTrue(OrbHudButtonId.REMINDER in OrbHudButtonId.entries)
        assertFalse(OrbHudButtonId.ASK_SCREEN in OrbHudConfig.DEFAULT_ENABLED_BUILT_INS)
        assertFalse(OrbHudButtonId.SCANNER in OrbHudConfig.DEFAULT_ENABLED_BUILT_INS)
        assertFalse(OrbHudButtonId.REMINDER in OrbHudConfig.DEFAULT_ENABLED_BUILT_INS)
        assertTrue(OrbHudConfig().toggleBuiltIn(OrbHudButtonId.ASK_SCREEN).isBuiltInEnabled(OrbHudButtonId.ASK_SCREEN))
        assertFalse(OrbHudButtonId.fromId("ask_screen") == null)
    }

    @Test
    fun permanentHumorRuleTogglesIndependentlyAndAppliesWittyReplies() {
        val lockedOnly = com.jarvislite.app.ai.CustomInstructionFormatter.LOCKED_BUILTIN_RULES
        val promptOn = com.jarvislite.app.ai.CustomInstructionFormatter.formatForPrompt(
            lockedOnly,
            enabled = false,
            humorEnabled = true
        )
        val promptOff = com.jarvislite.app.ai.CustomInstructionFormatter.formatForPrompt(
            lockedOnly,
            enabled = false,
            humorEnabled = false
        )
        assertTrue(promptOn.contains("hansi-majak", ignoreCase = true))
        assertFalse(promptOff.contains("hansi-majak", ignoreCase = true))

        val reminderOn = com.jarvislite.app.ai.CustomInstructionFormatter.formatTurnReminder(
            lockedOnly,
            enabled = false,
            suggestedHonorific = "बॉस",
            humorEnabled = true
        )
        val reminderOff = com.jarvislite.app.ai.CustomInstructionFormatter.formatTurnReminder(
            lockedOnly,
            enabled = false,
            suggestedHonorific = "बॉस",
            humorEnabled = false
        )
        assertTrue(reminderOn.contains("Humor Mode ON"))
        assertTrue(reminderOn.contains("बॉस"))
        assertFalse(reminderOff.contains("Humor Mode ON"))

        val wittyHi = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.TOGGLE_FLASHLIGHT,
            target = "on",
            fallbackReply = "",
            localeTag = "hi-IN",
            preferredAddress = "बॉस",
            humorEnabled = true,
            humorSeed = 0
        )
        val plainHi = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.TOGGLE_FLASHLIGHT,
            target = "on",
            fallbackReply = "",
            localeTag = "hi-IN",
            preferredAddress = "बॉस",
            humorEnabled = false
        )
        assertTrue(wittyHi.contains("बॉस"))
        assertTrue(wittyHi != plainHi)

        val smsCalm = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.SEND_SMS,
            target = "Rahul|Hi",
            fallbackReply = "",
            localeTag = "en-IN",
            preferredAddress = "Sir",
            humorEnabled = true,
            humorSeed = 0
        )
        val smsPlain = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.SEND_SMS,
            target = "Rahul|Hi",
            fallbackReply = "",
            localeTag = "en-IN",
            preferredAddress = "Sir",
            humorEnabled = false
        )
        assertEquals(smsPlain, smsCalm)
    }
}
