package app.cristal.data

import android.app.Notification
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Notifications actives, alimentées par le service d'écoute des notifications. */
class NotificationStore {
    private val _active = MutableStateFlow<List<StatusBarNotification>>(emptyList())
    val active: StateFlow<List<StatusBarNotification>> get() = _active
    private val _badges = MutableStateFlow<Map<String, Int>>(emptyMap())
    val badges: StateFlow<Map<String, Int>> get() = _badges
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> get() = _connected

    fun setConnected(c: Boolean) { _connected.value = c }

    private val _all = MutableStateFlow<List<StatusBarNotification>>(emptyList())
    /** Toutes les notifications, y compris permanentes (minuteurs, appels) : utilisé par la Dynamic Island. */
    val all: StateFlow<List<StatusBarNotification>> get() = _all

    fun update(list: List<StatusBarNotification>) {
        _all.value = list
        val visible = list.filter { isUserFacing(it) }.sortedByDescending { it.postTime }
        _active.value = visible
        val counts = HashMap<String, Int>()
        for (sbn in visible) {
            val n = sbn.notification.number.takeIf { it > 0 } ?: 1
            counts[sbn.packageName] = (counts[sbn.packageName] ?: 0) + n
        }
        _badges.value = counts
    }

    companion object {
        fun isUserFacing(sbn: StatusBarNotification): Boolean {
            val n = sbn.notification
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return false
            if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return false
            if (sbn.packageName == "android" || sbn.packageName == "com.android.systemui") return false
            val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)
            val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)
            return !(title.isNullOrBlank() && text.isNullOrBlank())
        }
    }
}
