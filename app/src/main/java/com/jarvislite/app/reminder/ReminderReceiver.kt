package com.jarvislite.app.reminder

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jarvislite.app.MainActivity
import com.jarvislite.app.R
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.data.SecurePrefsManager
import com.jarvislite.app.model.ReminderItem
import com.jarvislite.app.model.ReminderRepeatMode
import com.jarvislite.app.model.ReminderScheduleHelper

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID).orEmpty().trim()
        if (reminderId.isEmpty()) return

        val appContext = context.applicationContext
        val prefs = SecurePrefsManager(appContext)
        val reminders = prefs.getReminders()
        val item = reminders.firstOrNull { it.id == reminderId } ?: return
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val notifId = item.alarmRequestCode()

        when (intent.action) {
            ReminderScheduler.ACTION_SNOOZE_REMINDER -> {
                nm?.cancel(notifId)
                val nextMs = ReminderScheduler.scheduleSnooze(appContext, item, item.snoozeMinutes)
                val updated = reminders.map {
                    if (it.id == reminderId) it.copy(triggerAtMs = nextMs, enabled = true, completed = false)
                    else it
                }
                prefs.saveReminders(updated)
                runCatching { JarvisEngine.getInstance(appContext).reloadRemindersFromStorage() }
            }

            ReminderScheduler.ACTION_DONE_REMINDER -> {
                nm?.cancel(notifId)
                val now = System.currentTimeMillis()
                val updated = reminders.map {
                    if (it.id != reminderId) {
                        it
                    } else if (it.repeatMode == ReminderRepeatMode.ONCE) {
                        ReminderScheduler.cancelReminder(appContext, it)
                        it.copy(completed = true, enabled = false, lastFiredAtMs = now)
                    } else {
                        val nextMs = ReminderScheduleHelper.computeNextOccurrenceMs(it, now + 60_000L) ?: it.triggerAtMs
                        val nextItem = it.copy(triggerAtMs = nextMs, lastFiredAtMs = now)
                        ReminderScheduler.scheduleReminder(appContext, nextItem, now)
                        nextItem
                    }
                }
                prefs.saveReminders(updated)
                runCatching { JarvisEngine.getInstance(appContext).reloadRemindersFromStorage() }
            }

            ReminderScheduler.ACTION_FIRE_REMINDER -> {
                if (!item.enabled || item.completed) return
                val now = System.currentTimeMillis()
                if (item.alertStyle.showNotification) {
                    postReminderNotification(appContext, nm, item, notifId)
                }
                if (item.alertStyle.speakAloud) {
                    runCatching { JarvisEngine.getInstance(appContext).announceTriggeredReminder(item) }
                }
                val updated = reminders.map {
                    if (it.id != reminderId) {
                        it
                    } else if (it.repeatMode == ReminderRepeatMode.ONCE) {
                        it.copy(lastFiredAtMs = now)
                    } else {
                        val nextMs = ReminderScheduleHelper.computeNextOccurrenceMs(it, now + 60_000L)
                            ?: (now + 86_400_000L)
                        val nextItem = it.copy(triggerAtMs = nextMs, lastFiredAtMs = now)
                        ReminderScheduler.scheduleReminder(appContext, nextItem, now)
                        nextItem
                    }
                }
                prefs.saveReminders(updated)
                runCatching { JarvisEngine.getInstance(appContext).reloadRemindersFromStorage() }
            }
        }
    }

    private fun postReminderNotification(
        context: Context,
        nm: NotificationManager?,
        item: ReminderItem,
        notifId: Int
    ) {
        if (nm == null) return
        ReminderScheduler.ensureReminderNotificationChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_ROUTE, MainActivity.ROUTE_REMINDERS)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId + 1,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_SNOOZE_REMINDER
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, item.id)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_DONE_REMINDER
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, item.id)
        }
        val donePi = PendingIntent.getBroadcast(
            context,
            notifId + 3,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = item.notes.ifBlank {
            "${item.category.label} reminder · ${item.repeatMode.label}"
        }

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle("⏰ ${item.title}")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .addAction(0, "Snooze ${item.snoozeMinutes}m", snoozePi)
            .addAction(0, "Done", donePi)
            .apply {
                if (item.alertStyle.vibrate) {
                    setVibrate(longArrayOf(0L, 280L, 160L, 280L))
                }
            }
            .build()

        runCatching { nm.notify(notifId, notification) }
    }
}
