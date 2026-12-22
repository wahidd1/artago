package id.artago.inspector

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Sample(val source: String, val fields: List<String>, val updated: Boolean)

object Session {
    val sources = MutableStateFlow(emptySet<String>())
    val connected = MutableStateFlow(false)
    val recording = MutableStateFlow(false)
    val samples = MutableStateFlow(emptyList<Sample>())
    val keys = mutableSetOf<String>()

    fun clear() {
        samples.value = emptyList()
        keys.clear()
    }

    fun export() = JSONArray(samples.value.map {
        JSONObject().put("package", it.source).put("update", it.updated)
            .put("title", it.fields[0]).put("text", it.fields[1]).put("bigText", it.fields[2])
    }).toString(2)
}

class Listener : NotificationListenerService() {
    override fun onListenerConnected() { Session.connected.value = true }
    override fun onListenerDisconnected() {
        Session.connected.value = false
        Session.recording.value = false
        requestRebind(ComponentName(this, Listener::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!Session.recording.value || sbn.packageName !in Session.sources.value) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val fields = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
            .map { n.extras.getCharSequence(it)?.toString().orEmpty() }
        val masked = Pattern.mask(fields) ?: return
        val sample = Sample(sbn.packageName, masked, !Session.keys.add(sbn.key))
        Session.samples.value = listOf(sample) + Session.samples.value
        if (Session.samples.value.size >= 100) Session.recording.value = false
    }
}
