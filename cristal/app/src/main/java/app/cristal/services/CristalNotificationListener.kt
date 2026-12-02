package app.cristal.services

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.cristal.CristalApp

class CristalNotificationListener : NotificationListenerService() {
    private val store get() = CristalApp.instance.notifications

    override fun onListenerConnected() {
        instance = this
        store.setConnected(true)
        refresh()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        store.setConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val list = runCatching { activeNotifications?.toList() }.getOrNull() ?: emptyList()
        store.update(list)
    }

    companion object {
        @Volatile var instance: CristalNotificationListener? = null
            private set
    }
}
