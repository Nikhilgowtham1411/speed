package com.nikhil.speed

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotifFilterService : NotificationListenerService() {
    private val alwaysAllow = setOf(
        "android", "com.android.systemui", "com.android.phone", "com.android.server.telecom",
        "com.google.android.dialer", "com.android.incallui", "com.android.providers.downloads"
    )
    private var registered = false
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (Store.killOnScreenOff(c)) Thread { Store.killOthers(c) }.start()
        }
    }

    private fun shouldBlock(sbn: StatusBarNotification): Boolean {
        if (!Store.blockOthers(this)) return false
        val allowed = Store.allowed(this) ?: return false
        val pkg = sbn.packageName
        if (pkg == packageName || pkg in allowed || pkg in alwaysAllow) return false
        val n = sbn.notification
        if (n.category == Notification.CATEGORY_CALL || n.category == Notification.CATEGORY_ALARM) return false
        if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) return false
        return true
    }

    private fun sweep() {
        try {
            activeNotifications?.forEach { if (shouldBlock(it)) cancelNotification(it.key) }
        } catch (_: Exception) {}
    }

    override fun onListenerConnected() {
        if (!registered) {
            registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
            registered = true
        }
        sweep()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (shouldBlock(sbn)) {
            try { cancelNotification(sbn.key) } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        if (registered) { try { unregisterReceiver(screenOff) } catch (_: Exception) {} ; registered = false }
        super.onDestroy()
    }
}
