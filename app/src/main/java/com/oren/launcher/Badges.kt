package com.oren.launcher

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.*

/** Counts notifications per app for the red badges. Nothing is stored or sent. */
class Badges : NotificationListenerService() {
    companion object { var counts by mutableStateOf(mapOf<String, Int>()) }
    override fun onListenerConnected() = count()
    override fun onNotificationPosted(n: StatusBarNotification?) = count()
    override fun onNotificationRemoved(n: StatusBarNotification?) = count()
    override fun onListenerDisconnected() { counts = emptyMap() }
    private fun count() {
        counts = activeNotifications.orEmpty()
            .filter { !it.isOngoing && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .groupingBy { it.packageName }.eachCount()
    }
}
