package com.jarvislite.app.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ReminderRepeatMode(val id: String, val label: String, val labelHi: String) {
    ONCE("once", "Once", "एक बार"),
    DAILY("daily", "Daily", "रोज़ाना"),
    WEEKDAYS("weekdays", "Weekdays", "सोम-शुक्र"),
    WEEKLY("weekly", "Weekly", "हर हफ्ते"),
    CUSTOM_DAYS("custom_days", "Custom", "कस्टम दिन");

    companion object {
        fun fromId(id: String?): ReminderRepeatMode {
            val clean = id?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull {
                it.id == clean || it.label.equals(clean, ignoreCase = true)
            } ?: when (clean) {
                "everyday", "every day", "roz", "har roz", "har din" -> DAILY
                "weekday", "mon-fri", "mon_fri", "workdays" -> WEEKDAYS
                "week", "every week", "har hafte" -> WEEKLY
                "custom", "days" -> CUSTOM_DAYS
                else -> ONCE
            }
        }
    }
}

enum class ReminderAlertStyle(
    val id: String,
    val label: String,
    val speakAloud: Boolean,
    val showNotification: Boolean,
    val vibrate: Boolean
) {
    VOICE_AND_NOTIFICATION("voice_notif", "Voice + Alert", true, true, true),
    NOTIFICATION_ONLY("notif_only", "Alert Only", false, true, true),
    VOICE_AND_VIBRATE("voice_vibrate", "Voice + Vibrate", true, true, true);

    companion object {
        fun fromId(id: String?): ReminderAlertStyle {
            val clean = id?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: VOICE_AND_NOTIFICATION
        }
    }
}

enum class ReminderCategory(val id: String, val label: String, val colorArgb: Long) {
    PERSONAL("personal", "Personal", 0xFF38BDF8),
    WORK("work", "Work", 0xFFF59E0B),
    HEALTH("health", "Health", 0xFF10F088),
    URGENT("urgent", "Urgent", 0xFFFF4D6D);

    companion object {
        fun fromId(id: String?): ReminderCategory {
            val clean = id?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull {
                it.id == clean || it.label.equals(clean, ignoreCase = true)
            } ?: when (clean) {
                "medicine", "health", "dawai", "fitness", "gym" -> HEALTH
                "office", "meeting", "business", "job" -> WORK
                "important", "high", "priority", "emergency" -> URGENT
                else -> PERSONAL
            }
        }
    }
}

data class ReminderItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val triggerAtMs: Long,
    val repeatMode: ReminderRepeatMode = ReminderRepeatMode.ONCE,
    val customDaysOfWeek: Set<Int> = emptySet(),
    val alertStyle: ReminderAlertStyle = ReminderAlertStyle.VOICE_AND_NOTIFICATION,
    val snoozeMinutes: Int = 10,
    val leadMinutes: Int = 0,
    val category: ReminderCategory = ReminderCategory.PERSONAL,
    val enabled: Boolean = true,
    val completed: Boolean = false,
    val createdAtMs: Long = 0L,
    val lastFiredAtMs: Long = 0L
) {
    fun alarmRequestCode(): Int = (id.hashCode() and 0x7FFFFFFF).coerceAtLeast(1000)

    fun sanitized(): ReminderItem {
        val cleanTitle = title.replace(Regex("\\s+"), " ").trim().take(140).ifBlank { "Reminder" }
        val cleanNotes = notes.replace(Regex("\\t+"), " ").trim().take(320)
        val validSnooze = SNOOZE_OPTIONS.minByOrNull { kotlin.math.abs(it - snoozeMinutes) } ?: 10
        val validLead = if (leadMinutes in LEAD_OPTIONS) leadMinutes else 0
        val validDays = customDaysOfWeek.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet()
        return copy(
            title = cleanTitle,
            notes = cleanNotes,
            snoozeMinutes = validSnooze,
            leadMinutes = validLead,
            customDaysOfWeek = validDays
        )
    }

    companion object {
        val SNOOZE_OPTIONS = listOf(5, 10, 15, 30)
        val LEAD_OPTIONS = listOf(0, 5, 10, 15)
    }
}

data class ReminderDefaults(
    val alertStyle: ReminderAlertStyle = ReminderAlertStyle.VOICE_AND_NOTIFICATION,
    val snoozeMinutes: Int = 10,
    val leadMinutes: Int = 0,
    val category: ReminderCategory = ReminderCategory.PERSONAL,
    val speakTitleOnFire: Boolean = true
) {
    fun sanitized(): ReminderDefaults {
        val validSnooze = ReminderItem.SNOOZE_OPTIONS.minByOrNull { kotlin.math.abs(it - snoozeMinutes) } ?: 10
        val validLead = if (leadMinutes in ReminderItem.LEAD_OPTIONS) leadMinutes else 0
        return copy(snoozeMinutes = validSnooze, leadMinutes = validLead)
    }
}

object ReminderScheduleHelper {
    const val MAX_REMINDERS = 80
    private const val ONE_MIN_MS = 60_000L
    private const val MIN_FUTURE_BUFFER_MS = 1_500L

