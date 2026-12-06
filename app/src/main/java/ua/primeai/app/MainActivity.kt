package ua.primeai.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.text.InputType
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

class MainActivity : Activity() {
    private val gold = Color.rgb(233,185,73)
    private val bg = Color.rgb(15,15,15)
    private val panel = Color.rgb(31,31,31)
    private val prefs by lazy { getSharedPreferences("prime_ai", MODE_PRIVATE) }
    private val http = OkHttpClient()
    private lateinit var content: LinearLayout
    private val messages = JSONArray()
    private var busy = false
    private var selectedAttachmentName: String? = null
    private var attachmentStatusView: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showHome()
    }

    private fun base(title: String) {
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        root.addView(TextView(this).apply {
            text = "✦ PRIME AI"
            textSize = 24f
            setTextColor(gold)
            gravity = Gravity.CENTER
            setPadding(8, 10, 8, 8)
        }, LinearLayout.LayoutParams(-1, -2))
        root.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(4, 2, 4, dp(8))
        }, LinearLayout.LayoutParams(-1, -2))

        // Fixed black-and-gold navigation with clear icons and large touch targets.
        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(24, 22, 18))
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val rows = listOf(
            listOf(Triple("💬", "ЧАТ", ::showHome), Triple("🔎", "OSINT", ::showOsint), Triple("🎨", "ФОТО", ::showImages)),
            listOf(Triple("🧩", "ПЛАГІНИ", ::showPlugins), Triple("📱", "ВІДДАЛЕНО", ::showRemoteAccess), Triple("⚙️", "НАЛАШТУВАННЯ", ::showSettings))
        )
        rows.forEach { rowItems ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowItems.forEach { item ->
                val b = TextView(this).apply {
                    text = item.first + "\n" + item.second
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(gold)
                    setPadding(dp(3), dp(5), dp(3), dp(5))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Color.rgb(38, 34, 25))
                        setStroke(dp(1), Color.rgb(126, 94, 35))
                        cornerRadius = dp(9).toFloat()
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { item.third() }
                }
                row.addView(b, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            menu.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
        root.addView(menu, LinearLayout.LayoutParams(-1, -2))

        val scroller = ScrollView(this).apply {
            isFillViewport = true
            isSmoothScrollingEnabled = true
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            isFocusable = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(8), dp(4), dp(18))
            isFocusable = false
            isFocusableInTouchMode = false
        }
        scroller.addView(content, ViewGroup.LayoutParams(-1, -2))
        root.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // Accept either the API base URL (/v1) or the complete chat endpoint.
    private fun normalizeChatEndpoint(value: String): String {
        val clean = value.trim().trimEnd('/')
        return when {
            clean.endsWith("/chat/completions") -> clean
            else -> "$clean/chat/completions"
        }
    }

    private fun addText(value:String, size:Float=16f, color:Int=Color.WHITE) {
        content.addView(TextView(this).apply { text=value; textSize=size; setTextColor(color); setPadding(9,8,9,8) })
    }
    private fun field(hint:String, secret:Boolean=false): EditText {
        return EditText(this).apply {
            this.hint = hint
            setTextColor(Color.WHITE)
            setHintTextColor(0xffaaaaaa.toInt())
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(panel)
            isFocusable = true
            isFocusableInTouchMode = true
            isCursorVisible = true
            showSoftInputOnFocus = true
            textSize = 17f
            minHeight = dp(56)
            gravity = Gravity.TOP or Gravity.START
            setSingleLine(false)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
            inputType = if (secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(panel)
                setStroke(dp(1), Color.rgb(126, 94, 35))
                cornerRadius = dp(10).toFloat()
            }
            setOnClickListener {
                requestFocus()
                post {
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                    imm.showSoftInput(this, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                }
            }
            content.addView(this, LinearLayout.LayoutParams(-1, dp(58)).apply { bottomMargin = dp(10) })
        }
    }
    private fun action(label:String, fn:()->Unit) {
        content.addView(Button(this).apply { text=label; setTextColor(gold); setOnClickListener { fn() } })
    }
    private fun showHome() {
        base("Ваш AI-помічник")
        addText("Ставте запитання українською. Для ONLINE-режиму вкажіть сумісний API у налаштуваннях.",15f)
        val transcript = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(12), dp(10), dp(12))
            setBackgroundColor(panel)
        }
        transcript.setTextIsSelectable(true)
        transcript.contentDescription = "Історія чату. Натисніть і утримуйте текст, щоб виділити та скопіювати."
        content.addView(transcript)
        transcript.text = prefs.getString("chat_history", "") ?: ""

        val prompt = field("Напишіть повідомлення…")
        selectedAttachmentName = null
        val attachmentLabel = TextView(this).apply {
            text = "Файл не вибрано"
            textSize = 13f
            setTextColor(0xffc9c1ad.toInt())
            setPadding(dp(8), dp(3), dp(8), dp(5))
        }
        attachmentStatusView = attachmentLabel
        content.addView(attachmentLabel)

        val composerActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val plus = Button(this).apply {
            text = "+"
            textSize = 26f
            isAllCaps = false
            setTextColor(gold)
            minWidth = dp(58)
            minHeight = dp(54)
            contentDescription = "Додати фото, файл або відео"
        }
        val send = Button(this).apply {
            text = "Надіслати"
            textSize = 15f
            isAllCaps = false
            setTextColor(gold)
            minHeight = dp(54)
        }
        composerActions.addView(plus, LinearLayout.LayoutParams(dp(68), dp(56)))
        composerActions.addView(send, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            marginStart = dp(8)
        })
        content.addView(composerActions)

        plus.setOnClickListener {
            val popup = PopupMenu(this, plus)
            popup.menu.add("📷 Додати фото").setOnMenuItemClickListener {
                openPicker("image/*", 101); true
            }
            popup.menu.add("📁 Додати файл").setOnMenuItemClickListener {
                openPicker("*/*", 102); true
            }
            popup.menu.add("🎬 Додати відео").setOnMenuItemClickListener {
                openPicker("video/*", 103); true
            }
            popup.menu.add("✨ Генерація / рендеринг").setOnMenuItemClickListener {
                showImages(); true
            }
            popup.menu.add("🧩 Плагіни").setOnMenuItemClickListener {
                showPlugins(); true
            }
            popup.show()
        }

        send.setOnClickListener {
            val question = prompt.text.toString().trim()
            if ((question.isEmpty() && selectedAttachmentName == null) || busy) return@setOnClickListener
            val endpointInput = prefs.getString("url", "")?.trim().orEmpty()
            val endpoint = normalizeChatEndpoint(endpointInput)
            val model = prefs.getString("model", "")?.trim().orEmpty()
            val key = prefs.getString("key", "").orEmpty()
            if (endpoint.isBlank() || model.isBlank() || key.isBlank()) {
                Toast.makeText(this, "Спочатку заповніть API URL, модель і ключ у Налаштуваннях", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val outgoing = buildString {
                append(if (question.isBlank()) "Опрацюй вкладення" else question)
                if (selectedAttachmentName != null) append("\nВибране вкладення: $selectedAttachmentName")
            }
            prompt.setText("")
            val updated = transcript.text.toString() + "\n\nВИ: " + outgoing + "\n\nPRIME AI: Думаю…"
            transcript.text = updated
            busy = true
            send.isEnabled = false
            val body = JSONObject().put("model", model).put("messages", JSONArray().put(
                JSONObject().put("role", "system").put("content", "Ти PRIME AI — корисний помічник. Відповідай українською, чітко та без вигадування фактів.")
            ).put(JSONObject().put("role", "user").put("content", outgoing)))
            val request = Request.Builder().url(endpoint).header("Authorization", "Bearer $key")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            http.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) { runOnUiThread {
                    busy = false; send.isEnabled = true
                    transcript.text = transcript.text.toString().replace("Думаю…", "Помилка з'єднання: ${e.localizedMessage ?: "перевірте інтернет та API URL"}")
                } }
                override fun onResponse(call: Call, response: Response) {
                    val raw = response.body?.string().orEmpty()
                    val answer = try {
                        if (!response.isSuccessful) "Помилка API (${response.code}): " + raw.take(500)
                        else JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
                    } catch (_: Exception) { "Не вдалося прочитати відповідь сервера." }
                    runOnUiThread {
                        busy = false; send.isEnabled = true
                        transcript.text = transcript.text.toString().replace("Думаю…", answer)
                        prefs.edit().putString("chat_history", transcript.text.toString()).apply()
                    }
                    response.close()
                }
            })
            selectedAttachmentName = null
            attachmentLabel.text = "Файл не вибрано"
        }
    }

    private fun openPicker(mimeType: String, requestCode: Int) {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = mimeType
            }
            startActivityForResult(intent, requestCode)
        } catch (_: Exception) {
            Toast.makeText(this, "Не вдалося відкрити вибір файлу", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Legacy picker callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        if (requestCode !in 101..104) return
        val uri = data.data!!
        val name = try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment ?: "вкладення"
        } catch (_: Exception) { uri.lastPathSegment ?: "вкладення" }
        if (requestCode == 104) {
            val stored = try { JSONArray(prefs.getString("remote_gallery_uris", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            val chosenUris = ArrayList<Uri>()
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) chosenUris.add(clip.getItemAt(i).uri) } ?: chosenUris.add(uri)
            chosenUris.forEach { chosen ->
                try {
                    contentResolver.takePersistableUriPermission(chosen, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if ((0 until stored.length()).none { stored.optString(it) == chosen.toString() }) stored.put(chosen.toString())
                } catch (_: Exception) { }
            }
            prefs.edit().putString("remote_gallery_uris", stored.toString()).apply()
            Toast.makeText(this, "Доступ до вибраних файлів збережено на цьому телефоні", Toast.LENGTH_LONG).show()
            showRemoteAccess()
            return
        }
        selectedAttachmentName = name
        attachmentStatusView?.text = "Вкладення: $name"
        Toast.makeText(this, "Вибрано: $name", Toast.LENGTH_LONG).show()
        // Selected binary content is not uploaded to the AI provider yet.
    }

    private fun showOsint() {
        base("OSINT PRO • Публічний пошук")
        addText("Універсальний пошук за номером, email, псевдонімом, ім'ям, доменом, IP-адресою або ключовими словами.", 15f)
        val kind = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Автовизначення", "Номер телефону", "Електронна пошта", "Нікнейм / username", "Ім'я або назва", "Домен / сайт", "IP-адреса", "Ключові слова"))
        }
        content.addView(kind, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=8 })
        val query = field("Введіть дані для пошуку…")
        val source = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Усі публічні вебджерела", "Публічні Telegram-канали та групи", "Публічні соціальні мережі"))
        }
        content.addView(source, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=8 })
        fun launchSearch(telegramOnly: Boolean = false) {
            val raw = query.text.toString().trim()
            if (raw.isBlank()) {
                Toast.makeText(this, "Введіть дані для пошуку", Toast.LENGTH_SHORT).show()
                return
            }
            val selectedKind = kind.selectedItemPosition
            val selectedSource = source.selectedItemPosition
            val typeHint = when (selectedKind) {
                1 -> "телефон номер"
                2 -> "email електронна пошта"
                3 -> "username nickname профіль"
                4 -> "ім'я назва згадки"
                5 -> "домен сайт"
                6 -> "IP address"
                7 -> ""
                else -> "публічна інформація"
            }
            val baseQuery = when {
                selectedKind == 1 -> "\"$raw\" (телефон OR номер OR contact OR scam)"
                selectedKind == 2 -> "\"$raw\""
                selectedKind == 3 -> "\"$raw\" (profile OR username OR соціальна мережа)"
                selectedKind == 5 -> "\"$raw\""
                selectedKind == 6 -> "\"$raw\" (IP OR address OR reputation)"
                else -> "\"$raw\" $typeHint"
            }
            val finalQuery = when {
                telegramOnly || selectedSource == 1 -> "$baseQuery (site:t.me OR site:telegram.me)"
                selectedSource == 2 -> "$baseQuery (site:facebook.com OR site:instagram.com OR site:x.com OR site:reddit.com)"
                else -> baseQuery
            }
            val encoded = URLEncoder.encode(finalQuery, "UTF-8")
            val url = "https://www.google.com/search?q=$encoded"
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                Toast.makeText(this, "Не вдалося відкрити браузер", Toast.LENGTH_LONG).show()
            }
        }
        action("Шукати у відкритих джерелах") { launchSearch(false) }
        action("Шукати публічні Telegram-джерела") { launchSearch(true) }
        addText("Що доступно зараз: формування пошукових запитів і відкриття результатів у браузері. Пошук охоплює лише матеріали, які індексуються пошуковими системами.", 13f, 0xffc9c1ad.toInt())
        addText("Наступні етапи: пошук за зображенням, метадані файлів, офіційні API соцмереж, підключення власних акаунтів, збереження знахідок і звіти.", 13f)
        addText("Приватні повідомлення доступні лише через дозволені механізми та в межах прав власника акаунта. Обхід авторизації, паролів або шифрування не підтримується.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showRemoteAccess() {
        base("REMOTE PHONE ACCESS")
        addText("Захищений доступ до власного телефона та вибраних файлів.", 17f, gold)
        addText("Номер телефону використовується як ідентифікатор пристрою. Сам номер не відкриває доступ до телефона.", 14f)
        val phone = field("Твій номер телефону").apply {
            inputType = InputType.TYPE_CLASS_PHONE
            setText(prefs.getString("remote_phone", "") ?: "")
        }
        action("Зберегти номер пристрою") {
            val value = phone.text.toString().trim()
            if (value.length < 7) {
                Toast.makeText(this, "Вкажи коректний номер телефону", Toast.LENGTH_LONG).show()
            } else {
                prefs.edit().putString("remote_phone", value).apply()
                Toast.makeText(this, "Номер збережено на цьому пристрої", Toast.LENGTH_LONG).show()
            }
        }
        addText("ДОЗВОЛЕНІ ФАЙЛИ", 16f, gold)
        addText("Вибери фотографії або документи, до яких дозволяєш доступ. Android збереже дозвіл лише на вибрані елементи.", 14f)
        action("＋ Вибрати фото та файли") {
            try {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(intent, 104)
            } catch (_: Exception) {
                Toast.makeText(this, "Не вдалося відкрити галерею або файловий вибір", Toast.LENGTH_LONG).show()
            }
        }
        val saved = try { JSONArray(prefs.getString("remote_gallery_uris", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
        addText("Надано доступ до файлів: " + saved.length(), 14f, gold)
        for (i in 0 until saved.length()) {
            val uri = Uri.parse(saved.optString(i))
            val label = try {
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else uri.lastPathSegment
                } ?: uri.lastPathSegment ?: "Файл"
            } catch (_: Exception) { "Файл недоступний" }
            addText("• " + label, 13f)
        }
        action("Відкликати всі дозволи до файлів") {
            for (i in 0 until saved.length()) {
                try { contentResolver.releasePersistableUriPermission(Uri.parse(saved.optString(i)), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            }
            prefs.edit().putString("remote_gallery_uris", "[]").apply()
            Toast.makeText(this, "Дозволи відкликано", Toast.LENGTH_SHORT).show()
            showRemoteAccess()
        }
        addText("СТАН ВІДДАЛЕНОГО ПІДКЛЮЧЕННЯ", 16f, gold)
        addText("Ще не підключено. Для реального доступу через інтернет потрібен захищений сервер-посередник, авторизація другого пристрою та шифрування з'єднання. Цієї серверної частини в поточному проєкті ще немає.", 14f)
        addText("Після налаштування сервера можна буде підключати власні пристрої один раз, а надалі працювати в межах збережених дозволів. Без прихованого доступу та без обходу блокування Android.", 13f, 0xffc9c1ad.toInt())
    }

    private fun showImages() {
        base("Фото та творчість")
        addText("Підготовка модуля генерації та редагування зображень.",17f,gold)
        addText("Плануються: текст → зображення, зміна фону, видалення об'єктів, покращення якості.")
        addText("Стилі: фотореалізм • 3D • аніме • кіно • живопис • архітектура • реклама")
        val prompt=field("Опишіть зображення або бажане редагування…")
        action("Зберегти опис") {
            prefs.edit().putString("last_image_prompt",prompt.text.toString()).apply()
            Toast.makeText(this,"Опис збережено",Toast.LENGTH_SHORT).show()
        }
        addText("Генерація ще не підключена: потрібен окремий онлайн-сервіс або сумісна локальна модель.")
    }
    private fun showPlugins() {
        base("Менеджер плагінів")
        addText("Керування сумісними розширеннями PRIME AI.",17f,gold)
        addText("Поточний етап: підготовка безпечної системи модулів. Плагіни не отримуватимуть доступ до даних без окремого дозволу.")
        listOf("Мережа","Файли, які ви обрали","Камера","Мікрофон").forEach { label ->
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
            row.addView(TextView(this).apply { text=label; setTextColor(Color.WHITE) },LinearLayout.LayoutParams(0,-2,1f))
            row.addView(TextView(this).apply { text="Не надано"; setTextColor(0xffaaaaaa.toInt()) })
            content.addView(row)
        }
        addText("Встановлення, оновлення та видалення модулів будуть доступні після реалізації перевірки підпису й дозволів.")
    }
    private fun showSettings() {
        base("Налаштування")
        addText("ONLINE API",17f,gold)
        val url=field("API URL: https://api.openai.com/v1 (або повний шлях /v1/chat/completions)").apply { setText(prefs.getString("url","") ?: "") }
        val model=field("Назва моделі").apply { setText(prefs.getString("model","") ?: "") }
        val key=field("API ключ",true).apply { setText(prefs.getString("key","") ?: "") }
        action("Зберегти налаштування") {
            prefs.edit().putString("url",url.text.toString().trim()).putString("model",model.text.toString().trim()).putString("key",key.text.toString()).apply()
            Toast.makeText(this,"Налаштування збережено на пристрої",Toast.LENGTH_SHORT).show()
        }
        addText("Ключ зберігається локально на телефоні. Не додавайте його до GitHub і не передавайте іншим.")
        addText("OFFLINE",17f,gold)
        addText("Локальна модель ще не встановлена. Для Moto G55 5G потрібна компактна модель, сумісна з Android та обсягом оперативної пам'яті.")
        addText("Версія PRIME AI 0.2.0 • Українська мова • Вертикальний режим")
    }
}
