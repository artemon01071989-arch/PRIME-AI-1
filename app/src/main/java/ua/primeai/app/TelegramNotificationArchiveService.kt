package ua.primeai.app

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

class TelegramNotificationArchiveService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val packageName = sbn.packageName ?: return
        if (packageName != "org.telegram.messenger" &&
            packageName != "org.thunderdog.challegram" &&
            packageName != "org.telegram.messenger.web") return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val lines = extras.getCharSequenceArray("android.textLines")?.joinToString("\n") { it.toString() }.orEmpty()
        val body = listOf(text, lines).filter { it.isNotBlank() }.distinct().joinToString("\n")
        if (title.isBlank() && body.isBlank()) return

        val prefs = getSharedPreferences("prime_ai_recovery", MODE_PRIVATE)
        val all = runCatching { JSONArray(prefs.getString("recovery_items", "[]")) }.getOrDefault(JSONArray())
        all.put(JSONObject()
            .put("kind", "notification")
            .put("source", "Сповіщення Android")
            .put("package", packageName)
            .put("date", Date(sbn.postTime).toString())
            .put("chat", title)
            .put("text", body))
        prefs.edit().putString("recovery_items", all.toString()).apply()
    }
}