    fun computeEffectiveAlarmMs(item: ReminderItem, nowMs: Long): Long? {
        if (!item.enabled || item.completed) return null
        val nextOccurrenceMs = computeNextOccurrenceMs(item, afterMs = nowMs) ?: return null
        if (item.leadMinutes <= 0) return nextOccurrenceMs
        val earlyMs = nextOccurrenceMs - item.leadMinutes * ONE_MIN_MS
        return if (earlyMs > nowMs + MIN_FUTURE_BUFFER_MS) earlyMs else nextOccurrenceMs
    }

    fun computeNextOccurrenceMs(item: ReminderItem, afterMs: Long): Long? {
        if (!item.enabled || item.completed) return null
        val baseTrigger = item.triggerAtMs
        if (item.repeatMode == ReminderRepeatMode.ONCE) {
            return if (baseTrigger > afterMs + MIN_FUTURE_BUFFER_MS) baseTrigger else null
        }

        val targetTimeCal = Calendar.getInstance().apply { timeInMillis = baseTrigger }
        val targetHour = targetTimeCal.get(Calendar.HOUR_OF_DAY)
        val targetMin = targetTimeCal.get(Calendar.MINUTE)
        val targetDayOfWeek = targetTimeCal.get(Calendar.DAY_OF_WEEK)

        if (item.repeatMode == ReminderRepeatMode.WEEKLY) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = baseTrigger
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= afterMs + MIN_FUTURE_BUFFER_MS) {
                val daysDiff = ((afterMs - cal.timeInMillis) / (86_400_000L)).coerceAtLeast(0L)
                val weeksToJump = (daysDiff / 7L).toInt()
                cal.add(Calendar.DAY_OF_YEAR, weeksToJump * 7)
                var guard = 0
                while (cal.timeInMillis <= afterMs + MIN_FUTURE_BUFFER_MS && guard < 10) {
                    cal.add(Calendar.DAY_OF_YEAR, 7)
                    guard++
                }
            }
            // Keep aligned with baseTrigger day-of-week
            while (cal.get(Calendar.DAY_OF_WEEK) != targetDayOfWeek) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }

        val candidate = Calendar.getInstance().apply {
            timeInMillis = afterMs
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, targetMin)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (candidate.timeInMillis <= afterMs + MIN_FUTURE_BUFFER_MS) {
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }

        val allowedDays = when (item.repeatMode) {
            ReminderRepeatMode.DAILY -> emptySet()
            ReminderRepeatMode.WEEKDAYS -> setOf(
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY
            )
            ReminderRepeatMode.CUSTOM_DAYS -> item.customDaysOfWeek.filter {
                it in Calendar.SUNDAY..Calendar.SATURDAY
            }.toSet()
            else -> emptySet()
        }

        if (allowedDays.isEmpty()) {
            return candidate.timeInMillis
        }

        for (i in 0 until 14) {
            if (candidate.get(Calendar.DAY_OF_WEEK) in allowedDays &&
                candidate.timeInMillis > afterMs + MIN_FUTURE_BUFFER_MS
            ) {
                return candidate.timeInMillis
            }
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        return candidate.timeInMillis
    }

    fun formatRelativeTime(triggerAtMs: Long, nowMs: Long, isHindi: Boolean): String {
        val diffMs = triggerAtMs - nowMs
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        val dateFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        val triggerDate = Date(triggerAtMs)

        if (diffMs < 0L) {
            val minsAgo = (-diffMs / ONE_MIN_MS).coerceAtLeast(1L)
            return if (isHindi) {
                if (minsAgo < 60L) "$minsAgo मिनट पहले" else dateFmt.format(triggerDate)
            } else {
                if (minsAgo < 60L) "${minsAgo}m ago" else dateFmt.format(triggerDate)
            }
        }
        if (diffMs < 60_000L) {
            return if (isHindi) "1 मिनट में" else "In <1 min"
        }
        if (diffMs < 3_600_000L) {
            val mins = ((diffMs + 30_000L) / ONE_MIN_MS).coerceAtLeast(1L)
            return if (isHindi) "$mins मिनट में" else "In $mins min"
        }

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val trgCal = Calendar.getInstance().apply { timeInMillis = triggerAtMs }
        val sameYear = nowCal.get(Calendar.YEAR) == trgCal.get(Calendar.YEAR)
        val dayDiff = if (sameYear) {
            trgCal.get(Calendar.DAY_OF_YEAR) - nowCal.get(Calendar.DAY_OF_YEAR)
        } else {
            ((triggerAtMs - nowMs) / 86_400_000L).toInt()
        }

        return when (dayDiff) {
            0 -> if (isHindi) "आज, ${timeFmt.format(triggerDate)}" else "Today, ${timeFmt.format(triggerDate)}"
            1 -> if (isHindi) "कल, ${timeFmt.format(triggerDate)}" else "Tomorrow, ${timeFmt.format(triggerDate)}"
            else -> dateFmt.format(triggerDate)
        }
    }

    fun formatDayChips(days: Set<Int>): String {
        val ordered = listOf(
            Calendar.MONDAY to "Mon",
            Calendar.TUESDAY to "Tue",
            Calendar.WEDNESDAY to "Wed",
            Calendar.THURSDAY to "Thu",
            Calendar.FRIDAY to "Fri",
            Calendar.SATURDAY to "Sat",
            Calendar.SUNDAY to "Sun"
        )
        return ordered.filter { it.first in days }.joinToString(", ") { it.second }
    }
}
