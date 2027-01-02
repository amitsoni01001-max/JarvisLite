package com.jarvislite.app.linked

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jarvislite.app.model.LinkedAppNotificationEntry
import com.jarvislite.app.safety.SensitiveAppBlocklist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Background NotificationListenerService bridge that captures sanitized notifications
 * (including MessagingStyle chats for WhatsApp/Telegram/SMS/Slack) from non-sensitive
 * apps so J.A.R.V.I.S. can answer voice queries about linked apps WITHOUT opening them.
 */
class JarvisNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _isConnected.value = true
        refreshActiveNotificationsNow()
    }

    override fun onListenerDisconnected() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val entry = extractEntry(sbn) ?: return
        LinkedAppDataVault.recordNotification(entry)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName?.trim().orEmpty()
        if (pkg.isEmpty() || pkg == packageName) return
        val notifId = sbn.key ?: "${pkg}_${sbn.id}"
        LinkedAppDataVault.markNotificationRemoved(pkg, notifId)
    }

    fun refreshActiveNotificationsNow() {
        runCatching {
            val active = activeNotifications ?: return
            val entries = active.mapNotNull { extractEntry(it) }
            LinkedAppDataVault.syncActiveNotifications(entries)
        }
    }

    private fun extractEntry(sbn: StatusBarNotification): LinkedAppNotificationEntry? {
        val pkg = sbn.packageName?.trim().orEmpty()
        if (pkg.isEmpty() || pkg == packageName) return null
        if (SensitiveAppBlocklist.isBlockedPackage(pkg)) return null

        val notification = sbn.notification ?: return null
        if ((notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return null
        val category = notification.category
        if (category == Notification.CATEGORY_SERVICE || category == Notification.CATEGORY_TRANSPORT) return null

        val extras = notification.extras ?: return null
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        var sender = convTitle
        var bodyText = if (bigText.isNotEmpty()) bigText else rawText

        // Support Android MessagingStyle bundles (WhatsApp, Telegram, Instagram, Slack, SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                @Suppress("DEPRECATION")
                val msgArr = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                if (!msgArr.isNullOrEmpty()) {
                    val lastBundle = msgArr.lastOrNull() as? Bundle
                    val msgText = lastBundle?.getCharSequence("text")?.toString()?.trim().orEmpty()
                    val msgSender = lastBundle?.getCharSequence("sender")?.toString()?.trim().orEmpty()
                    if (msgText.isNotEmpty()) bodyText = msgText
                    if (msgSender.isNotEmpty()) sender = msgSender
                }
            }
        }

        val title = rawTitle.ifBlank { convTitle }
        if (title.isBlank() && bodyText.isBlank()) return null

        return LinkedAppNotificationEntry(
            id = sbn.key ?: "${pkg}_${sbn.id}",
            packageName = pkg,
            title = title,
            text = bodyText,
            subText = subText,
            sender = sender,
            timestampMs = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
            isActive = true
        )
    }

    companion object {
        @Volatile
        var instance: JarvisNotificationListenerService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isNotificationListenerEnabled(context: Context): Boolean {
            return runCatching {
                val flat = Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners"
                ) ?: return false
                val target = ComponentName(context, JarvisNotificationListenerService::class.java).flattenToString()
                val shortTarget = "${context.packageName}/${JarvisNotificationListenerService::class.java.name}"
                flat.split(':').any { it.equals(target, ignoreCase = true) || it.equals(shortTarget, ignoreCase = true) }
            }.getOrDefault(false)
        }
    }
}
