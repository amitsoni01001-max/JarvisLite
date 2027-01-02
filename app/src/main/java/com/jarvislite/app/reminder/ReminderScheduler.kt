package com.jarvislite.app.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jarvislite.app.data.SecurePrefsManager
import com.jarvislite.app.model.ReminderItem
import com.jarvislite.app.model.ReminderScheduleHelper

object ReminderScheduler {

    const val CHANNEL_ID = "jarvislite_reminders"
    const val ACTION_FIRE_REMINDER = "com.jarvislite.app.ACTION_FIRE_REMINDER"
    const val ACTION_SNOOZE_REMINDER = "com.jarvislite.app.ACTION_SNOOZE_REMINDER"
    const val ACTION_DONE_REMINDER = "com.jarvislite.app.ACTION_DONE_REMINDER"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"

    fun canScheduleExactAlarms(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return@runCatching false
                am.canScheduleExactAlarms()
            } else {
                true
            }
        }.getOrDefault(false)
    }

    fun ensureReminderNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "J.A.R.V.I.S. Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled reminders and voice alerts from JarvisLite"
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun scheduleReminder(
        context: Context,
        item: ReminderItem,
        nowMs: Long = System.currentTimeMillis()
    ): Long? {
        val appContext = context.applicationContext
        ensureReminderNotificationChannel(appContext)
        cancelReminder(appContext, item)
        val fireAtMs = ReminderScheduleHelper.computeEffectiveAlarmMs(item, nowMs) ?: return null
        scheduleExactOrFallback(appContext, item.id, item.alarmRequestCode(), fireAtMs)
        return fireAtMs
    }

    fun scheduleSnooze(
        context: Context,
        item: ReminderItem,
        snoozeMinutes: Int
    ): Long {
        val appContext = context.applicationContext
        ensureReminderNotificationChannel(appContext)
        val validMin = snoozeMinutes.coerceIn(1, 120)
        val fireAtMs = System.currentTimeMillis() + validMin * 60_000L
        scheduleExactOrFallback(appContext, item.id, item.alarmRequestCode(), fireAtMs)
        return fireAtMs
    }

    fun cancelReminder(context: Context, item: ReminderItem) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildFirePendingIntent(appContext, item.id, item.alarmRequestCode())
        runCatching { am.cancel(pi) }
    }

    fun rescheduleAll(context: Context) {
        val appContext = context.applicationContext
        ensureReminderNotificationChannel(appContext)
        val prefs = SecurePrefsManager(appContext)
        val reminders = prefs.getReminders()
        val now = System.currentTimeMillis()
        reminders.forEach { item ->
            if (item.enabled && !item.completed) {
                scheduleReminder(appContext, item, now)
            }
        }
    }

    private fun scheduleExactOrFallback(
        context: Context,
        reminderId: String,
        requestCode: Int,
        fireAtMs: Long
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildFirePendingIntent(context, reminderId, requestCode)
        val canExact = canScheduleExactAlarms(context)
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAtMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAtMs, pi)
            }
        } catch (_: SecurityException) {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAtMs, pi) }
        }
    }

    private fun buildFirePendingIntent(
        context: Context,
        reminderId: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
