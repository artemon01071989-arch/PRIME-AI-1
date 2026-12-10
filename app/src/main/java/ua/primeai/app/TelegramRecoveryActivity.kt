package ua.primeai.app

import android.app.Activity
import android.app.Notification
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TelegramRecoveryActivity : Activity() {
    private val gold = 0xffe9b949.toInt()
    private val bg = 0xff0f0f0f.toInt()
    private val panel = 0xff202020.toInt()
    private val prefs by lazy { getSharedPreferences("prime_ai_recovery", MODE_PRIVATE) }
    private lateinit var body: LinearLayout
    private val items = JSONArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(12))
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val back = TextView(this).apply {
            text = "‹"
            textSize = 34f
            setTextColor(gold)
            setPadding(dp(8), 0, dp(18), 0)
            setOnClickListener { finish() }
        }
        header.addView(back)
        header.addView(TextView(this).apply {
            text = "TELEGRAM RECOVERY"
            textSize = 20f
            setTextColor(gold)
        })
        root.addView(header)
        root.addView(TextView(this).apply {
            text = "Пошук доступних копій твоїх повідомлень і медіафайлів. PRIME AI не обходить захист Telegram і не може завантажити з серверів повідомлення, видалені з твого акаунта."
            textSize = 13f
            setTextColor(0xffd0c8b8.toInt())
            setPadding(dp(4), dp(8), dp(4), dp(12))
        })
        val scroll = ScrollView(this)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        button("ІМПОРТУВАТИ ЕКСПОРТ TELEGRAM (JSON / HTML)") { pickExport() }
        button("СКАНУВАТИ ВИБРАНУ ПАПКУ TELEGRAM") { pickFolder() }
        button("УВІМКНУТИ ЗБЕРЕЖЕННЯ СПОВІЩЕНЬ") { openNotificationSettings() }
        button("ПЕРЕГЛЯНУТИ ЗНАЙДЕНЕ") { showArchive() }
        button("ЕКСПОРТУВАТИ АРХІВ PRIME AI") { exportArchive() }

        val count = prefs.getString("recovery_items", "[]")?.let { runCatching { JSONArray(it).length() }.getOrDefault(0) } ?: 0
        body.addView(TextView(this).apply {
            text = "Збережено записів в архіві: $count\n\nВажливо: Android не дозволяє PRIME AI читати приватну папку /data/data інших програм. Доступ до файлів надається лише до папок, які ти сам вибереш."
            textSize = 13f
            setTextColor(0xffb5b0a5.toInt())
            setPadding(dp(12), dp(14), dp(12), dp(14))
            setBackgroundColor(panel)
        })
    }

    private fun button(label: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = label
            setTextColor(gold)
            setOnClickListener { action() }
        }
        body.addView(b, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
    }

    private fun pickExport() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "text/html", "text/plain"))
        }
        startActivityForResult(i, REQ_EXPORT)
    }

    private fun pickFolder() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        startActivityForResult(i, REQ_FOLDER)
    }

    private fun openNotificationSettings() {
        Toast.makeText(this, "У налаштуваннях Android знайди PRIME AI та дозволь доступ до сповіщень. Це збереже лише нові сповіщення після ввімкнення.", Toast.LENGTH_LONG).show()
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        when (requestCode) {
            REQ_EXPORT -> {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) { }
                importExport(uri)
            }
            REQ_FOLDER -> {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                } catch (_: Exception) { }
                scanFolder(uri)
            }
            REQ_SAVE -> writeArchive(uri)
        }
    }

    private fun importExport(uri: Uri) {
        try {
            val raw = contentResolver.openInputStream(uri)?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()
            if (raw.isBlank()) throw IllegalArgumentException("Файл порожній")
            val imported = if (raw.trimStart().startsWith("{") || raw.trimStart().startsWith("[")) {
                parseTelegramJson(raw)
            } else {
                parseTelegramHtml(raw)
            }
            saveItems(imported)
            Toast.makeText(this, "Імпортовано записів: ${imported.length()}", Toast.LENGTH_LONG).show()
            render()
        } catch (e: Exception) {
            Toast.makeText(this, "Не вдалося прочитати експорт: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun parseTelegramJson(raw: String): JSONArray {
        val out = JSONArray()
        val root = if (raw.trimStart().startsWith("[")) JSONObject().put("messages", JSONArray(raw)) else JSONObject(raw)
        val chats = root.optJSONObject("chats")?.optJSONArray("list")
        if (chats != null) {
            for (c in 0 until chats.length()) {
                val chat = chats.optJSONObject(c) ?: continue
                val title = chat.optString("name", "Чат Telegram")
                val msgs = chat.optJSONArray("messages") ?: continue
                for (m in 0 until msgs.length()) {
                    val msg = msgs.optJSONObject(m) ?: continue
                    val text = extractText(msg.opt("text"))
                    if (text.isNotBlank() || msg.has("file")) {
                        out.put(JSONObject()
                            .put("kind", "message")
                            .put("source", "Експорт Telegram")
                            .put("chat", title)
                            .put("date", msg.optString("date"))
                            .put("from", msg.optString("from"))
                            .put("text", text)
                            .put("file", msg.optString("file")))
                    }
                }
            }
        } else {
            val msgs = root.optJSONArray("messages") ?: JSONArray()
            for (m in 0 until msgs.length()) {
                val msg = msgs.optJSONObject(m) ?: continue
                val text = extractText(msg.opt("text"))
                if (text.isNotBlank() || msg.has("file")) {
                    out.put(JSONObject().put("kind", "message").put("source", "Імпортований JSON")
                        .put("date", msg.optString("date")).put("from", msg.optString("from"))
                        .put("text", text).put("file", msg.optString("file")))
                }
            }
        }
        return out
    }

    private fun extractText(value: Any?): String {
        return when (value) {
            is String -> value
            is JSONArray -> buildString {
                for (i in 0 until value.length()) {
                    val part = value.opt(i)
                    append(if (part is JSONObject) part.optString("text") else part?.toString().orEmpty())
                }
            }
            else -> value?.toString().orEmpty()
        }
    }

    private fun parseTelegramHtml(raw: String): JSONArray {
        val out = JSONArray()
        val doc = Jsoup.parse(raw)
        val messages = doc.select(".message")
        for (node in messages) {
            val text = node.text().trim()
            if (text.isNotBlank()) out.put(JSONObject()
                .put("kind", "message")
                .put("source", "Експорт HTML Telegram")
                .put("date", node.select(".date").attr("title"))
                .put("text", text))
        }
        if (out.length() == 0) {
            val text = doc.body().text().take(10000)
            if (text.isNotBlank()) out.put(JSONObject().put("kind", "html_document").put("source", "HTML файл").put("text", text))
        }
        return out
    }

    private fun scanFolder(uri: Uri) {
        val root = DocumentFile.fromTreeUri(this, uri) ?: return
        val out = JSONArray()
        var visited = 0
        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 8 || visited > 2500) return
            for (file in dir.listFiles()) {
                if (visited++ > 2500) break
                if (file.isDirectory) walk(file, depth + 1)
                else {
                    val name = file.name ?: "файл"
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext in MEDIA_EXTENSIONS) {
                        out.put(JSONObject()
                            .put("kind", "media_file")
                            .put("source", "Папка, вибрана користувачем")
                            .put("name", name)
                            .put("uri", file.uri.toString())
                            .put("mime", file.type ?: "")
                            .put("size", file.length()))
                    }
                }
            }
        }
        walk(root, 0)
        saveItems(out)
        Toast.makeText(this, "Знайдено медіафайлів і документів: ${out.length()}", Toast.LENGTH_LONG).show()
        render()
    }

    private fun saveItems(newItems: JSONArray) {
        val all = runCatching { JSONArray(prefs.getString("recovery_items", "[]")) }.getOrDefault(JSONArray())
        for (i in 0 until newItems.length()) all.put(newItems.getJSONObject(i))
        prefs.edit().putString("recovery_items", all.toString()).apply()
    }

    private fun showArchive() {
        val all = runCatching { JSONArray(prefs.getString("recovery_items", "[]")) }.getOrDefault(JSONArray())
        val text = buildString {
            append("Записів в архіві: ${all.length()}\n\n")
            for (i in 0 until minOf(all.length(), 80)) {
                val item = all.optJSONObject(i) ?: continue
                append("• ${item.optString("source")}\n")
                if (item.has("chat")) append("Чат: ${item.optString("chat")}\n")
                if (item.has("date")) append("Дата: ${item.optString("date")}\n")
                if (item.has("name")) append("Файл: ${item.optString("name")}\n")
                if (item.has("text")) append(item.optString("text").take(450)).append("\n")
                append("\n")
            }
        }
        android.app.AlertDialog.Builder(this).setTitle("Архів відновлення")
            .setMessage(text.ifBlank { "Поки нічого не знайдено." })
            .setPositiveButton("Закрити", null).show()
    }

    private fun exportArchive() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "prime_ai_telegram_recovery.json")
        }
        startActivityForResult(i, REQ_SAVE)
    }

    private fun writeArchive(uri: Uri) {
        val all = prefs.getString("recovery_items", "[]").orEmpty()
        contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(all) }
        Toast.makeText(this, "Архів збережено", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        if (intent?.getBooleanExtra("export_pending", false) == true) {
            intent.removeExtra("export_pending")
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQ_EXPORT = 701
        private const val REQ_FOLDER = 702
        private const val REQ_SAVE = 703
        private val MEDIA_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "gif", "mp4", "mov", "mkv", "webm",
            "pdf", "doc", "docx", "xls", "xlsx", "txt", "ogg", "mp3", "m4a", "opus"
        )
    }
}
