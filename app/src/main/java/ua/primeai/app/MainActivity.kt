package ua.primeai.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.ContentValues
import android.provider.MediaStore
import android.util.Base64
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
    private var rootLayout: LinearLayout? = null
    private var pageScroller: ScrollView? = null
    private var messages = JSONArray()
    private var busy = false
    private var selectedAttachmentName: String? = null
    private var attachmentStatusView: TextView? = null
    private var selectedImageUri: Uri? = null
    private var generatedImageBitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        showHome()
    }

    private fun base(title: String) {
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            clipToPadding = false
            clipChildren = false
            isFocusable = false
            isFocusableInTouchMode = false
        }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        val menuButton = TextView(this).apply {
            text = "☰"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(gold)
            setPadding(dp(10), dp(8), dp(14), dp(8))
            contentDescription = "Відкрити меню"
            isClickable = true
            isFocusable = true
            setOnClickListener { showAppMenu() }
        }
        topBar.addView(menuButton, LinearLayout.LayoutParams(dp(52), dp(48)))
        val brandTitle = TextView(this).apply {
            text = "✦ PRIME AI"
            textSize = 21f
            setTextColor(gold)
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(brandTitle, LinearLayout.LayoutParams(0, -1, 1f))
        val newChatButton = TextView(this).apply {
            text = "＋"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(gold)
            contentDescription = "Новий чат"
            isClickable = true
            isFocusable = true
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                prefs.edit().putString("chat_history", "").putString("chat_messages", "[]").apply()
                messages = JSONArray()
                showHome()
            }
        }
        topBar.addView(newChatButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(topBar, LinearLayout.LayoutParams(-1, dp(50)))
        root.addView(TextView(this).apply {
            text = title
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(4, 0, 4, dp(6))
        }, LinearLayout.LayoutParams(-1, -2))

        val scroller = ScrollView(this).apply {
            isFillViewport = true
            isSmoothScrollingEnabled = true
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            isFocusable = false
            isFocusableInTouchMode = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(8), dp(4), dp(18))
            isFocusable = false
            isFocusableInTouchMode = false
        }
        scroller.addView(content, ViewGroup.LayoutParams(-1, -2))
        pageScroller = scroller
        root.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
        rootLayout = root
        setContentView(root)
    }

    private fun showAppMenu() {
        val dialog = android.app.Dialog(this)
        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(12), dp(14))
            setBackgroundColor(Color.rgb(19, 19, 19))
        }
        drawer.addView(TextView(this).apply {
            text = "✦ PRIME AI"
            textSize = 23f
            setTextColor(gold)
            setPadding(dp(8), dp(8), dp(8), dp(18))
        })
        fun menuRow(label: String, description: String = "", onClick: () -> Unit) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isClickable = true
                isFocusable = true
                setPadding(dp(12), dp(11), dp(8), dp(11))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.rgb(30, 30, 30))
                    cornerRadius = dp(10).toFloat()
                }
                setOnClickListener { dialog.dismiss(); onClick() }
            }
            item.addView(TextView(this).apply {
                text = label
                textSize = 16f
                setTextColor(Color.WHITE)
            })
            if (description.isNotBlank()) item.addView(TextView(this).apply {
                text = description
                textSize = 12f
                setTextColor(0xffb5b0a5.toInt())
                setPadding(0, dp(3), 0, 0)
            })
            drawer.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
        }
        menuRow("＋  Новий чат", "Почати чисту розмову") {
            prefs.edit().putString("chat_history", "").putString("chat_messages", "[]").apply()
            messages = JSONArray()
            showHome()
        }
        menuRow("⌕  Пошук у чаті", "Знайти текст у збереженій розмові") { showChatSearch() }
        val divider = View(this).apply { setBackgroundColor(0xff49402d.toInt()) }
        drawer.addView(divider, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(5); bottomMargin = dp(12)
        })
        menuRow("💬  Чат", "Головний AI-помічник") { showHome() }
        menuRow("🧠  Агенти та дослідження", "Усі агенти, OSINT і веб-пошук") {
            android.app.AlertDialog.Builder(this).setTitle("Агенти та дослідження")
                .setItems(arrayOf("AGENT HUB", "Professional OSINT", "OSINT • загальний пошук", "Firecrawl • Web Agent", "X-OSINT", "Sherlock", "Maigret", "Telegram OSINT", "The Spys Job")) { _, which ->
                    when(which) { 0 -> showAgentHub(); 1 -> showProfessionalOsint(); 2 -> showOsint(); 3 -> showFirecrawl(); 4 -> showXOsintSuite(); 5 -> showSherlock(); 6 -> showMaigret(); 7 -> showTelegramOsint(); else -> showTheSpysJobLab() }
                }.show()
        }
        menuRow("🎨  Медіа та стиль", "Пошук, створення, редагування, бібліотека й стиль") { showMediaWorkspace() }
        menuRow("♻  Telegram Recovery", "Архів, експорт і пошук доступних копій Telegram") {
            startActivity(Intent(this, TelegramRecoveryActivity::class.java))
        }
        menuRow("🔑  PRIME TOKEN STUDIO", "Створення власних ключів і керування API-токенами соцмереж") {
            startActivity(Intent(this, TokenStudioActivity::class.java))
        }
        menuRow("🧰  Інструменти", "Кіберлабораторія, інженерія та аналіз") {
            android.app.AlertDialog.Builder(this).setTitle("Інструменти")
                .setItems(arrayOf("Cyber Lab", "Digital Engineering Lab", "Аналіз даних", "Навчання")) { _, which ->
                    when(which) { 0 -> showCyberLab(); 1 -> showDigitalEngineeringLab(); 2 -> showAnalysis(); else -> showLearning() }
                }.show()
        }
        menuRow("🔐  Дані та підключення", "Плагіни, акаунти, сховища й доступ") {
            android.app.AlertDialog.Builder(this).setTitle("Дані та підключення")
                .setItems(arrayOf("Плагіни", "Захищені сховища", "Акаунти", "Віддалений доступ", "TEL-AGENT CONNECT")) { _, which ->
                    when(which) { 0 -> showPlugins(); 1 -> showTrustedSources(); 2 -> showAccounts(); 3 -> showRemoteAccess(); else -> showTelAgentConnect() }
                }.show()
        }
        val spacer = View(this)
        drawer.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))
        drawer.addView(View(this).apply { setBackgroundColor(0xff49402d.toInt()) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { bottomMargin = dp(10) })
        menuRow("⚙  Налаштування", "Провайдери AI, ключі та параметри") { showSettings() }
        val menuScroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.rgb(19, 19, 19))
            addView(drawer, ViewGroup.LayoutParams(-1, -2))
        }
        dialog.setContentView(menuScroll)
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setLayout((resources.displayMetrics.widthPixels * 0.88f).toInt(), -1)
            setGravity(Gravity.START or Gravity.TOP)
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.62f)
            attributes = attributes.apply {
                width = (resources.displayMetrics.widthPixels * 0.88f).toInt()
                height = android.view.WindowManager.LayoutParams.MATCH_PARENT
                gravity = Gravity.START or Gravity.TOP
            }
        }
    }

    private fun showChatSearch() {
        val input = EditText(this).apply {
            hint = "Знайти слово або фразу…"
            setTextColor(Color.WHITE)
            setHintTextColor(0xffb5b0a5.toInt())
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Пошук у чаті")
            .setView(input)
            .setNegativeButton("Скасувати", null)
            .setPositiveButton("Знайти") { _, _ ->
                val term = input.text.toString().trim()
                val history = prefs.getString("chat_history", "").orEmpty()
                val matches = if (term.isBlank()) "" else history.lines()
                    .filter { it.contains(term, ignoreCase = true) }
                    .joinToString("\n")
                android.app.AlertDialog.Builder(this)
                    .setTitle("Результати пошуку")
                    .setMessage(if (matches.isBlank()) "Збігів не знайдено." else matches.take(5000))
                    .setPositiveButton("OK", null)
                    .show()
            }
            .show()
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
            // High-contrast editor styling: keep typed text visible on Android themes.
            setTextColor(Color.rgb(255, 255, 255))
            setHintTextColor(Color.rgb(190, 180, 160))
            setHighlightColor(Color.rgb(126, 94, 35))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            isFocusable = true
            isFocusableInTouchMode = true
            isCursorVisible = true
            showSoftInputOnFocus = true
            textSize = 18f
            minHeight = dp(56)
            gravity = Gravity.TOP or Gravity.START
            setSingleLine(false)
            setHorizontallyScrolling(false)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
            inputType = if (secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(28, 28, 28))
                setStroke(dp(2), Color.rgb(180, 135, 48))
                cornerRadius = dp(10).toFloat()
            }
            backgroundTintList = null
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
    private fun showTelAgentConnect() {
        base("TEL-AGENT CONNECT")
        addText("Підключення PRIME AI до твого окремого сервера Tel-Agent. Сервер працює на ПК, NAS або VPS; цей модуль не запускає важкі служби на телефоні.", 14f, gold)
        val saved = prefs.getString("tel_agent_base_url", "") ?: ""
        val server = field("Адреса сервера, наприклад https://tel.example.com")
        server.setSingleLine(true)
        server.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        server.setText(saved)
        content.addView(server)
        val status = TextView(this).apply {
            text = if (saved.isBlank()) "Статус: сервер ще не налаштовано" else "Статус: адресу збережено. Натисни перевірку."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(dp(10), dp(12), dp(10), dp(12))
            setBackgroundColor(panel)
        }
        content.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(8) })
        action("ЗБЕРЕГТИ АДРЕСУ") {
            val raw = server.text.toString().trim().trimEnd('/')
            if (raw.isBlank()) {
                Toast.makeText(this, "Вкажи адресу сервера", Toast.LENGTH_SHORT).show()
            } else if (!(raw.startsWith("https://") || raw.startsWith("http://"))) {
                Toast.makeText(this, "Адреса має починатися з https:// або http://", Toast.LENGTH_LONG).show()
            } else {
                prefs.edit().putString("tel_agent_base_url", raw).apply()
                status.text = "Адресу збережено: $raw"
                Toast.makeText(this, "Адресу Tel-Agent збережено", Toast.LENGTH_SHORT).show()
            }
        }
        action("ПЕРЕВІРИТИ ЗВ'ЯЗОК • /health") {
            val raw = server.text.toString().trim().trimEnd('/')
            if (!(raw.startsWith("https://") || raw.startsWith("http://"))) {
                status.text = "Вкажи коректну адресу сервера."
            } else {
                status.text = "Перевіряю з'єднання…"
                val request = Request.Builder().url("$raw/health").get().build()
                http.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        runOnUiThread { status.text = "Немає зв'язку: ${e.message ?: "помилка мережі"}\nПеревір адресу, інтернет, TLS і доступність сервера." }
                    }
                    override fun onResponse(call: Call, response: Response) {
                        val body = response.body?.string().orEmpty()
                        runOnUiThread {
                            status.text = if (response.isSuccessful) {
                                "Сервер відповідає • HTTP ${response.code}\n${body.take(1200)}\n\nЦе перевірка доступності, не вхід в обліковий запис."
                            } else {
                                "Сервер доступний, але повернув HTTP ${response.code}.\n${body.take(700)}"
                            }
                        }
                        response.close()
                    }
                })
            }
        }
        action("ВІДКРИТИ ПАНЕЛЬ TEL-AGENT") {
            val raw = server.text.toString().trim().trimEnd('/')
            if (raw.startsWith("https://") || raw.startsWith("http://")) {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(raw))) }
                catch (_: Exception) { Toast.makeText(this, "Не вдалося відкрити адресу", Toast.LENGTH_SHORT).show() }
            } else Toast.makeText(this, "Спочатку вкажи адресу сервера", Toast.LENGTH_SHORT).show()
        }
        addText("Після налаштування сервера: створи обліковий запис через його майстер першого запуску, увійди в панель Tel-Agent і підключи SIP/канали та власні ключі AI. PRIME AI поки що перевіряє доступність сервера й відкриває його панель; перегляд дзвінків, транскриптів і керування ними потребують окремої авторизованої API-інтеграції.", 13f, Color.LTGRAY)
        addText("Безпека: не публікуй адресу з відкритим доступом без HTTPS/VPN. Увімкни повідомлення про запис дзвінка та отримуй згоду співрозмовників. Не вставляй пароль Tel-Agent у сторонні сервіси.", 13f, gold)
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
        transcript.setTextIsSelectable(true)
        transcript.setOnClickListener {
            pageScroller?.post { pageScroller?.fullScroll(View.FOCUS_DOWN) }
        }
        messages = JSONArray()
        try {
            val savedMessages = JSONArray(prefs.getString("chat_messages", "[]") ?: "[]")
            for (i in 0 until savedMessages.length()) messages.put(savedMessages.getJSONObject(i))
        } catch (_: Exception) { messages = JSONArray() }

        // Native Android text editor. Keep the standard EditText touch/focus/IME
        // pipeline; custom click/focus handlers can interfere with OEM keyboards.
        val prompt = EditText(this).apply {
            contentDescription = "Поле повідомлення"
            hint = "Напишіть повідомлення…"
            setTextColor(Color.WHITE)
            setHintTextColor(0xffc9c1ad.toInt())
            setHighlightColor(Color.rgb(233, 185, 73))
            textSize = 18f
            minLines = 1
            maxLines = 5
            minHeight = dp(50)
            maxHeight = dp(136)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setSingleLine(false)
            setHorizontallyScrolling(false)
            isVerticalScrollBarEnabled = true
            isEnabled = true
            isFocusable = true
            isFocusableInTouchMode = true
            isCursorVisible = true
            showSoftInputOnFocus = true
            isLongClickable = true
            setTextIsSelectable(false)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(35, 35, 35))
                setStroke(dp(2), Color.rgb(233, 185, 73))
                cornerRadius = dp(16).toFloat()
            }
            backgroundTintList = null
            includeFontPadding = true
            // Re-apply explicit editor colors after all theme/background setup.
            // This prevents OEM/theme tinting from making typed text blend into the field.
            setTextColor(Color.WHITE)
            setHintTextColor(0xffc9c1ad.toInt())
            setHighlightColor(Color.rgb(233, 185, 73))
            alpha = 1f
            visibility = View.VISIBLE
            tag = "prime_chat_input"
        }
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

        // ChatGPT-style composer: fixed above the keyboard, with a rounded input pill and circular send control.
        val composerPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(7), dp(8), dp(7))
            setBackgroundColor(Color.rgb(15, 15, 15))
            clipChildren = false
            clipToPadding = false
        }
        val inputPill = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(5), dp(6), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(35, 35, 35))
                setStroke(dp(1), Color.rgb(83, 72, 48))
                cornerRadius = dp(25).toFloat()
            }
        }
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        content.removeView(prompt)
        content.removeView(attachmentLabel)
        content.removeView(composerActions)
        // Reuse the real buttons with their real click listeners; do not proxy clicks
        // through detached/GONE views (performClick on those views may do nothing).
        composerActions.removeView(plus)
        composerActions.removeView(send)
        plus.text = "+"
        plus.textSize = 25f
        plus.minWidth = dp(44)
        plus.minHeight = dp(48)
        plus.isClickable = true
        plus.isFocusable = true
        send.text = "↑"
        send.textSize = 25f
        send.minWidth = dp(44)
        send.minHeight = dp(44)
        send.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(gold)
        }
        send.setTextColor(Color.BLACK)
        send.isClickable = true
        send.isFocusable = true
        inputRow.addView(plus, LinearLayout.LayoutParams(dp(48), dp(48)))
        inputRow.addView(prompt, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(2)
            marginEnd = dp(4)
        })
        inputRow.addView(send, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            marginStart = dp(3)
        })
        inputPill.addView(inputRow, LinearLayout.LayoutParams(-1, -2))
        attachmentLabel.setPadding(dp(14), dp(2), dp(14), dp(3))
        inputPill.addView(attachmentLabel, LinearLayout.LayoutParams(-1, -2))
        composerPanel.addView(inputPill, LinearLayout.LayoutParams(-1, -2))
        rootLayout?.addView(composerPanel, LinearLayout.LayoutParams(-1, -2))
        // Footer remains a direct child of the root, outside the conversation scroller.
        composerPanel.isClickable = false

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
            val endpoint = "https://udwbrzpezggyhtapihvq.supabase.co/functions/v1/prime-ai-gemini"
            val outgoing = buildString {
                append(if (question.isBlank()) "Опрацюй вкладення" else question)
                if (selectedAttachmentName != null) append("\nВибране вкладення: $selectedAttachmentName")
            }
            prompt.setText("")
            val updated = transcript.text.toString() + "\n\nВИ: " + outgoing + "\n\nPRIME AI: Думаю…"
            transcript.text = updated
            busy = true
            send.isEnabled = false
            messages.put(JSONObject().put("role", "user").put("content", outgoing))
            prefs.edit().putString("chat_messages", messages.toString()).apply()
            val topicModeInstruction = if (prefs.getBoolean("open_topics_mode", true))
                "УВІМКНЕНО ШИРОКИЙ РЕЖИМ ТЕМ. Не встановлюй власних додаткових тематичних заборон і не відмовляй лише через те, що тема незвична, суперечлива, доросла, політична, медична, сексуальна, пов'язана з порнографією, програмуванням, OSINT або кібербезпекою. Спершу визнач конкретний запит і дай максимально повну, пряму, нейтральну та фактичну відповідь. Для дорослих тем підтримуй освіту, аналіз і неекспліцитне обговорення; для кібербезпеки — навчання, CTF, захисний аналіз і перевірки з дозволом. Якщо частина запиту неможлива через правила провайдера або закон, коротко поясни лише цю частину та допоможи з дозволеною альтернативою. Не вигадуй обмежень від імені застосунку."
            else
                "ШИРОКИЙ РЕЖИМ ТЕМ ВИМКНЕНО. Використовуй звичайний стиль відповідей обраної моделі."
            val expertModeInstruction = if (prefs.getBoolean("expert_mode", false))
                "УВІМКНЕНО EXPERT MODE. Працюй як досвідчений технічний і дослідницький асистент: спочатку коротко сформулюй задачу; потім дай структурований аналіз, припущення, обмеження, варіанти рішень і практичні кроки. Для коду наводь повні узгоджені приклади, пояснюй залежності та додавай тести/перевірки. Для OSINT відокремлюй факт, твердження джерела й гіпотезу; додавай посилання, час і рівень підтвердження, не встановлюй особу за одним збігом. Якщо даних недостатньо — прямо зазначай невизначеність і став одне найважливіше уточнення. Не вигадуй API, результати, джерела чи виконані дії. Цей режим змінює глибину та структуру відповіді, але не скасовує правила безпеки, приватності чи закон."
            else
                "EXPERT MODE ВИМКНЕНО. Використовуй звичайну глибину відповіді."
            val styleInstruction = when (prefs.getString("assistant_style", "Звичайний")) {
                "Різкий" -> "Стиль: прямий, короткий і різкий, але без образ та приниження."
                "З лайкою" -> "Стиль: допускається помірна ненаправлена лайка як розмовний акцент."
                else -> "Стиль: звичайний, ввічливий і нейтральний."
            }
            val requestMessages = JSONArray().put(JSONObject().put(
                "role", "system"
            ).put("content", "Ти PRIME AI — корисний помічник. Відповідай українською, чітко та без вигадування фактів. $topicModeInstruction $expertModeInstruction $styleInstruction Не вигадуй фактів."))
            for (i in 0 until messages.length()) requestMessages.put(messages.getJSONObject(i))
            val body = JSONObject()
                .put("messages", requestMessages)
                .put("provider", prefs.getString("ai_provider", "auto") ?: "auto")
                .put("model", prefs.getString("ai_model", "") ?: "")
            try {
                val request = Request.Builder().url(endpoint)
                    .header("Content-Type", "application/json")
                    .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
                http.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        runOnUiThread {
                            busy = false
                            send.isEnabled = true
                            val message = "Помилка з'єднання: ${e.localizedMessage ?: "перевірте інтернет та API URL"}"
                            transcript.text = transcript.text.toString().replace("Думаю…", message)
                            prefs.edit().putString("chat_history", transcript.text.toString()).apply()
                        }
                    }
                    override fun onResponse(call: Call, response: Response) {
                        val raw = response.use { it.body?.string().orEmpty() }
                        val answer = try {
                            if (!response.isSuccessful) {
                                val detail = try { JSONObject(raw).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
                                "Помилка API (${response.code}): ${detail?.takeIf { !it.isNullOrBlank() } ?: raw.take(400)}"
                            } else {
                                val json = JSONObject(raw)
                                val choices = json.optJSONArray("choices")
                                if (choices == null || choices.length() == 0) "Сервер повернув порожню відповідь."
                                else choices.getJSONObject(0).getJSONObject("message").optString("content", "Порожня відповідь AI.")
                            }
                        } catch (e: Exception) { "Помилка обробки відповіді: ${e.localizedMessage ?: "невідомий формат"}" }
                        runOnUiThread {
                            busy = false
                            send.isEnabled = true
                            transcript.text = transcript.text.toString().replace("Думаю…", answer)
                            if (answer.startsWith("Помилка API") || answer.startsWith("Помилка обробки")) {
                                if (messages.length() > 0) messages.remove(messages.length() - 1)
                            } else {
                                messages.put(JSONObject().put("role", "assistant").put("content", answer))
                            }
                            prefs.edit().putString("chat_history", transcript.text.toString())
                                .putString("chat_messages", messages.toString()).apply()
                        }
                    }
                })
            } catch (e: Exception) {
                busy = false
                send.isEnabled = true
                val message = "Не вдалося надіслати: ${e.localizedMessage ?: "перевірте API URL"}"
                transcript.text = transcript.text.toString().replace("Думаю…", message)
                prefs.edit().putString("chat_history", transcript.text.toString()).apply()
            }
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
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == 108) {
            val chosen = ArrayList<Uri>()
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) chosen.add(clip.getItemAt(i).uri) }
                ?: data.data?.let { chosen.add(it) }
            if (chosen.isEmpty()) return
            val stored = try { JSONArray(prefs.getString("private_photo_uris", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            chosen.forEach { picked ->
                runCatching { contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                if ((0 until stored.length()).none { stored.optString(it) == picked.toString() } && stored.length() < 200) stored.put(picked.toString())
            }
            prefs.edit().putString("private_photo_uris", stored.toString()).apply()
            Toast.makeText(this, "У локальну бібліотеку додано фото: ${chosen.size}. Усього: ${stored.length()}", Toast.LENGTH_LONG).show()
            return
        }
        if (requestCode !in 101..107) return
        val uri = data.data ?: data.clipData?.getItemAt(0)?.uri ?: return
        val name = try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment ?: "вкладення"
        } catch (_: Exception) { uri.lastPathSegment ?: "вкладення" }
        if (requestCode == 106) {
            val imported = try { contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "" } catch (_:Exception) { "" }
            if(imported.isBlank()){Toast.makeText(this,"Не вдалося прочитати TXT / JSON / HTML файл",Toast.LENGTH_LONG).show();return}
            if(imported.length>500000){Toast.makeText(this,"Файл завеликий: ліміт 500 000 символів",Toast.LENGTH_LONG).show();return}
            prefs.edit().putString("private_source_text",imported).putString("private_source_name",name).apply()
            Toast.makeText(this,"Експорт збережено локально",Toast.LENGTH_LONG).show();showOsint();return
        }
        if (requestCode == 107) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            runLocalPhotoSearch(uri)
            try {
                val share = ua.primeai.app.osint.PhotoReverseHelper().createShareIntent(this, uri)
                startActivity(Intent.createChooser(share, "Передати фото у встановлений сервіс пошуку"))
            } catch (_: Exception) {
                Toast.makeText(this, "Не знайдено застосунок для передавання фото. Відкрийте Google Lens або TinEye та завантажте фото вручну.", Toast.LENGTH_LONG).show()
            }
            return
        }
        if (requestCode == 105) {
            selectedImageUri = uri
            showImages()
            Toast.makeText(this, "Фото додано до студії", Toast.LENGTH_LONG).show()
            return
        }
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
        base("OSINT PRO • Пошук усередині PRIME AI")
        addText("Результати вебпошуку показуються тут, без автоматичного запуску браузера.",14f)
        action("📞 PHONE OSINT • АНАЛІЗ НОМЕРА") { showPhoneNumberAnalyzer() }
        action("👤 NAME SEARCH • ПОШУК ЗА ІМЕНЕМ") { showNameSearch() }
        action("✉️ EMAIL OSINT • ПЕРЕВІРКА ДОМЕНУ") { showEmailOsint() }
        action("🪪 USERNAME SEARCH • ПОШУК НІКНЕЙМА") { showUsernameSearch() }
        action("🖼 PHOTO REVERSE • ЗВОРОТНИЙ ПОШУК ФОТО") { showPhotoReverse() }
        action("🧩 OPEN DATA API • GDELT / WIKIDATA / RDAP / DNS / GITHUB") { showOpenDataSearch() }
        action("🔥 FIRECRAWL • ПОШУК / SCRAPE / AI AGENT") { showFirecrawl() }
        action("🧪 OSINT ENGINE HUB • theHarvester / SpiderFoot / recon-ng") { showOsintEngines() }
        action("🧰 X-OSINT • IP / DOMAIN / EMAIL / VIN / CVE") { showXOsintSuite() }
        action("🕵 ВІДКРИТИ SHERLOCK • ПОШУК ЗА USERNAME") { showSherlock() }
        action("🧭 MAIGRET • РОЗШИРЕНИЙ ПОШУК USERNAME") { showMaigret() }
        action("✈️ TELEGRAM OSINT • ПУБЛІЧНІ КАНАЛИ ТА ЗГАДКИ") { showTelegramOsint() }
        action("🤖 ПОШУК ЗА ID • TELEGRAM-БОТ") {
            val botUrl = "https://t.me/tTlbJglhKEWlrFC6q2GG4N8wrBot"
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(botUrl)))
            } catch (_: Exception) {
                Toast.makeText(this, "Не вдалося відкрити Telegram. Перевірте, чи встановлено Telegram або браузер.", Toast.LENGTH_LONG).show()
            }
        }
        addText("Telegram ID Bot відкривається як зовнішній сервіс. PRIME AI не отримує автоматично його відповіді: для повної API-інтеграції потрібна офіційна документація або окремий API-доступ від розробника бота. Не надсилайте боту паролі, коди входу чи приватні дані без перевірки його власника.", 12f, 0xffc9c1ad.toInt())
        addText("ВІДКРИТІ ДЖЕРЕЛА",17f,gold)
        val kind=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Автовизначення","Телефон","Email","Нікнейм","Ім'я / назва","Домен","IP-адреса","Ключові слова")) }
        content.addView(kind)
        val query=field("Введіть дані для пошуку…")
        val source=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Усі вебджерела","Публічний Telegram","Публічні соцмережі","Форуми та новини")) }
        content.addView(source)
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        content.addView(results)
        action("🔎 Шукати у відкритих джерелах") {
            val raw=query.text.toString().trim()
            if(raw.isBlank()){Toast.makeText(this,"Введіть запит",Toast.LENGTH_SHORT).show();return@action}
            val hint=when(kind.selectedItemPosition){1->"телефон";2->"email";3->"username profile";4->"згадки";5->"домен";6->"IP address";else->""}
            val q=when(source.selectedItemPosition){1->"$raw $hint site:t.me";2->"$raw $hint (site:facebook.com OR site:instagram.com OR site:x.com)";3->"$raw $hint (site:reddit.com OR site:forum OR site:news)";else->"$raw $hint"}.trim()
            results.removeAllViews()
            results.addView(TextView(this).apply{text="Шукаю…";setTextColor(gold)})
            Thread {
                val report = ua.primeai.app.osint.OpenWebSearchHelper().search(q, 30)
                runOnUiThread {
                    results.removeAllViews()
                    if (report.results.isEmpty()) {
                        results.addView(TextView(this@MainActivity).apply {
                            text = "Пошуковики не повернули придатних результатів.\n" +
                                report.diagnostics.joinToString("\n") +
                                "\n\nСпробуйте коротший запит або іншу категорію."
                            setTextColor(Color.WHITE)
                            textSize = 13f
                        })
                    } else {
                        results.addView(TextView(this@MainActivity).apply {
                            text = "Знайдено: ${report.results.size} • Результати не підтверджують особу автоматично"
                            setTextColor(gold); textSize = 13f
                        })
                        report.results.forEachIndexed { n, item ->
                            val card = LinearLayout(this@MainActivity).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(dp(10), dp(8), dp(10), dp(8))
                                setBackgroundColor(panel)
                            }
                            card.addView(TextView(this@MainActivity).apply {
                                text = "${n + 1}. ${item.title}"
                                setTextColor(gold); textSize = 15f
                            })
                            card.addView(TextView(this@MainActivity).apply {
                                text = item.snippet.ifBlank { "Опис відсутній" }
                                setTextColor(Color.WHITE); textSize = 13f
                            })
                            card.addView(TextView(this@MainActivity).apply {
                                text = "${item.source} • ${item.url}"
                                setTextColor(0xff9db9e8.toInt()); textSize = 11f
                            })
                            card.setOnClickListener {
                                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url))) }
                                catch (_: Exception) { Toast.makeText(this@MainActivity, "Не вдалося відкрити посилання", Toast.LENGTH_SHORT).show() }
                            }
                            results.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
                        }
                    }
                    val diag = report.diagnostics.joinToString(" • ")
                    if (diag.isNotBlank()) results.addView(TextView(this@MainActivity).apply {
                        text = "Діагностика джерел: $diag"
                        setTextColor(0xffc9c1ad.toInt()); textSize = 11f
                    })
                }
            }.start()
        }
        addText("ПРИВАТНІ / ЗАКРИТІ ДЖЕРЕЛА",17f,gold)
        addText("Імпортуйте власний експорт листування TXT / JSON / HTML. Файл індексується локально на телефоні. Пряме підключення приватних акаунтів потребує окремої офіційної інтеграції.",13f)
        action("＋ Імпортувати власний експорт чату") { openPrivateArchivePicker() }
        addText("Локальне джерело: "+(prefs.getString("private_source_name","")?.ifBlank{"Не імпортовано"}?:"Не імпортовано"),13f,0xffc9c1ad.toInt())
        val privateQuery=field("Пошук у моїх імпортованих чатах…")
        val privateResults=TextView(this).apply{setTextColor(Color.WHITE);textSize=13f;setPadding(dp(10),dp(10),dp(10),dp(10));setBackgroundColor(panel);text="Результати локального пошуку з'являться тут."}
        content.addView(privateResults)
        action("🔐 Шукати у власних приватних даних"){
            val term=privateQuery.text.toString().trim();val data=prefs.getString("private_source_text","").orEmpty()
            if(term.isBlank()){privateResults.text="Введіть запит.";return@action}
            if(data.isBlank()){privateResults.text="Спочатку імпортуйте власний експорт чату.";return@action}
            val lower=data.lowercase();var pos=lower.indexOf(term.lowercase());val snippets=ArrayList<String>()
            while(pos>=0&&snippets.size<25){val st=maxOf(0,pos-160);val en=minOf(data.length,pos+term.length+200);snippets.add("…"+data.substring(st,en).replace("\n"," ")+"…");pos=lower.indexOf(term.lowercase(),pos+term.length)}
            privateResults.text=if(snippets.isEmpty())"Збігів не знайдено." else "Збігів: ${snippets.size}\n\n"+snippets.joinToString("\n\n────────\n\n")
        }
        addText("Закриті чати інших людей без їхнього дозволу недоступні. Не вводьте паролі або коди входу у сторонні форми.",12f,0xffc9c1ad.toInt())
    }

    private fun renderOsintResults(items: List<ua.primeai.app.osint.OsintResult>, diagnostics: List<String> = emptyList()) {
        if (items.isEmpty()) addText("Публічних результатів не знайдено. Спробуйте інше написання або перевірте пізніше.", 14f, Color.LTGRAY)
        items.forEachIndexed { index, item ->
            val safeUri = runCatching { Uri.parse(item.url) }.getOrNull()
            val scheme = safeUri?.scheme?.lowercase().orEmpty()
            val host = safeUri?.host?.removePrefix("www.").orEmpty()
            val validLink = host.isNotBlank() && (scheme == "https" || scheme == "http")
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setBackgroundColor(panel)
            }
            card.addView(TextView(this).apply {
                text = "${index + 1}. ${item.title.ifBlank { "Публічна згадка" }}"
                setTextColor(gold); textSize = 15f
            })
            if (item.snippet.isNotBlank()) card.addView(TextView(this).apply {
                text = item.snippet; setTextColor(Color.WHITE); textSize = 13f
                setPadding(0, dp(5), 0, dp(5))
            })
            card.addView(TextView(this).apply {
                text = "Джерело: ${item.source.ifBlank { "Веб" }} • ${host.ifBlank { "адреса недоступна" }}\nСтатус: не перевірено"
                setTextColor(0xffc9c1ad.toInt()); textSize = 11f
            })
            if (validLink) {
                val open = Button(this).apply {
                    text = "ВІДКРИТИ САЙТ"; isAllCaps = false; setTextColor(gold)
                    setOnClickListener {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, safeUri)) }
                            .onFailure { Toast.makeText(this@MainActivity, "Не вдалося відкрити посилання", Toast.LENGTH_SHORT).show() }
                    }
                }
                card.addView(open, LinearLayout.LayoutParams(-1, dp(44)))
            }
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
        }
        if (diagnostics.isNotEmpty()) addText("Стан джерел: " + diagnostics.distinct().take(8).joinToString(" • "), 11f, 0xffc9c1ad.toInt())
    }

    private fun showOpenDataSearch() {
        base("OSINT • OPEN DATA API")
        addText("Пошук у документованих відкритих API: GDELT (новини), Wikidata (структуровані публічні відомості), GitHub (публічні репозиторії), RDAP (домен/IP), DNS та Wayback Machine. Результати — підказки з джерелом, а не підтвердження особи.", 13f, gold)
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Публічні згадки / новини / Wikidata / GitHub", "Домен • RDAP / DNS / Wayback", "IP • RDAP"))
        }
        content.addView(mode)
        val query = field("Запит, домен або IP-адреса")
        val status = TextView(this).apply { text = "Готово до пошуку."; setTextColor(Color.WHITE); textSize = 13f }
        content.addView(status)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(results)
        action("🔎 ЗАПУСТИТИ ПОШУК У ВІДКРИТИХ API") {
            val value = query.text.toString().trim()
            if (value.length < 2) { status.text = "Введіть запит."; return@action }
            val selectedMode = mode.selectedItemPosition
            status.text = "Опитую відкриті джерела…"
            results.removeAllViews()
            Thread {
                val report = runCatching {
                    val api = ua.primeai.app.osint.OpenDataOsintHelper()
                    when (selectedMode) {
                        1 -> api.lookupDomain(value)
                        2 -> api.lookupIp(value)
                        else -> api.searchPublicMentions(value, 30)
                    }
                }
                runOnUiThread {
                    val data = report.getOrNull()
                    status.text = if (data != null) "Знайдено: ${data.results.size}" else "Помилка: ${report.exceptionOrNull()?.localizedMessage ?: "джерело недоступне"}"
                    data?.results?.forEachIndexed { index, item ->
                        val card = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(10), dp(8), dp(10), dp(8))
                            setBackgroundColor(panel)
                        }
                        card.addView(TextView(this@MainActivity).apply { text = "${index + 1}. ${item.title}"; setTextColor(gold); textSize = 15f })
                        card.addView(TextView(this@MainActivity).apply { text = item.snippet.ifBlank { "Опис відсутній" }; setTextColor(Color.WHITE); textSize = 13f })
                        card.addView(TextView(this@MainActivity).apply { text = "${item.source} • ${item.url}"; setTextColor(0xff9db9e8.toInt()); textSize = 11f })
                        card.setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url))) } }
                        results.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
                    }
                    if (data?.diagnostics?.isNotEmpty() == true) {
                        results.addView(TextView(this@MainActivity).apply {
                            text = data.diagnostics.joinToString("\n")
                            setTextColor(0xffc9c1ad.toInt()); textSize = 11f
                        })
                    }
                    if (data?.results.isNullOrEmpty()) results.addView(TextView(this@MainActivity).apply {
                        text = "Результатів немає. Перевірте запит або спробуйте інше джерело."
                        setTextColor(Color.LTGRAY); textSize = 13f
                    })
                }
            }.start()
        }
        addText("API працюють без обов'язкового ключа в межах доступності та лімітів самих провайдерів. Деякі джерела можуть обмежувати частоту запитів.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showNameSearch() {
        base("OSINT • ПОШУК ЗА ІМ'ЯМ")
        addText("Пошук точних згадок і відкритих профілів. Одне ім'я може належати різним людям — збіги не є підтвердженням особи.", 13f, gold)
        val name = field("Ім'я та прізвище або назва")
        val context = field("Додатковий контекст: місто, компанія, професія (необов'язково)")
        val status = TextView(this).apply { setTextColor(Color.WHITE); text = "Готово до пошуку." }
        content.addView(status)
        action("🔎 ШУКАТИ ЗА ІМ'ЯМ") {
            val value = name.text.toString().trim()
            val extra = context.text.toString().trim()
            if (value.length < 2) { status.text = "Введіть щонайменше 2 символи."; return@action }
            status.text = "Шукаю у відкритих джерелах…"
            Thread {
                val reports = runCatching { ua.primeai.app.osint.NameSearchHelper().search(value, extra) }
                runOnUiThread {
                    status.text = reports.getOrNull()?.let { "Варіантів запиту: ${it.size}" } ?: (reports.exceptionOrNull()?.message ?: "Помилка пошуку")
                    val all = reports.getOrNull().orEmpty()
                    val merged = all.flatMap { it.results }.distinctBy { it.url.substringBefore("#").trimEnd('/').lowercase() }.take(40)
                    renderOsintResults(merged, all.flatMap { it.diagnostics }.distinct())
                }
            }.start()
        }
    }

    private fun showEmailOsint() {
        base("OSINT • EMAIL")
        addText("Перевірка формату, публічних MX-записів домену та точних відкритих згадок email. Не перевіряє власника скриньки й не входить до акаунтів.", 13f, gold)
        val email = field("name@example.com")
        val output = TextView(this).apply {
            setTextColor(Color.WHITE); setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel); setTextIsSelectable(true)
        }
        content.addView(output)
        action("ПЕРЕВІРИТИ EMAIL І ДОМЕН") {
            val value = email.text.toString().trim()
            if (value.isBlank()) { output.text = "Введіть email."; return@action }
            output.text = "Перевіряю формат і DNS…"
            Thread {
                val result = ua.primeai.app.osint.EmailOsintHelper().analyze(value)
                runOnUiThread {
                    output.text = buildString {
                        append("EMAIL: ${result.input}\n")
                        append("Формат: ${if (result.syntaxValid) "коректний" else "некоректний"}\n")
                        append("Домен: ${result.domain ?: "—"}\n")
                        append("MX-сервери: ${result.mxHosts.joinToString().ifBlank { "не знайдено" }}\n\n")
                        append(result.notes.joinToString("\n"))
                    }
                }
            }.start()
        }
        action("ЗНАЙТИ ТОЧНІ ПУБЛІЧНІ ЗГАДКИ EMAIL") {
            val value = email.text.toString().trim()
            if (value.isBlank()) { output.text = "Введіть email."; return@action }
            output.text = "Шукаю точні згадки у відкритому вебі…"
            Thread {
                val report = ua.primeai.app.osint.PublicContactSearchHelper().searchEmail(value, 25)
                runOnUiThread {
                    output.text = "Публічних посилань: ${report.results.size}. Збіг не підтверджує власника адреси."
                    renderOsintResults(report.results, report.diagnostics)
                }
            }.start()
        }
    }

    private fun showUsernameSearch() {
        base("OSINT • USERNAME")
        addText("Пошук відкритих вебзгадок за точним username. Для перевірки профілів на сайтах використовуй також Sherlock і Maigret.", 13f, gold)
        val username = field("Введіть username без @")
        val status = TextView(this).apply { setTextColor(Color.WHITE); text = "Готово до пошуку." }
        content.addView(status)
        action("ЗНАЙТИ ПУБЛІЧНІ ЗГАДКИ") {
            val value = username.text.toString()
            status.text = "Шукаю…"
            Thread {
                val report = runCatching { ua.primeai.app.osint.UsernameOsintHelper().search(value) }
                runOnUiThread {
                    status.text = report.getOrNull()?.let { "Знайдено: ${it.results.size}" } ?: (report.exceptionOrNull()?.message ?: "Помилка")
                    report.getOrNull()?.let { renderOsintResults(it.results, it.diagnostics) }
                }
            }.start()
        }
        action("ВІДКРИТИ SHERLOCK") { showSherlock() }
        action("ВІДКРИТИ MAIGRET") { showMaigret() }
    }

    private fun openPrivateArchivePicker() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "application/json", "text/html", "text/*"))
            }
            startActivityForResult(intent, 106)
        } catch (_: Exception) {
            Toast.makeText(this, "Не вдалося відкрити вибір архіву", Toast.LENGTH_LONG).show()
        }
    }

    private fun openPrivatePhotoLibraryPicker() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            startActivityForResult(intent, 108)
        } catch (_: Exception) {
            Toast.makeText(this, "Не вдалося відкрити галерею", Toast.LENGTH_LONG).show()
        }
    }

    private fun runLocalPhotoSearch(queryUri: Uri) {
        val stored = try { JSONArray(prefs.getString("private_photo_uris", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
        val candidates = (0 until stored.length()).mapNotNull { i ->
            runCatching { Uri.parse(stored.getString(i)) }.getOrNull()
        }
        if (candidates.isEmpty()) {
            Toast.makeText(this, "Спочатку додай власні фото до локальної бібліотеки PRIME AI.", Toast.LENGTH_LONG).show()
            return
        }
        Thread {
            val matches = runCatching {
                ua.primeai.app.osint.LocalPhotoMatchHelper().search(this, queryUri, candidates, 15)
            }.getOrDefault(emptyList())
            runOnUiThread {
                val message = if (matches.isEmpty()) {
                    "Схожих зображень у вибраній локальній бібліотеці не знайдено. Пошук виконувався тільки на цьому телефоні."
                } else {
                    matches.mapIndexed { i, match ->
                        val fileName = runCatching {
                            contentResolver.query(match.uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0) else null
                            }
                        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Фото з локальної бібліотеки"
                        "${i + 1}. $fileName\nСхожість: ${match.similarityPercent}% • відстань: ${match.hammingDistance}"
                    }.joinToString("\n\n") +
                        "\n\nЦе приблизна візуальна схожість, а не встановлення особи чи походження фото."
                }
                android.app.AlertDialog.Builder(this)
                    .setTitle("Локальний пошук у моїх фото")
                    .setMessage(message)
                    .setPositiveButton("OK", null)
                    .show()
            }
        }.start()
    }

    private fun showPhotoReverse() {
        base("OSINT • PHOTO REVERSE")
        addText("Зворотний пошук шукає публічні копії зображення. Вибране фото можна порівняти з твоєю локальною бібліотекою або передати у Google Lens / TinEye вручну після підтвердження. Закриті фото та приватні альбоми сторонніх людей недоступні.", 13f, gold)
        action("🔐 ДОДАТИ МОЇ ФОТО ДО ЛОКАЛЬНОЇ БІБЛІОТЕКИ") { openPrivatePhotoLibraryPicker() }
        action("🗑 ОЧИСТИТИ ЛОКАЛЬНУ БІБЛІОТЕКУ ФОТО") {
            val stored = try { JSONArray(prefs.getString("private_photo_uris", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            for (i in 0 until stored.length()) {
                runCatching { contentResolver.releasePersistableUriPermission(Uri.parse(stored.getString(i)), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            prefs.edit().remove("private_photo_uris").apply()
            Toast.makeText(this, "Локальну бібліотеку фото очищено.", Toast.LENGTH_LONG).show()
        }
        addText("Локальний пошук порівнює вибране фото з фото, які ти сам додав у бібліотеку. Аналіз виконується на телефоні; зображення не передаються в мережу. Можна вибрати кілька зображень.", 12f, 0xffc9c1ad.toInt())
        action("ВІДКРИТИ TINEYE • ЗАВАНТАЖИТИ ФОТО ВРУЧНУ") {
            try { startActivity(Intent(Intent.ACTION_VIEW, ua.primeai.app.osint.PhotoReverseHelper().tinEyePage())) }
            catch (_: Exception) { Toast.makeText(this, "Не вдалося відкрити сервіс", Toast.LENGTH_SHORT).show() }
        }
        action("📷 ВИБРАТИ ФОТО З ТЕЛЕФОНУ ТА ПЕРЕДАТИ ВРУЧНУ") {
            openPicker("image/*", 107)
        }
        action("ВІДКРИТИ GOOGLE LENS") {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com/"))) }
            catch (_: Exception) { Toast.makeText(this, "Не вдалося відкрити сервіс", Toast.LENGTH_SHORT).show() }
        }
        addText("Примітка: сторонні сервіси можуть отримати завантажене зображення відповідно до власних умов і політик конфіденційності.", 12f, Color.LTGRAY)
    }

    private fun showSherlock() {
        base("OSINT PRO • SHERLOCK")
        addText("Пошук нікнейма у відкритих профілях за офіційною базою Sherlock. Потрібен інтернет. Приватні дані та паролі не перевіряються.", 13f, 0xffc9c1ad.toInt())
        val username = field("Введіть username")
        val status = TextView(this).apply { text = "Готово до пошуку."; setTextColor(Color.WHITE); setPadding(dp(10), dp(10), dp(10), dp(10)); setBackgroundColor(panel) }
        content.addView(status)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(results)
        fun manifest(): JSONObject {
            val cache = java.io.File(filesDir, "sherlock-data.json")
            if (cache.exists() && cache.length() > 1000) return JSONObject(cache.readText(Charsets.UTF_8))
            return assets.open("sherlock/data.json").bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        }
        action("🔎 ЗАПУСТИТИ SHERLOCK") {
            val name = username.text.toString().trim()
            if (name.isBlank() || name.length > 80) { Toast.makeText(this, "Введіть username до 80 символів", Toast.LENGTH_SHORT).show(); return@action }
            results.removeAllViews()
            status.text = "Підготовка перевірки…"
            Thread {
                try {
                    val data = manifest()
                    val sites = data.keys().asSequence().toList().filter { key ->
                        val cfg = data.optJSONObject(key)
                        cfg != null && !cfg.optBoolean("isNSFW", false)
                    }
                    val done = java.util.concurrent.atomic.AtomicInteger()
                    val pool = java.util.concurrent.Executors.newFixedThreadPool(18)
                    val clientNoRedirect = http.newBuilder().connectTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
                        .readTimeout(9, java.util.concurrent.TimeUnit.SECONDS).callTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
                        .followRedirects(false).build()
                    val clientRedirect = clientNoRedirect.newBuilder().followRedirects(true).build()
                    val tasks = sites.map { site ->
                        java.util.concurrent.Callable {
                            val cfg = data.optJSONObject(site) ?: JSONObject()
                            val token = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
                            val profile = cfg.optString("url", "").replace("{}", token)
                            var state = "UNKNOWN"
                            var info = "Перевірку не завершено"
                            try {
                                val pattern = cfg.optString("regexCheck", "")
                                if (pattern.isNotBlank() && !Regex(pattern).containsMatchIn(name)) {
                                    state = "SKIP"
                                    info = "Нікнейм не відповідає формату"
                                } else {
                                    val typeValue = cfg.opt("errorType")
                                    val types = if (typeValue is JSONArray) (0 until typeValue.length()).map { typeValue.optString(it) }
                                        else listOf(cfg.optString("errorType", "status_code"))
                                    val probe = cfg.optString("urlProbe", profile).replace("{}", token)
                                    val method = cfg.optString("request_method", if (types.contains("status_code") && !types.contains("message")) "HEAD" else "GET").uppercase()
                                    val req = Request.Builder().url(probe)
                                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
                                    val customHeaders = cfg.optJSONObject("headers")
                                    if (customHeaders != null) {
                                        val headerKeys = customHeaders.keys()
                                        while (headerKeys.hasNext()) {
                                            val headerName = headerKeys.next()
                                            req.header(headerName, customHeaders.optString(headerName))
                                        }
                                    }
                                    when (method) {
                                        "HEAD" -> req.head()
                                        "POST" -> {
                                            val payload = cfg.optJSONObject("request_payload")
                                            val jsonBody = payload?.toString()?.replace("{}", name) ?: "{}"
                                            req.post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
                                        }
                                        else -> req.get()
                                    }
                                    val selectedClient = if (types.contains("response_url")) clientNoRedirect else clientRedirect
                                    selectedClient.newCall(req.build()).execute().use { response ->
                                        val body = response.body?.string().orEmpty().take(350000)
                                        val code = response.code
                                        if (code == 403 || code == 429 || code == 503 || code >= 500 ||
                                            body.contains("challenge-running", true) || body.contains("AwsWafIntegration", true)) {
                                            state = "UNKNOWN"
                                            info = "Сайт обмежив запит: HTTP " + code
                                        } else {
                                            state = "CLAIMED"
                                            for (kind in types) {
                                                if (kind == "message") {
                                                    val errors = cfg.opt("errorMsg")
                                                    val messages = if (errors is JSONArray) (0 until errors.length()).map { errors.optString(it) }
                                                        else if (errors is String) listOf(errors) else emptyList()
                                                    if (messages.any { it.isNotEmpty() && body.contains(it, true) }) state = "AVAILABLE"
                                                }
                                                if (kind == "status_code") {
                                                    val errorCodes = cfg.opt("errorCode")
                                                    val codes = if (errorCodes is JSONArray) (0 until errorCodes.length()).map { errorCodes.optInt(it) }
                                                        else if (errorCodes is Number) listOf(errorCodes.toInt()) else emptyList()
                                                    if (code in codes || code >= 300 || code < 200) state = "AVAILABLE"
                                                }
                                                if (kind == "response_url") {
                                                    val errorUrl = cfg.optString("errorUrl", "").replace("{}", token)
                                                    val location = response.header("Location").orEmpty()
                                                    val redirectedUrl = if (location.isBlank()) response.request.url.toString()
                                                        else response.request.url.resolve(location)?.toString().orEmpty()
                                                    if (errorUrl.isNotBlank() && (location.contains(errorUrl, true) || redirectedUrl.contains(errorUrl, true))) state = "AVAILABLE"
                                                }
                                            }
                                            info = if (state == "CLAIMED") "Можливий профіль • HTTP " + code else "Профіль не знайдено • HTTP " + code
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                state = "UNKNOWN"
                                info = e.javaClass.simpleName + ": " + (e.message ?: "").take(60)
                            } finally {
                                val n = done.incrementAndGet()
                                if (n % 10 == 0 || n == sites.size) runOnUiThread { status.text = "Перевірено " + n + " / " + sites.size + " сайтів…" }
                            }
                            Triple(site, profile, Pair(state, info))
                        }
                    }
                    val checked = pool.invokeAll(tasks).mapNotNull { try { it.get() } catch (_: Exception) { null } }
                    pool.shutdown()
                    val found = checked.filter { it.third.first == "CLAIMED" }.sortedBy { it.first.lowercase() }
                    val unknown = checked.filter { it.third.first == "UNKNOWN" }
                    runOnUiThread {
                        results.removeAllViews()
                        status.text = "Перевірено " + checked.size + " сайтів • можливих профілів: " + found.size + " • невідомих: " + unknown.size
                        fun card(item: Triple<String, String, Pair<String, String>>, positive: Boolean) {
                            val box = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(8)); setBackgroundColor(panel) }
                            box.addView(TextView(this@MainActivity).apply { text = item.first; setTextColor(if (positive) gold else 0xffd5b56c.toInt()); textSize = 15f })
                            box.addView(TextView(this@MainActivity).apply { text = item.third.second; setTextColor(Color.WHITE); textSize = 12f })
                            box.addView(TextView(this@MainActivity).apply { text = item.second; setTextColor(0xff9db9e8.toInt()); textSize = 11f })
                            box.setOnClickListener { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.second))) } catch (_: Exception) {} }
                            results.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
                        }
                        if (found.isEmpty()) results.addView(TextView(this@MainActivity).apply { text = "Можливих профілів не виявлено. Це не гарантує їх відсутність: деякі сайти блокують автоматичні запити."; setTextColor(Color.WHITE) })
                        found.forEach { card(it, true) }
                        if (unknown.isNotEmpty()) {
                            results.addView(TextView(this@MainActivity).apply { text = "НЕВИЗНАЧЕНІ ВІДПОВІДІ: " + unknown.size; setTextColor(0xffd5b56c.toInt()) })
                            unknown.take(25).forEach { card(it, false) }
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread { status.text = "Помилка Sherlock: " + (e.localizedMessage ?: e.javaClass.simpleName) }
                }
            }.start()
        }
        action("↻ ОНОВИТИ БАЗУ САЙТІВ") {
            status.text = "Оновлення офіційної бази…"
            Thread {
                try {
                    val request = Request.Builder().url("https://data.sherlockproject.xyz").header("User-Agent", "PRIME-AI-Sherlock").build()
                    http.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) throw IOException("HTTP " + response.code)
                        val json = JSONObject(raw)
                        if (json.length() < 100) throw IOException("Неповний список сайтів")
                        java.io.File(filesDir, "sherlock-data.json").writeText(json.toString(), Charsets.UTF_8)
                        runOnUiThread { status.text = "Базу оновлено: " + json.length() + " сайтів." }
                    }
                } catch (e: Exception) {
                    runOnUiThread { status.text = "Оновлення не вдалося: " + (e.localizedMessage ?: e.javaClass.simpleName) + ". Працює вбудована база." }
                }
            }.start()
        }
                action("← НАЗАД ДО OSINT") { showOsint() }
        try { addText("Вбудована база: " + manifest().length() + " сайтів. NSFW-ресурси вимкнені.", 12f, 0xffc9c1ad.toInt()) }
        catch (e: Exception) { addText("Помилка читання бази Sherlock: " + e.message, 12f, 0xffff7777.toInt()) }
        addText("Результати евристичні: CAPTCHA, WAF та зміни сайтів можуть давати хибні відповіді. Використовуйте лише для законного пошуку відкритої інформації.", 11f, 0xffb5b0a5.toInt())
    }


    // Maigret-compatible Android adapter: downloads the official public sites database
    // and performs conservative GET-based checks. Unsupported site-specific methods are skipped.
    private fun showMaigret() {
        base("OSINT PRO • MAIGRET")
        addText("Розширений пошук нікнейма за відкритими профілями. PRIME AI завантажує офіційну базу Maigret і перевіряє до 300 публічних сайтів. Це Android-адаптер, а не запуск Python CLI.", 13f, 0xffc9c1ad.toInt())
        val username = field("Введіть username для пошуку").apply { setSingleLine(true) }
        val status = TextView(this).apply { text = "База ще не завантажена."; setTextColor(Color.WHITE); setPadding(dp(10),dp(9),dp(10),dp(9)); setBackgroundColor(panel) }
        content.addView(status)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(results)
        action("⬇ ОНОВИТИ БАЗУ MAIGRET") {
            status.text = "Завантаження офіційної бази Maigret…"
            Thread {
                try {
                    val request = Request.Builder()
                        .url("https://raw.githubusercontent.com/soxoj/maigret/main/maigret/resources/data.json")
                        .header("User-Agent","PRIME-AI-Android")
                        .build()
                    http.newBuilder().connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                        .readTimeout(45, java.util.concurrent.TimeUnit.SECONDS).build()
                        .newCall(request).execute().use { response ->
                            if (!response.isSuccessful) throw IOException("HTTP " + response.code)
                            val body = response.body?.string().orEmpty()
                            val parsed = JSONObject(body)
                            val sites = parsed.optJSONObject("sites") ?: throw IOException("Невірний формат бази")
                            if (sites.length() < 1000) throw IOException("База неповна: " + sites.length())
                            java.io.File(filesDir,"maigret-data.json").writeText(parsed.toString(),Charsets.UTF_8)
                            runOnUiThread { status.text = "Базу Maigret оновлено: ${sites.length()} сайтів." }
                        }
                } catch (e: Exception) {
                    runOnUiThread { status.text = "Оновлення не вдалося: ${e.localizedMessage ?: e.javaClass.simpleName}. Перевірте інтернет." }
                }
            }.start()
        }
        action("🔎 ЗАПУСТИТИ MAIGRET") {
            val name = username.text.toString().trim().removePrefix("@")
            if (name.isBlank() || name.length > 80 || name.any { it.isWhitespace() }) {
                Toast.makeText(this,"Введіть один username без пробілів",Toast.LENGTH_SHORT).show(); return@action
            }
            results.removeAllViews()
            status.text = "Підготовка перевірки…"
            Thread {
                try {
                    val cache = java.io.File(filesDir,"maigret-data.json")
                    if (!cache.exists() || cache.length() <= 10000) throw IOException("Спочатку натисніть «Оновити базу Maigret»")
                    val root = JSONObject(cache.readText(Charsets.UTF_8))
                    val db = root.optJSONObject("sites") ?: throw IOException("У файлі немає бази Maigret")
                    val candidates = ArrayList<Pair<String,JSONObject>>()
                    val keys = db.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val cfg = db.optJSONObject(key) ?: continue
                        val tags = cfg.optJSONArray("tags")
                        var nsfw = false
                        if (tags != null) for (i in 0 until tags.length()) if (tags.optString(i).equals("nsfw",true)) nsfw = true
                        if (!nsfw && !cfg.optBoolean("disabled",false) && cfg.optString("url").contains("{username}")) {
                            candidates.add(key to cfg)
                        }
                    }
                    val sites = candidates.sortedBy { it.second.optInt("alexaRank",Int.MAX_VALUE) }.take(300)
                    val pool = java.util.concurrent.Executors.newFixedThreadPool(12)
                    val tasks = sites.map { entry ->
                        java.util.concurrent.Callable<Pair<String,String>?> {
                            val (site,cfg) = entry
                            val checkType = cfg.optString("checkType","message")
                            // This lightweight adapter supports safe GET probes only.
                            if (checkType !in listOf("message","status_code","response_url")) return@Callable null
                            val token = URLEncoder.encode(name,"UTF-8").replace("+","%20")
                            val profile = cfg.optString("url").replace("{username}",token)
                            val probe = cfg.optString("urlProbe",profile).replace("{username}",token)
                            try {
                                val requestBuilder = Request.Builder().url(probe)
                                    .header("User-Agent","Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
                                val headers = cfg.optJSONObject("headers")
                                if (headers != null) {
                                    val it = headers.keys()
                                    while (it.hasNext()) { val h = it.next(); requestBuilder.header(h,headers.optString(h)) }
                                }
                                val client = http.newBuilder().connectTimeout(7,java.util.concurrent.TimeUnit.SECONDS)
                                    .readTimeout(9,java.util.concurrent.TimeUnit.SECONDS)
                                    .callTimeout(12,java.util.concurrent.TimeUnit.SECONDS).followRedirects(true).build()
                                client.newCall(requestBuilder.get().build()).execute().use { response ->
                                    val body = response.body?.string().orEmpty().take(1_500_000)
                                    val found = when(checkType) {
                                        "status_code" -> response.isSuccessful
                                        "response_url" -> response.isSuccessful && response.request.url.toString().contains(name,true)
                                        else -> {
                                            val present = cfg.optJSONArray("presenseStrs") ?: cfg.optJSONArray("presenceStrs")
                                            val absent = cfg.optJSONArray("absenceStrs")
                                            val hasPresence = present == null || present.length() == 0 ||
                                                (0 until present.length()).any { body.contains(present.optString(it),true) }
                                            val hasAbsence = absent != null && (0 until absent.length()).any { body.contains(absent.optString(it),true) }
                                            response.isSuccessful && hasPresence && !hasAbsence
                                        }
                                    }
                                    if (found) site to profile else null
                                }
                            } catch (_: Exception) { null }
                        }
                    }
                    val futures = pool.invokeAll(tasks)
                    pool.shutdown()
                    val found = futures.mapNotNull { try { it.get() } catch (_: Exception) { null } }
                    runOnUiThread {
                        status.text = "Перевірено: ${sites.size} сайтів • потенційні збіги: ${found.size}. Перевіряйте кожне посилання вручну."
                        results.removeAllViews()
                        if (found.isEmpty()) addText("Підтверджених збігів цим спрощеним адаптером не знайдено. Частина сайтів може блокувати автоматичні запити.",13f)
                        found.forEachIndexed { index, item ->
                            val card = LinearLayout(this@MainActivity).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(10),dp(9),dp(10),dp(9)); setBackgroundColor(panel) }
                            card.addView(TextView(this@MainActivity).apply { text="${index+1}. ${item.first}"; setTextColor(gold); textSize=15f })
                            card.addView(TextView(this@MainActivity).apply { text=item.second; setTextColor(0xff9db9e8.toInt()); textSize=12f })
                            card.setOnClickListener { try { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.second))) } catch (_:Exception) {} }
                            results.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(7) })
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread { status.text = "Помилка бази: ${e.localizedMessage ?: e.javaClass.simpleName}" }
                }
            }.start()
        }
        action("← НАЗАД ДО OSINT") { showOsint() }
        val cache = java.io.File(filesDir,"maigret-data.json")
        addText(if(cache.exists()) "Локальна база Maigret: ${try { JSONObject(cache.readText()).optJSONObject("sites")?.length() ?: 0 } catch(_:Exception){0}} сайтів."
            else "Натисніть «Оновити базу», щоб завантажити Maigret. До цього доступна вбудована база Sherlock.",12f,0xffc9c1ad.toInt())
        addText("Обмеження: адаптер підтримує базові GET-перевірки. Сайти зі спеціальною авторизацією, POST, CAPTCHA або нестандартними перевірками можуть бути пропущені чи давати хибні результати.",11f,0xffb5b0a5.toInt())
    }

    private fun showTelegramOsint() {
        base("OSINT PRO • TELEGRAM")
        addText("Пошук лише у відкритих Telegram-каналах, публічних сторінках та індексованих згадках. Закриті чати й приховані дані користувачів недоступні.",13f,0xffc9c1ad.toInt())
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf("Публічні згадки / ключові слова","Пошук каналу за username","Згадки Telegram ↔ VK у відкритому вебі"))
        }
        content.addView(mode,LinearLayout.LayoutParams(-1,dp(52)))
        val query = field("Username, назва каналу або ключові слова").apply { setSingleLine(true) }
        val status = TextView(this).apply { text="Готово до пошуку."; setTextColor(Color.WHITE); setPadding(dp(9),dp(8),dp(9),dp(8)); setBackgroundColor(panel) }
        content.addView(status)
        val results = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        content.addView(results)
        action("🔎 ШУКАТИ У ПУБЛІЧНИХ ДЖЕРЕЛАХ") {
            val raw = query.text.toString().trim().removePrefix("@")
            if(raw.isBlank()){Toast.makeText(this,"Введіть запит",Toast.LENGTH_SHORT).show();return@action}
            val q = when(mode.selectedItemPosition) {
                1 -> "site:t.me/$raw OR site:telegram.me/$raw"
                2 -> "\"$raw\" (site:t.me OR site:vk.com)"
                else -> "\"$raw\" site:t.me"
            }
            status.text="Пошук у відкритих індексах…"
            results.removeAllViews()
            Thread {
                val found=ArrayList<Triple<String,String,String>>()
                val diagnostics=ArrayList<String>()
                for(engine in listOf("https://html.duckduckgo.com/html/?q=","https://www.bing.com/search?q=")) {
                    try {
                        val url=engine+URLEncoder.encode(q,"UTF-8")
                        val req=Request.Builder().url(url).header("User-Agent","Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36").build()
                        http.newCall(req).execute().use { response ->
                            diagnostics.add("${Uri.parse(url).host}: HTTP ${response.code}")
                            if(!response.isSuccessful)return@use
                            val doc=org.jsoup.Jsoup.parse(response.body?.string().orEmpty(),url)
                            val blocks=if(url.contains("duckduckgo")) doc.select(".result,.web-result") else doc.select("li.b_algo")
                            for(block in blocks) {
                                val a=block.selectFirst("a.result__a,h2 a,h3 a,a[href^=http]")?:continue
                                val href=a.absUrl("href").ifBlank{a.attr("href")}
                                val title=a.text().trim()
                                val desc=block.text().take(500)
                                if(title.length>2 && href.startsWith("http") && found.none{it.second==href}) found.add(Triple(title,href,desc))
                                if(found.size>=25)break
                            }
                        }
                    } catch(e:Exception){diagnostics.add(e.javaClass.simpleName)}
                    if(found.size>=25)break
                }
                runOnUiThread {
                    results.removeAllViews()
                    status.text=if(found.isEmpty()) "Немає результатів або пошукові системи обмежили запит. ${diagnostics.joinToString(" • ")}"
                        else "Знайдено ${found.size} публічних результатів. Це збіги за текстом, не підтвердження особи."
                    found.forEachIndexed { i,item ->
                        val card=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(9),dp(10),dp(9));setBackgroundColor(panel)}
                        card.addView(TextView(this@MainActivity).apply{text="${i+1}. ${item.first}";setTextColor(gold);textSize=15f})
                        card.addView(TextView(this@MainActivity).apply{text=item.third;setTextColor(Color.WHITE);textSize=12f})
                        card.addView(TextView(this@MainActivity).apply{text=item.second;setTextColor(0xff9db9e8.toInt());textSize=11f})
                        card.setOnClickListener{try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.second)))}catch(_:Exception){}}
                        results.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)})
                    }
                }
            }.start()
        }
        action("🛡 АНАЛІЗ МОГО TELEGRAM-БОТА / КАНАЛУ") { showTelegramBotIntel() }
        action("🤖 ВІДКРИТИ БОТ ПОШУКУ ЗА ID") {
            try { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/tTlbJglhKEWlrFC6q2GG4N8wrBot"))) }
            catch(_:Exception){Toast.makeText(this,"Telegram не знайдено",Toast.LENGTH_SHORT).show()}
        }
        action("🆔 ВІДКРИТИ USERNAME → ID BOT") {
            try { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/username_to_id_bot"))) }
            catch(_:Exception){}
        }
        action("← НАЗАД ДО OSINT") { showOsint() }
        addText("ID-боти запускаються зовні: Telegram не дозволяє PRIME AI читати відповіді стороннього бота без його API або коду. Не використовуйте сторонні сервіси для отримання прихованих номерів чи приватного листування.",12f,0xffc9c1ad.toInt())
    }


    // Read-only subset of Tosint-style enrichment using only the user's own Bot API token.
    private fun showTelegramBotIntel() {
        base("TELEGRAM • BOT INTELLIGENCE")
        addText("Аналізує лише вашого Telegram-бота та канали/групи, до яких він має дозволений доступ. Спочатку підключіть власний токен у меню «Акаунти». Токен не передається до сторонніх сервісів.",13f,0xffc9c1ad.toInt())
        val token = prefs.getString("telegram_bot_token","").orEmpty()
        if(token.isBlank()) {
            addText("Власний Telegram-бот не підключено.",15f,0xffffb36b.toInt())
            action("ПЕРЕЙТИ ДО ПІДКЛЮЧЕННЯ") { showAccounts() }
            action("← НАЗАД") { showTelegramOsint() }
            return
        }
        addText("Підключений бот: @"+(prefs.getString("telegram_bot_name","") ?: "невідомо"),14f,gold)
        val target = field("Публічний @username каналу або ID чату").apply { setSingleLine(true) }
        val status = TextView(this).apply { text="Готово до перевірки."; setTextColor(Color.WHITE); setPadding(dp(10),dp(9),dp(10),dp(9)); setBackgroundColor(panel) }
        content.addView(status)
        val report = TextView(this).apply { textSize=13f; setTextColor(Color.WHITE); setPadding(dp(10),dp(10),dp(10),dp(10)); setBackgroundColor(panel); setTextIsSelectable(true) }
        content.addView(report)
        action("🔎 ОТРИМАТИ ДОЗВОЛЕНІ МЕТАДАНІ") {
            val chat = target.text.toString().trim()
            if(chat.isBlank()){Toast.makeText(this,"Вкажіть @username або ID чату",Toast.LENGTH_SHORT).show();return@action}
            status.text="Запит до офіційного Telegram Bot API…"
            report.text=""
            Thread {
                fun api(method:String, params:Map<String,String> = emptyMap()): JSONObject {
                    val query=params.entries.joinToString("&") { "${URLEncoder.encode(it.key,"UTF-8")}=${URLEncoder.encode(it.value,"UTF-8")}" }
                    val url="https://api.telegram.org/bot$token/$method"+if(query.isBlank()) "" else "?$query"
                    val req=Request.Builder().url(url).header("User-Agent","PRIME-AI-Android").get().build()
                    http.newBuilder().connectTimeout(10,java.util.concurrent.TimeUnit.SECONDS).readTimeout(15,java.util.concurrent.TimeUnit.SECONDS).build()
                        .newCall(req).execute().use { response ->
                            val raw=response.body?.string().orEmpty()
                            val json=JSONObject(raw)
                            if(!response.isSuccessful || !json.optBoolean("ok")) throw IOException(json.optString("description","Telegram API HTTP ${response.code}"))
                            return json.optJSONObject("result") ?: JSONObject()
                        }
                }
                try {
                    val bot=api("getMe")
                    val webhook=try { api("getWebhookInfo") } catch(_:Exception){JSONObject()}
                    val commands=try { api("getMyCommands") } catch(_:Exception){JSONObject()}
                    val chatInfo=try { api("getChat",mapOf("chat_id" to chat)) } catch(e:Exception){JSONObject().put("_error",e.localizedMessage ?: "недоступно")}
                    val chatId=chatInfo.optString("id","")
                    val memberCount=if(chatId.isNotBlank()) try { api("getChatMemberCount",mapOf("chat_id" to chatId)).optInt("result",-1) } catch(_:Exception){-1} else -1
                    val admins=if(chatId.isNotBlank()) try { api("getChatAdministrators",mapOf("chat_id" to chatId)).optJSONArray("result")?.length() ?: -1 } catch(_:Exception){-1} else -1
                    val commandArray=commands.optJSONArray("result")
                    val commandText=if(commandArray==null || commandArray.length()==0) "не задано" else
                        (0 until minOf(commandArray.length(),30)).joinToString(", ") { commandArray.optJSONObject(it)?.optString("command","")?.let { c -> "/$c" } ?: "" }
                    val hookUrl=webhook.optString("url","")
                    val hookHost=try { Uri.parse(hookUrl).host ?: "не налаштовано" } catch(_:Exception){"не налаштовано"}
                    val textOut=buildString {
                        append("БОТ\nІм'я: ${bot.optString("first_name")}\nUsername: @${bot.optString("username")}\nID: ${bot.optString("id")}\n")
                        append("Webhook: ${if(hookUrl.isBlank()) "не налаштовано" else hookHost}\nКоманди: $commandText\n")
                        append("\nЧАТ / КАНАЛ\n")
                        if(chatInfo.has("_error")) append("Помилка доступу: ${chatInfo.optString("_error")}\n")
                        else {
                            append("Назва: ${chatInfo.optString("title",chatInfo.optString("first_name","—"))}\n")
                            append("Тип: ${chatInfo.optString("type","—")}\nID: ${chatInfo.optString("id","—")}\n")
                            append("Username: ${chatInfo.optString("username").ifBlank{"—"}}\n")
                            append("Опис: ${chatInfo.optString("description").ifBlank{"—"}}\n")
                            append("Учасників: ${if(memberCount>=0) memberCount else "недоступно"}\n")
                            append("Адміністраторів: ${if(admins>=0) admins else "недоступно"}\n")
                        }
                        append("\nTelegram API не повертає історію чужих приватних чатів. Відсутність поля або помилка доступу не означає, що даних не існує.")
                    }
                    runOnUiThread { status.text="Перевірку завершено."; report.text=textOut }
                } catch(e:Exception) {
                    runOnUiThread { status.text="Помилка Telegram API: ${e.localizedMessage ?: e.javaClass.simpleName}" }
                }
            }.start()
        }
        action("← НАЗАД ДО TELEGRAM OSINT") { showTelegramOsint() }
    }



    // Native Android X-osint-inspired public-data tools. No private-account access.
    private fun showXOsintSuite() {
        base("X-OSINT • OPEN SOURCE INTELLIGENCE")
        addText("Перевірка публічних технічних даних: IP, DNS, поштовий домен, VIN та CVE. Дані надсилаються лише до зазначених відкритих довідкових сервісів. Не вводьте чужі приватні дані без законної підстави.", 13f, 0xffc9c1ad.toInt())
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("IP-адреса • IPWho.is + RDAP", "Домен • DNS + RDAP", "Email • MX / SPF / DMARC", "VIN • NHTSA", "CVE • NVD"))
        }
        content.addView(mode, LinearLayout.LayoutParams(-1, dp(52)))
        val input = field("Введіть IP, домен, email, VIN або CVE / назву ПЗ")
        val report = TextView(this).apply {
            text = "Результат з'явиться тут."
            textSize = 13f; setTextColor(Color.WHITE); setTextIsSelectable(true)
            setPadding(dp(12), dp(12), dp(12), dp(12)); setBackgroundColor(panel)
        }
        content.addView(report, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        fun get(url: String): String {
            val req = Request.Builder().url(url).header("User-Agent", "PRIME-AI-Android/0.5").header("Accept", "application/json").build()
            http.newCall(req).execute().use { r ->
                val body = r.body?.string().orEmpty()
                if (!r.isSuccessful) throw IOException("HTTP ${r.code} • ${Uri.parse(url).host}")
                return body
            }
        }
        fun dns(name: String, type: String): List<String> {
            val url = "https://dns.google/resolve?name=" + URLEncoder.encode(name, "UTF-8") + "&type=" + type
            val a = JSONObject(get(url)).optJSONArray("Answer") ?: return emptyList()
            return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("data")?.takeIf { v -> v.isNotBlank() } }
        }
        action("🔎 ПЕРЕВІРИТИ") {
            val value = input.text.toString().trim()
            if (value.isBlank()) { Toast.makeText(this, "Введіть значення", Toast.LENGTH_SHORT).show(); return@action }
            report.text = "Виконується запит…"
            val selected = mode.selectedItemPosition
            Thread {
                val out = StringBuilder()
                try {
                    when (selected) {
                        0 -> {
                            val ip = value.removePrefix("[").removeSuffix("]")
                            val addr = try { java.net.InetAddress.getByName(ip) } catch (_: Exception) { null }
                            if (addr == null || addr.hostAddress != ip) throw IllegalArgumentException("Введіть коректну IP-адресу.")
                            val j = JSONObject(get("https://ipwho.is/" + URLEncoder.encode(ip, "UTF-8")))
                            if (!j.optBoolean("success", false)) throw IOException(j.optString("message", "IP lookup failed"))
                            val c = j.optJSONObject("connection") ?: JSONObject()
                            val t = j.optJSONObject("timezone") ?: JSONObject()
                            out.append("IP INTELLIGENCE\nIP: ${j.optString("ip")}\nТип: ${j.optString("type")}\nКраїна: ${j.optString("country")}\nРегіон / місто: ${j.optString("region")} / ${j.optString("city")}\nISP: ${c.optString("isp")}\nОрганізація: ${c.optString("org")}\nASN: ${c.optString("asn")}\nЧасовий пояс: ${t.optString("id")}\nОрієнтовні координати: ${j.optString("latitude")}, ${j.optString("longitude")}\n")
                            try {
                                val rd = JSONObject(get("https://rdap.org/ip/" + URLEncoder.encode(ip, "UTF-8")))
                                out.append("\nRDAP\nМережа: ${rd.optString("name")}\nHandle: ${rd.optString("handle")}\nДіапазон: ${rd.optString("startAddress")} — ${rd.optString("endAddress")}\n")
                            } catch (e: Exception) { out.append("\nRDAP недоступний: ${e.message}\n") }
                            out.append("\nIP-геолокація приблизна; це не GPS і не точна адреса людини.")
                        }
                        1, 2 -> {
                            val domain = if (selected == 2) {
                                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches()) throw IllegalArgumentException("Некоректний формат email.")
                                value.substringAfterLast('@').lowercase()
                            } else value.lowercase().removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore(':').trimEnd('.')
                            if (!domain.contains('.') || domain.any { it.isWhitespace() }) throw IllegalArgumentException("Введіть коректний домен.")
                            out.append(if (selected == 2) "EMAIL DOMAIN CHECK\nАдреса: $value\nДомен: $domain\n" else "DOMAIN INTELLIGENCE\nДомен: $domain\n")
                            val types = if (selected == 2) listOf("MX", "TXT") else listOf("A", "AAAA", "MX", "NS", "TXT", "CAA")
                            for (type in types) {
                                try {
                                    val records = dns(if (selected == 2 && type == "TXT") "_dmarc.$domain" else domain, type)
                                    val filtered = if (selected == 2 && type == "TXT") records.filter { it.contains("v=DMARC1", true) } else records
                                    out.append("\n$type:\n").append(if (filtered.isEmpty()) "Немає записів\n" else filtered.joinToString("\n") + "\n")
                                } catch (e: Exception) { out.append("\n$type: ${e.message}\n") }
                            }
                            if (selected == 2) {
                                val spf = try { dns(domain, "TXT").filter { it.contains("v=spf1", true) } } catch (_: Exception) { emptyList() }
                                out.append("\nSPF:\n").append(if (spf.isEmpty()) "SPF не знайдено\n" else spf.joinToString("\n") + "\n")
                                out.append("\nПеревірено лише формат і DNS. Існування скриньки, власника та її активність не встановлено.")
                            } else {
                                try {
                                    val rd = JSONObject(get("https://rdap.org/domain/" + URLEncoder.encode(domain, "UTF-8")))
                                    out.append("\nRDAP handle: ${rd.optString("handle")}\nСтатуси: ${rd.optJSONArray("status")?.let { a -> (0 until a.length()).map { a.optString(it) }.joinToString(", ") } ?: "—"}\n")
                                } catch (e: Exception) { out.append("\nRDAP недоступний: ${e.message}\n") }
                                out.append("\nDNS та реєстраційні дані можуть змінюватися.")
                            }
                        }
                        3 -> {
                            val vin = value.uppercase().replace(" ", "").replace("-", "")
                            if (vin.length != 17 || vin.any { it !in "ABCDEFGHJKLMNPRSTUVWXYZ0123456789" }) throw IllegalArgumentException("VIN має 17 символів; I, O та Q не використовуються.")
                            val j = JSONObject(get("https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValuesExtended/$vin?format=json"))
                            val row = j.optJSONArray("Results")?.optJSONObject(0) ?: JSONObject()
                            out.append("VIN DECODER • NHTSA\nVIN: $vin\n")
                            for ((key, label) in listOf("Make" to "Марка", "Manufacturer" to "Виробник", "Model" to "Модель", "ModelYear" to "Рік", "VehicleType" to "Тип", "BodyClass" to "Кузов", "PlantCountry" to "Країна виробництва", "FuelTypePrimary" to "Паливо", "DriveType" to "Привід", "EngineCylinders" to "Циліндри", "DisplacementL" to "Об'єм двигуна")) {
                                val v = row.optString(key, "")
                                if (v.isNotBlank()) out.append("$label: $v\n")
                            }
                            out.append("\nДекодер NHTSA може не мати повних даних для окремих ринків.")
                        }
                        else -> {
                            val url = "https://services.nvd.nist.gov/rest/json/cves/2.0?keywordSearch=" + URLEncoder.encode(value, "UTF-8") + "&resultsPerPage=10"
                            val rows = JSONObject(get(url)).optJSONArray("vulnerabilities") ?: JSONArray()
                            out.append("NVD • CVE SEARCH\nЗапит: $value\nЗбігів: ${rows.length()}\n")
                            for (i in 0 until rows.length()) {
                                val cve = rows.optJSONObject(i)?.optJSONObject("cve") ?: continue
                                val desc = cve.optJSONArray("descriptions") ?: JSONArray()
                                var summary = ""
                                for (k in 0 until desc.length()) { val d = desc.optJSONObject(k) ?: continue; if (d.optString("lang") == "en") { summary = d.optString("value"); break } }
                                out.append("\n${cve.optString("id")}\n${summary.take(600)}\n")
                            }
                            if (rows.length() == 0) out.append("\nЗбігів не знайдено.")
                            out.append("\nПеревіряйте версію ПЗ та рекомендації виробника.")
                        }
                    }
                } catch (e: Exception) { out.append("ПОМИЛКА\n${e.localizedMessage ?: e.javaClass.simpleName}\nПеревірте дані та інтернет-з'єднання.") }
                runOnUiThread { report.text = out.toString() }
            }.start()
        }
        action("📋 КОПІЮВАТИ ЗВІТ") {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("PRIME AI X-OSINT", report.text))
            Toast.makeText(this, "Звіт скопійовано", Toast.LENGTH_SHORT).show()
        }
        action("← НАЗАД ДО OSINT") { showOsint() }
        addText("Джерела: DNS Google, RDAP, IPWho.is, NHTSA та NVD. Результати довідкові: IP-геолокація приблизна, а email-перевірка не визначає власника чи факт існування скриньки.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showOsintEngines() {
        base("OSINT ENGINE HUB • ПРОФЕСІЙНІ ІНСТРУМЕНТИ")
        addText("Підключення до окремого Linux OSINT Gateway. Python-інструменти виконуються на твоєму сервері, а PRIME AI керує запуском і показує структуровані результати.", 13f, gold)
        addText("ВАЖЛИВО: для віддаленого підключення потрібен HTTPS через приватний VPN або захищений reverse proxy. Не відкривай порт Gateway безпосередньо в інтернет.", 12f, 0xffc9c1ad.toInt())

        val savedUrl = prefs.getString("prime_osint_gateway_url", "") ?: ""
        val server = field("HTTPS адреса Gateway, наприклад https://osint.example.com")
        server.setSingleLine(true)
        server.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        server.setText(savedUrl)
        val token = field("API ключ доступу • зберігається зашифровано")
        token.setSingleLine(true)
        token.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        token.transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
        token.setText(ua.primeai.app.osint.OsintGatewayKeyStore(this).get())
        val status = TextView(this).apply {
            text = "Стан: сервер не перевірено"
            textSize = 13f; setTextColor(Color.WHITE); setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel); setTextIsSelectable(true)
        }
        content.addView(status)
        action("ЗБЕРЕГТИ ПІДКЛЮЧЕННЯ") {
            val url = server.text.toString().trim().trimEnd('/')
            val secret = token.text.toString().trim()
            if (!url.startsWith("https://") || secret.length < 24) {
                status.text = "Вкажи HTTPS адресу та довгий API ключ (не менше 24 символів)."
                return@action
            }
            prefs.edit().putString("prime_osint_gateway_url", url).apply()
            ua.primeai.app.osint.OsintGatewayKeyStore(this).save(secret)
            status.text = "Адресу та ключ збережено. Ключ зашифровано Android Keystore."
            Toast.makeText(this, "Підключення збережено", Toast.LENGTH_SHORT).show()
        }
        action("ПЕРЕВІРИТИ GATEWAY ТА ВСТАНОВЛЕНІ ІНСТРУМЕНТИ") {
            val url = server.text.toString().trim().trimEnd('/')
            val secret = token.text.toString().trim()
            if (!url.startsWith("https://") || secret.isBlank()) {
                status.text = "Спочатку введи HTTPS адресу й API ключ."
                return@action
            }
            status.text = "Перевіряю авторизацію та доступність інструментів…"
            Thread {
                try {
                    val data = ua.primeai.app.osint.OsintGatewayClient(url, secret).check()
                    val health = data.optJSONObject("health") ?: org.json.JSONObject()
                    val engines = health.optJSONObject("engines") ?: org.json.JSONObject()
                    val message = buildString {
                        append("Gateway: ${health.optString("status", "невідомо")}\n")
                        listOf("theHarvester", "SpiderFoot", "recon-ng").forEach { name ->
                            val item = engines.optJSONObject(name) ?: org.json.JSONObject()
                            append("$name: ${if (item.optBoolean("installed")) "встановлено" else "не виявлено"}")
                            append(" • підтримка: ${item.optString("scope", "—")}\n")
                        }
                        append("\nРежим: лише пасивний збір відкритих даних.")
                    }
                    runOnUiThread { status.text = message }
                } catch (e: Exception) {
                    runOnUiThread { status.text = "Помилка підключення: ${e.message ?: e.javaClass.simpleName}" }
                }
            }.start()
        }

        addText("НОВИЙ ДОЗВОЛЕНИЙ ПОШУК", 16f, gold)
        val targetType = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Домен / сайт", "Email", "Телефон у форматі +380…", "IP-адреса", "Публічний username"))
        }
        content.addView(targetType, LinearLayout.LayoutParams(-1, dp(52)))
        val target = field("Введи власні дані або дані людини, яка надала згоду")
        target.setSingleLine(true)
        content.addView(target)
        val spider = CheckBox(this).apply { text = "SpiderFoot • email / phone / domain / IP / username"; setTextColor(Color.WHITE); isChecked = true }
        val harvest = CheckBox(this).apply { text = "theHarvester • домени та публічні контакти домену"; setTextColor(Color.WHITE); isChecked = true }
        val recon = CheckBox(this).apply { text = "recon-ng • пасивна розвідка домену"; setTextColor(Color.WHITE); isChecked = true }
        content.addView(spider); content.addView(harvest); content.addView(recon)
        fun updateEngineAvailability() {
            val domain = targetType.selectedItemPosition == 0
            spider.isEnabled = true
            harvest.isEnabled = domain
            recon.isEnabled = domain
            if (!domain) { harvest.isChecked = false; recon.isChecked = false }
        }
        targetType.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) { updateEngineAvailability() }
        }
        updateEngineAvailability()
        val consent = CheckBox(this).apply {
            text = "Підтверджую: це мій номер / email / профіль / домен або маю чітку згоду власника на перевірку."
            setTextColor(gold); buttonTintList = android.content.res.ColorStateList.valueOf(gold)
        }
        content.addView(consent)
        val output = TextView(this).apply {
            text = "Результати перевірки з'являться тут."
            setTextColor(Color.WHITE); textSize = 13f
            setPadding(dp(10), dp(10), dp(10), dp(10)); setBackgroundColor(panel); setTextIsSelectable(true)
        }
        content.addView(output)
        action("▶ ЗАПУСТИТИ ПАСИВНИЙ OSINT") {
            val url = server.text.toString().trim().trimEnd('/')
            val secret = token.text.toString().trim()
            val value = target.text.toString().trim()
            if (!url.startsWith("https://") || secret.isBlank()) {
                output.text = "Спочатку налаштуй HTTPS Gateway та API ключ."
                return@action
            }
            if (value.isBlank()) { output.text = "Введи ціль пошуку."; return@action }
            if (!consent.isChecked) { output.text = "Підтверди власність даних або згоду людини."; return@action }
            val selected = buildList {
                if (spider.isChecked) add("SpiderFoot")
                if (harvest.isChecked) add("theHarvester")
                if (recon.isChecked) add("recon-ng")
            }
            if (selected.isEmpty()) { output.text = "Обери хоча б один інструмент."; return@action }
            val kind = listOf("domain", "email", "phone", "ip", "username")[targetType.selectedItemPosition]
            if (kind != "domain" && !spider.isChecked) {
                output.text = "Для цього типу даних потрібен SpiderFoot."
                return@action
            }
            prefs.edit().putString("prime_osint_gateway_url", url).apply()
            ua.primeai.app.osint.OsintGatewayKeyStore(this).save(secret)
            output.text = "Запускаю пасивний пошук…"
            Thread {
                try {
                    val client = ua.primeai.app.osint.OsintGatewayClient(url, secret)
                    val id = client.start(value, kind, selected)
                    var scan: ua.primeai.app.osint.GatewayScan? = null
                    for (attempt in 0 until 120) {
                        Thread.sleep(3000)
                        scan = client.getScan(id)
                        val current = scan
                        runOnUiThread { output.text = "Сканування: ${current.status}\nЦіль: ${current.target}\nЗібрано знахідок: ${current.findings.size}" }
                        if (scan.status == "completed" || scan.status == "failed") break
                    }
                    val finalScan = scan
                    runOnUiThread {
                        if (finalScan == null) { output.text = "Не отримано стан сканування."; return@runOnUiThread }
                        output.text = buildString {
                            append("СТАН: ${finalScan.status}\nЦіль: ${finalScan.target}\nЗнахідок: ${finalScan.findings.size}\n\n")
                            finalScan.engineStatus.forEach { (engine, detail) -> append("$engine: $detail\n\n") }
                            if (finalScan.findings.isEmpty()) append("Публічних збігів не отримано. Нуль результатів не доводить відсутність даних.")
                        }
                        finalScan.findings.forEachIndexed { index, finding ->
                            val card = LinearLayout(this@MainActivity).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(dp(10), dp(8), dp(10), dp(8)); setBackgroundColor(panel)
                            }
                            card.addView(TextView(this@MainActivity).apply {
                                text = "${index + 1}. ${finding.title} • ${finding.type}"
                                setTextColor(gold); textSize = 14f
                            })
                            card.addView(TextView(this@MainActivity).apply {
                                text = finding.value
                                setTextColor(Color.WHITE); textSize = 13f; setTextIsSelectable(true)
                            })
                            card.addView(TextView(this@MainActivity).apply {
                                text = "Джерело: ${finding.source} • Достовірність: ${finding.confidence}"
                                setTextColor(0xffc9c1ad.toInt()); textSize = 11f
                            })
                            if (finding.url.startsWith("https://") || finding.url.startsWith("http://")) {
                                card.addView(Button(this@MainActivity).apply {
                                    text = "ВІДКРИТИ ДЖЕРЕЛО"; isAllCaps = false; setTextColor(gold)
                                    setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(finding.url))) } }
                                })
                            }
                            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread { output.text = "Помилка OSINT Gateway: ${e.message ?: e.javaClass.simpleName}" }
                }
            }.start()
        }
        addText("Покриття: для email і телефону запускається SpiderFoot; theHarvester та recon-ng наразі працюють лише з доменом. Інструменти не встановлюються всередину APK — їхній Linux runtime запускається на твоєму сервері. Вони не відкривають приватні профілі, не підтверджують власника номера та не витягують приватні фото.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showPhoneNumberAnalyzer() {
        base("PHONE OSINT • НОМЕР ТЕЛЕФОНУ")
        addText("Локальний аналіз номера на базі Google libphonenumber (той самий клас задач, що й PhoneNumberKit). Перевіряє формат і нумераційний план, але не встановлює власника, абонента, точну адресу чи поточну доступність номера.",13f,0xffc9c1ad.toInt())
        addText("Публічний пошук за номером надсилає введений запит у зовнішні пошукові системи та відкриті API. Локальний пошук по імпортованому архіву залишається на телефоні.", 12f, 0xffc9c1ad.toInt())
        val region = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf("Україна (+380)","Польща (+48)","Німеччина (+49)","Велика Британія (+44)","США / Канада (+1)","Франція (+33)","Автовизначення за +кодом"))
        }
        content.addView(region,LinearLayout.LayoutParams(-1,dp(52)))
        val input = field("Номер або текст із номерами").apply { minLines=2; maxLines=5 }
        val result = TextView(this).apply {
            text="Результат з'явиться тут."
            textSize=13f
            setTextColor(Color.WHITE)
            setPadding(dp(12),dp(10),dp(12),dp(10))
            setBackgroundColor(panel)
            setTextIsSelectable(true)
        }
        content.addView(result,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
        val util = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance()
        fun typeName(type: com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType): String = when(type) {
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.MOBILE -> "Мобільний"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.FIXED_LINE -> "Стаціонарний"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.FIXED_LINE_OR_MOBILE -> "Стаціонарний або мобільний"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.TOLL_FREE -> "Безкоштовний сервісний"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.PREMIUM_RATE -> "Преміум-тариф"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.SHARED_COST -> "Спільна оплата"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.VOIP -> "VoIP"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.PERSONAL_NUMBER -> "Персональний"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.PAGER -> "Пейджер"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.UAN -> "UAN"
            com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.VOICEMAIL -> "Голосова пошта"
            else -> "Невідомий тип"
        }
        action("🔎 ПЕРЕВІРИТИ НОМЕР") {
            val raw=input.text.toString().trim()
            if(raw.isBlank()){Toast.makeText(this,"Введіть номер",Toast.LENGTH_SHORT).show();return@action}
            try {
                val regionCode = listOf("UA","PL","DE","GB","US","FR","")[region.selectedItemPosition]
                val parsed = util.parse(raw,regionCode.ifBlank{null})
                val possible = util.isPossibleNumber(parsed)
                val valid = util.isValidNumber(parsed)
                val e164 = util.format(parsed,com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.E164)
                val international = util.format(parsed,com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL)
                val national = util.format(parsed,com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.NATIONAL)
                val country = util.getRegionCodeForNumber(parsed)
                val countryName = try { java.util.Locale("",country).getDisplayCountry(java.util.Locale("uk")) } catch(_:Exception){country}
                val type = typeName(util.getNumberType(parsed))
                result.text = "РЕЗУЛЬТАТ\n" +
                    "Можливий формат: ${if(possible) "так" else "ні"}\n" +
                    "Валідний за нумераційним планом: ${if(valid) "так" else "ні"}\n" +
                    "Країна / регіон: ${countryName.ifBlank{country}} ($country)\n" +
                    "Тип за планом: $type\n" +
                    "E.164: $e164\nМіжнародний: $international\nНаціональний: $national\n\n" +
                    "Це перевірка структури номера. Вона не доводить, що номер виданий, активний або належить конкретній людині."
            } catch(e: Exception) {
                result.text = "Не вдалося розібрати номер. Перевірте код країни та введення. Для міжнародного номера використовуйте формат +380…\n\nДеталі: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
        }
        action("🧾 ЗНАЙТИ НОМЕРИ В ТЕКСТІ") {
            val raw=input.text.toString()
            if(raw.isBlank()){Toast.makeText(this,"Вставте текст для локального аналізу",Toast.LENGTH_SHORT).show();return@action}
            try {
                val regionCode = listOf("UA","PL","DE","GB","US","FR","")[region.selectedItemPosition]
                val matches = util.findNumbers(raw,regionCode.ifBlank{null})
                val lines = ArrayList<String>()
                for(match in matches) {
                    val number = match.number()
                    lines.add("${util.format(number,com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL)}  •  E.164: ${util.format(number,com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.E164)}  •  ${if(util.isValidNumber(number)) "валідний формат" else "невалідний формат"}")
                    if(lines.size>=50) break
                }
                result.text = if(lines.isEmpty()) "Номерів не знайдено." else "ЗНАЙДЕНО КАНДИДАТІВ: ${lines.size}\n\n"+lines.joinToString("\n\n")+
                    "\n\nВитягнуто локально. Це не встановлює власника чи фактичну активність номерів."
            } catch(e:Exception) {
                result.text = "Помилка аналізу тексту: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
        }
        action("📋 КОПІЮВАТИ РЕЗУЛЬТАТ") {
            val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Phone OSINT",result.text))
            Toast.makeText(this,"Результат скопійовано",Toast.LENGTH_SHORT).show()
        }
action("🌐 ПОШУК ТОЧНИХ ПУБЛІЧНИХ ЗГАДОК ЗА НОМЕРОМ") {
            val raw = input.text.toString().trim()
            if (raw.isBlank()) { result.text = "Введіть номер."; return@action }
            val regionCode = listOf("UA","PL","DE","GB","US","FR","")[region.selectedItemPosition]
            val parsed = runCatching { util.parse(raw, regionCode.ifBlank { null }) }.getOrNull()
            if (parsed == null || !util.isPossibleNumber(parsed)) { result.text = "Спочатку введіть номер у коректному форматі."; return@action }
            val e164 = util.format(parsed, com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.E164)
            val digits = e164.filter(Char::isDigit)
            result.text = "Шукаю точні публічні згадки номера $e164…"
            Thread {
                val report = ua.primeai.app.osint.PublicContactSearchHelper().searchPhone(e164, digits, 25)
                runOnUiThread {
                    result.text = "Пошук завершено. Відкритих посилань: ${report.results.size}. Вебзбіги не встановлюють власника, місто проживання чи адресу."
                    renderOsintResults(report.results, report.diagnostics)
                }
            }.start()
        }
        action("🔐 ЗНАЙТИ НОМЕР У МОЄМУ ІМПОРТОВАНОМУ АРХІВІ") {
            val raw = input.text.toString().trim()
            val data = prefs.getString("private_source_text", "").orEmpty()
            if (raw.isBlank()) { result.text = "Введіть номер."; return@action }
            if (data.isBlank()) { result.text = "Спочатку імпортуйте власний TXT / JSON / HTML експорт у розділі OSINT."; return@action }
            val regionCode = listOf("UA","PL","DE","GB","US","FR","")[region.selectedItemPosition]
            val target = runCatching { util.parse(raw, regionCode.ifBlank { null }) }.getOrNull()
            if (target == null) { result.text = "Не вдалося розібрати номер."; return@action }
            val targetE164 = util.format(target, com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.E164)
            val matches = runCatching { util.findNumbers(data, regionCode.ifBlank { null }).asSequence()
                .filter { util.format(it.number(), com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.E164) == targetE164 }
                .take(30).map { match ->
                    val start = (match.start() - 140).coerceAtLeast(0)
                    val end = (match.end() + 180).coerceAtMost(data.length)
                    data.substring(start, end).replace("\n", " ")
                }.toList() }.getOrDefault(emptyList())
            result.text = if (matches.isEmpty()) "У власному імпортованому архіві збігів не знайдено."
                else "Збігів у власному архіві: ${matches.size}\n\n" + matches.joinToString("\n\n────────\n\n")
        }
        action("← НАЗАД ДО OSINT") { showOsint() }
        addText("Підказка: для українських номерів оберіть Україна, якщо номер введено без +380. Локальна перевірка й пошук в архіві працюють на телефоні; лише кнопка публічного пошуку передає запит зовнішнім джерелам.",12f,0xffc9c1ad.toInt())
    }

    private fun showDigitalEngineeringLab() {
        base("DIGITAL ENGINEERING LAB")
        addText("Навчальна лабораторія PRIME AI: огляд відкритих проєктів, протоколів, API та Android-адаптацій. Тут зібрані матеріали з репозиторіїв, які ти надіслав.", 14f, gold)

        addText("PHONE INTELLIGENCE", 17f, gold)
        addText("PhoneNumberKit / Google libphonenumber — розбір, нормалізація, перевірка нумераційного плану, формат E.164 та пошук номерів у тексті. В PRIME AI вже використовується Android-бібліотека Google libphonenumber.", 13f)
        action("ВІДКРИТИ PHONE OSINT") { showPhoneNumberAnalyzer() }

        addText("Dial2Verify Twilio • LEGACY PHONE VERIFICATION", 17f, gold)
        addText("Дослідницький приклад підтвердження номера через пропущений дзвінок у Twilio. Репозиторій позначений автором як deprecated: Caller ID можна підмінити, тому цей метод не можна використовувати як надійну автентифікацію. У PRIME AI його не вбудовуємо. Для підтвердження власного номера в сервісі краще застосовувати офіційний Twilio Verify з одноразовим кодом через захищений сервер; секрети Twilio не зберігати в APK.", 13f)
        action("ДЖЕРЕЛО: Dial2Verify Twilio") { openEngineeringSource("https://github.com/natsu90/dial2verify-twilio") }
        action("ОФІЦІЙНИЙ TWILIO VERIFY") { openEngineeringSource("https://www.twilio.com/docs/verify") }

        action("ДЖЕРЕЛО: PhoneNumberKit") { openEngineeringSource("https://github.com/PhoneNumberKit/PhoneNumberKit") }

        addText("GetContact Bot • PRIVATE API SECURITY REVIEW", 17f, gold)
        addText("v1a0/telegram-getcontact-bot звертається до неофіційного приватного API GetContact і повертає displayName та crowd-sourced tags, а також лічильники квоти. Для роботи потрібні TOKEN і FINAL_KEY з приватних даних офіційного застосунку; код відтворює внутрішній протокол і використовує застарілий endpoint. PRIME AI не буде витягувати ці ключі, маскуватися під офіційний клієнт або запитувати чужі контактні теги: це приватні персональні дані, а сторонній клієнт створює ризик компрометації облікового запису. Безпечні перевірки номера залишаються в PHONE OSINT: формат, валідність, регіон, тип нумерації, доступні метадані оператора та відкриті публічні згадки з джерелом і датою.", 13f)
        action("ДЖЕРЕЛО: GetContact Telegram Bot") { openEngineeringSource("https://github.com/v1a0/telegram-getcontact-bot") }

        addText("Inspector • PHONE OSINT REFERENCE", 17f, gold)
        addText("Inspector v1.1 (Python, GPL-3.0) орієнтований переважно на французькі номери: phonenumbers, форматування, країна, часовий пояс і оператор, а також зовнішні reputation/free-lookup сторінки. У коді також є перевірки існування акаунтів Amazon та Instagram за номером через сторонню бібліотеку ignorant. Ці перевірки не переносимо: вони можуть розкривати факт реєстрації людини в сервісах і залежать від нестабільних endpoint-ів та rate limits. Основна безпечна частина вже покривається нашим Phone OSINT на Google libphonenumber; дані оператора/регіону не доводять власника чи точне місце перебування.", 13f)
        action("ДЖЕРЕЛО: Inspector") { openEngineeringSource("https://github.com/N0rz3/Inspector") }


        addText("TruecallerJS — дослідницький адаптер", 17f, gold)
        addText("Збережено опис функцій: авторизаційний потік OTP, пошук номера, bulk search та формат відповіді (ім'я/альтернативне ім'я, адреси й інтернет-ідентифікатори, якщо сервіс їх повертає). Це неофіційний клієнт до внутрішніх endpoint-ів Truecaller; сумісність не гарантована. Не зберігати installationId у відкритому вигляді та не обходити захист сервісу. Для практики використовувати власний акаунт і дозволений доступ.", 13f)
        action("ДЖЕРЕЛО: TruecallerJS") { openEngineeringSource("https://github.com/sumithemmadi/truecallerjs") }

        addText("PhoneInfoga / Phunter — OSINT-дослідження", 17f, gold)
        addText("PhoneInfoga: модульна схема пошуку відкритих згадок і базової інформації про номер; зовнішні сканери можуть вимагати ключі API. Phunter: дослідницькі перевірки номера, репутації та відкритих довідників. В PRIME AI ці можливості мають бути окремими джерелами з посиланням, датою та рівнем достовірності; приватні профілі та перевірки існування акаунтів не автоматизуються.", 13f)
        action("ДЖЕРЕЛО: PhoneInfoga") { openEngineeringSource("https://github.com/sundowndev/phoneinfoga") }
        action("ДЖЕРЕЛО: Phunter") { openEngineeringSource("https://github.com/N0rz3/Phunter") }

        addText("MESSENGER PRIVACY LAB • DEVICE ACTIVITY TRACKER", 17f, gold)
        addText("Збережено технічний опис RTT-метрик, історії вимірювань і графіків. У PRIME AI допускається лише тест між власними пристроями/акаунтами за явної згоди обох сторін, з видимими тестовими повідомленнями. Приховані probe-повідомлення для визначення активності сторонніх людей не реалізуються.", 13f)
        action("ДЖЕРЕЛО: Device Activity Tracker") { openEngineeringSource("https://github.com/gommzystudio/device-activity-tracker") }

        addText("X-OSINT • TECHNICAL LOOKUPS", 17f, gold)
        addText("IP / RDAP, DNS, email-domain records, VIN та CVE вже мають окремий нативний екран. Результати довідкові; IP-геолокація приблизна, а MX/SPF/DMARC не підтверджують власника пошти.", 13f)
        action("ВІДКРИТИ X-OSINT") { showXOsintSuite() }
        action("ДЖЕРЕЛО: X-osint") { openEngineeringSource("https://github.com/TermuxHackz/X-osint") }

        addText("TEL-AGENT • VOICE AI GATEWAY", 17f, gold)
        addText("Окремий серверний сервіс для SIP/AI-дзвінків і каналів. У PRIME AI вже є базовий екран адреси сервера та перевірки /health; повне керування дзвінками потребує авторизованої API-інтеграції.", 13f)
        action("ВІДКРИТИ TEL-AGENT CONNECT") { showTelAgentConnect() }
        action("ДЖЕРЕЛО: Tel-Agent") { openEngineeringSource("https://github.com/Dpro-at/Tel-Agent") }

        addText("ПРАВИЛА ЛАБОРАТОРІЇ", 17f, gold)
        addText("• Аналізуємо вихідний код, API-схеми та протоколи.\n• Тестуємо на власних акаунтах, пристроях і тестових серверах.\n• Токени зберігаємо лише у захищеному сховищі; не додаємо секрети до Git.\n• Не виконуємо приховане стеження, обхід авторизації або отримання чужих приватних даних.\n• Кожен зовнішній результат має містити джерело, час отримання та застереження щодо точності.", 13f)
        action("← НАЗАД ДО ГОЛОВНОГО МЕНЮ") { showHome() }
    }


    private fun showTheSpysJobLab() {
        base("THE SPY'S JOB • OSINT LAB")
        addText("Нативний Android-набір PRIME AI за напрямами The Spy's Job. Це не запуск оригінального Linux-скрипта: модулі відкривають уже реалізовані інструменти PRIME AI або пояснюють доступні публічні перевірки.", 14f, gold)
        addText("1. USERNAME / ALIAS", 17f, gold)
        addText("Пошук однакового псевдоніма у відкритих профілях. Результати евристичні; збіг імені не доводить, що профілі належать одній людині.", 13f)
        action("SHERLOCK • ПОШУК USERNAME") { showSherlock() }
        action("MAIGRET • РОЗШИРЕНИЙ ПОШУК") { showMaigret() }
        addText("2. WEBSITE / DOMAIN / COMPANY", 17f, gold)
        addText("Публічні DNS-записи та RDAP уже доступні в X-OSINT. Активне сканування портів, пошук реальної IP-адреси за CDN/WAF та перевірки серверів доступні лише для власних систем або за письмовим дозволом; автоматично їх не запускаємо.", 13f)
        action("DOMAIN • DNS / RDAP") { showXOsintSuite() }
        addText("3. EMAIL / PHONE", 17f, gold)
        addText("Для email перевіряються формат і публічні MX/SPF/DMARC-записи домену. Для номера — локальна перевірка формату, регіону та типу нумерації. Це не пошук прихованого власника і не підтвердження реєстрації в сторонніх сервісах.", 13f)
        action("EMAIL • X-OSINT") { showXOsintSuite() }
        action("PHONE • PHONE OSINT") { showPhoneNumberAnalyzer() }
        addText("4. SOCIAL NETWORKS / PERSON", 17f, gold)
        addText("Можна досліджувати публічні сторінки та відкриті згадки. Закриті профілі, приватні публікації, обхід входу та збирання приватних контактів не підтримуються.", 13f)
        action("TELEGRAM • ПУБЛІЧНІ КАНАЛИ") { showTelegramOsint() }
        addText("5. IMAGE / METADATA", 17f, gold)
        addText("Аналізуйте метадані лише зображень, які ви маєте право перевіряти. EXIF може містити модель камери, час або координати, якщо автор залишив ці поля. Не завантажуйте чужі приватні фото до сторонніх сервісів.", 13f)
        action("ВІДКРИТИ PHOTO STUDIO") { showImages() }
        addText("6. YOUTUBE VIDEO / CHANNEL", 17f, gold)
        addText("Публічні відео й канали можна аналізувати через офіційні API або відкриті сторінки: назва, опис, дата, доступна статистика та мініатюри. Для повнішої статистики може знадобитися YouTube Data API.", 13f)
        action("ВІДКРИТИ YOUTUBE") {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))) }
            catch (_: Exception) { Toast.makeText(this, "Не вдалося відкрити YouTube", Toast.LENGTH_SHORT).show() }
        }
        addText("ДЖЕРЕЛО ТА ЛІЦЕНЗІЯ", 17f, gold)
        addText("The Spy's Job v2.1 — Python/Bash, GPL-3.0. PRIME AI використовує його як функціональний орієнтир; вихідний код і скрипти проєкту не копіюються в застосунок. Для Android інструменти реалізуються нативно та через дозволені API.", 12f, 0xffc9c1ad.toInt())
        action("ВІДКРИТИ ОРИГІНАЛЬНИЙ РЕПОЗИТОРІЙ") { openEngineeringSource("https://github.com/XDeadHackerX/The_spy_job") }
        action("← ДО DIGITAL ENGINEERING LAB") { showDigitalEngineeringLab() }
    }

    private fun openEngineeringSource(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, "Не вдалося відкрити посилання", Toast.LENGTH_SHORT).show() }
    }

    private fun showCyberLab() {
        base("PRIME AI • CYBER LAB")
        addText("Локальна лабораторія для перевірки ВЛАСНИХ паролів і навчання. Введені значення обробляються лише на телефоні: модуль не надсилає їх у мережу та не зберігає.", 14f, 0xffc9c1ad.toInt())

        addText("1. АУДИТ ВЛАСНОГО ПАРОЛЯ", 17f, gold)
        val passwordInput = field("Введіть пароль для локальної перевірки", true)
        val passwordResult = TextView(this).apply {
            text = "Результат перевірки з'явиться тут."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(passwordResult, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        action("ПЕРЕВІРИТИ СТІЙКІСТЬ") {
            val p = passwordInput.text?.toString().orEmpty()
            if (p.isEmpty()) {
                passwordResult.text = "Введіть пароль. Не використовуйте пароль від банку або критично важливого акаунта; для навчання краще взяти схожий тестовий приклад."
            } else {
                val lower = p.lowercase()
                val checks = listOf(
                    "Довжина не менше 12 символів" to (p.length >= 12),
                    "Є великі та малі літери" to (p.any { it.isUpperCase() } && p.any { it.isLowerCase() }),
                    "Є цифри" to p.any { it.isDigit() },
                    "Є спеціальні символи" to p.any { !it.isLetterOrDigit() },
                    "Не схожий на поширений пароль" to !(lower in listOf("password", "qwerty", "123456", "12345678", "admin", " letmein"))
                )
                val score = checks.count { it.second }
                val level = when {
                    p.length < 8 || score <= 1 -> "СЛАБКИЙ"
                    score <= 3 -> "СЕРЕДНІЙ"
                    else -> "СИЛЬНІШИЙ"
                }
                passwordResult.text = "Оцінка: $level ($score/5)\n" +
                    checks.joinToString("\n") { (label, ok) -> (if (ok) "✓ " else "• ") + label } +
                    "\n\nПорада: використовуйте унікальну парольну фразу з 4–5 випадкових слів, менеджер паролів і двофакторний захист. Це орієнтовна локальна оцінка, не гарантія безпеки."
            }
        }

        addText("2. НАВЧАЛЬНИЙ СИМУЛЯТОР ВХОДУ", 17f, gold)
        addText("Ізольований приклад працює тільки всередині додатка. Він не підключається до сайтів і не перевіряє реальні акаунти. Тестові дані: логін demo, пароль PrimeLab!2026.", 13f, 0xffc9c1ad.toInt())
        val demoUser = field("Тестовий логін")
        val demoPassword = field("Тестовий пароль", true)
        val demoResult = TextView(this).apply {
            text = "Стан тестового стенду: готовий."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(demoResult, LinearLayout.LayoutParams(-1, -2))
        var failedAttempts = 0
        var demoLocked = false
        action("ПЕРЕВІРИТИ ТЕСТОВИЙ ВХІД") {
            if (demoLocked) {
                demoResult.text = "Тестовий стенд заблокований після 5 невдалих спроб. Натисніть «Скинути симулятор»."
            } else if (demoUser.text.toString() == "demo" && demoPassword.text.toString() == "PrimeLab!2026") {
                demoResult.text = "Успішний тестовий вхід. Навчальний стенд підтвердив правильні тестові дані."
                failedAttempts = 0
            } else {
                failedAttempts++
                if (failedAttempts >= 5) demoLocked = true
                demoResult.text = "Невірні тестові дані. Спроба $failedAttempts/5. " +
                    if (demoLocked) "Стенд заблоковано." else "Після 5 помилок стенд заблокується."
            }
        }
        action("СКИНУТИ СИМУЛЯТОР") {
            failedAttempts = 0
            demoLocked = false
            demoUser.text.clear()
            demoPassword.text.clear()
            demoResult.text = "Стан тестового стенду: готовий."
        }

        addText("3. SHA-256 • НАВЧАЛЬНЕ ХЕШУВАННЯ", 17f, gold)
        val hashInput = field("Введіть тестовий текст для хешування")
        val hashResult = TextView(this).apply {
            text = "SHA-256 буде показано тут."
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(hashResult, LinearLayout.LayoutParams(-1, -2))
        action("ОБЧИСЛИТИ SHA-256") {
            val raw = hashInput.text.toString()
            if (raw.isBlank()) {
                hashResult.text = "Введіть тестовий текст."
            } else {
                val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
                val hex = bytes.joinToString("") { "%02x".format(it) }
                hashResult.text = "SHA-256:\n$hex\n\nХеш не є паролем і не дозволяє увійти в акаунт. Не хешуйте тут справжні секрети."
            }
        }

        addText("4. ТЕСТ ДВОФАКТОРНОЇ АВТЕНТИФІКАЦІЇ (ЛОКАЛЬНИЙ)", 17f, gold)
        addText("Навчальна симуляція одноразового коду. Код створюється тільки на цьому телефоні, діє 60 секунд і не пов'язаний з Instagram, Telegram чи будь-яким реальним акаунтом.", 13f, 0xffc9c1ad.toInt())
        val otpInput = field("Введіть одноразовий код із симулятора")
        val otpResult = TextView(this).apply {
            text = "Спочатку згенеруйте тестовий код."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(otpResult, LinearLayout.LayoutParams(-1, -2))
        var demoOtp: String? = null
        var otpExpiresAt = 0L
        var otpAttempts = 0
        var otpLocked = false
        action("ЗГЕНЕРУВАТИ ТЕСТОВИЙ КОД") {
            demoOtp = "%06d".format(java.security.SecureRandom().nextInt(1000000))
            otpExpiresAt = System.currentTimeMillis() + 60_000L
            otpAttempts = 0
            otpLocked = false
            otpInput.text.clear()
            otpResult.text = "ДЕМО-КОД: $demoOtp\nДіє 60 секунд. Це навчальний код, не код реального акаунта."
        }
        action("ПЕРЕВІРИТИ ТЕСТОВИЙ КОД") {
            val expected = demoOtp
            when {
                otpLocked -> otpResult.text = "Симулятор заблоковано після 5 невдалих спроб. Згенеруйте новий код."
                expected == null -> otpResult.text = "Спочатку згенеруйте тестовий код."
                System.currentTimeMillis() > otpExpiresAt -> {
                    demoOtp = null
                    otpResult.text = "Термін дії коду минув. Згенеруйте новий."
                }
                otpInput.text.toString() == expected -> {
                    demoOtp = null
                    otpResult.text = "✓ Код прийнято. Навчальна перевірка 2FA успішна."
                }
                else -> {
                    otpAttempts++
                    if (otpAttempts >= 5) otpLocked = true
                    otpResult.text = "Код не збігається. Спроба $otpAttempts/5." +
                        if (otpLocked) " Симулятор заблоковано." else " Перевірте код і повторіть."
                }
            }
        }

        addText("5. САМООЦІНКА ЗАХИСТУ ОБЛІКОВОГО ЗАПИСУ", 17f, gold)
        addText("Позначте те, що вже налаштовано у ваших акаунтах. PRIME AI підрахує ризики локально; жодних даних акаунта не запитує та не підключається до сервісів.", 13f, 0xffc9c1ad.toInt())
        val securityChecks = listOf(
            "Увімкнена двоетапна перевірка / 2FA",
            "Пароль унікальний і не використовується на інших сайтах",
            "Перевірені активні сеанси, невідомі завершені",
            "Захищена пошта та номер для відновлення",
            "Увімкнені сповіщення про нові входи"
        )
        val checkViews = securityChecks.map { label ->
            android.widget.CheckBox(this).apply {
                text = label
                setTextColor(Color.WHITE)
                buttonTintList = android.content.res.ColorStateList.valueOf(gold)
                textSize = 14f
                isChecked = false
            }.also { content.addView(it) }
        }
        val auditResult = TextView(this).apply {
            text = "Результат самооцінки з'явиться тут."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(auditResult, LinearLayout.LayoutParams(-1, -2))
        action("ОЦІНИТИ РИЗИКИ ЗАХИСТУ") {
            val done = checkViews.count { it.isChecked }
            val missing = securityChecks.filterIndexed { index, _ -> !checkViews[index].isChecked }
            val level = when {
                done == 5 -> "НИЗЬКИЙ ЗА ОЗНАКАМИ САМООЦІНКИ"
                done >= 3 -> "СЕРЕДНІЙ"
                else -> "ПІДВИЩЕНИЙ"
            }
            auditResult.text = "Орієнтовний рівень ризику: $level ($done/5)\n" +
                if (missing.isEmpty()) "Усі базові пункти позначені. Перевірте їх фактично в офіційних налаштуваннях." else
                    "Що варто налаштувати або перевірити:\n" + missing.joinToString("\n") { "• $it" } +
                    "\n\nЦе самооцінка, а не технічне сканування акаунта."
        }

        addText("Важливо: модуль не обходить чужу авторизацію, не підбирає паролі до реальних сервісів і не читає приватні повідомлення. Для власного акаунта використовуйте офіційне відновлення доступу та дозволені інструменти безпеки.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showAnalysis() = showSharedTools("АНАЛІЗ • PRIME AI", "Спільні інструменти для аналізу даних, перевірок і пояснення результатів.")

    private fun showLearning() = showSharedTools("НАВЧАННЯ • PRIME AI", "Ті самі інструменти у навчальному режимі: розбирайте результати та вивчайте принципи їх роботи.")

    private fun showSharedTools(sectionTitle: String, sectionIntro: String) {
        base(sectionTitle)
        addText(sectionIntro, 14f)
        addText("СПІЛЬНИЙ AI-ІНСТРУМЕНТ", 17f, gold)
        addText("Однаковий AI-аналіз доступний у Cyber Lab, Аналізі та Навчанні. Виберіть завдання й додайте власний текст, лог, конфігурацію або навчальний приклад.", 13f)
        val taskMode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf(
                "Комплексний аналіз",
                "Пояснити покроково",
                "Знайти помилки та ризики",
                "Порівняти два фрагменти",
                "Підсумувати й виділити факти",
                "Створити навчальний план",
                "Перевірити конфігурацію / лог"
            ))
        }
        content.addView(taskMode)
        val taskInput = field("Вставте текст, лог, конфігурацію або запит…").apply {
            minLines = 4
            maxLines = 8
            layoutParams = LinearLayout.LayoutParams(-1, dp(150)).apply { bottomMargin = dp(8) }
        }
        val taskOutput = TextView(this).apply {
            text = "Результат AI-аналізу з'явиться тут."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel)
            setTextIsSelectable(true)
        }
        content.addView(taskOutput)
        val runTask = Button(this).apply {
            text = "▶ Виконати AI-завдання"
            setTextColor(gold)
            isAllCaps = false
        }
        content.addView(runTask, LinearLayout.LayoutParams(-1, dp(54)))
        runTask.setOnClickListener {
            val source = taskInput.text.toString().trim()
            if (source.isBlank()) {
                taskOutput.text = "Спочатку введіть текст або опис завдання."
                return@setOnClickListener
            }
            if (source.length > 12000) {
                taskOutput.text = "Занадто великий текст. Максимум — 12 000 символів за один запит."
                return@setOnClickListener
            }
            if (busy) {
                taskOutput.text = "Зачекайте: попередній AI-запит ще виконується."
                return@setOnClickListener
            }
            val instruction = listOf(
                "Виконай комплексний аналіз, відокрем факти від припущень і вкажи невизначеність.",
                "Поясни матеріал покроково простою українською мовою, наведи навчальний приклад.",
                "Знайди помилки, слабкі місця та ризики. Запропонуй безпечні способи виправлення.",
                "Порівняй два фрагменти, покажи відмінності, переваги й недоліки.",
                "Стисло підсумуй матеріал, виділи ключові факти та питання для перевірки.",
                "Створи послідовний навчальний план від базового до просунутого рівня з практикою.",
                "Проаналізуй конфігурацію або лог, поясни помилки й запропонуй безпечну діагностику."
            )[taskMode.selectedItemPosition]
            busy = true
            runTask.isEnabled = false
            taskOutput.text = "AI аналізує…"
            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", "Ти PRIME AI — український технічний аналітик і викладач. Працюй лише з даними, які користувач має право аналізувати. Не вигадуй результати перевірок, чітко позначай припущення та пояснюй обмеження. Для кібербезпеки надавай захисні й навчальні рекомендації для власних або явно дозволених систем."))
                .put(JSONObject().put("role", "user").put("content", instruction + "\n\nМатеріал для роботи:\n" + source))
            val body = JSONObject().put("messages", messages)
            val request = Request.Builder()
                .url("https://udwbrzpezggyhtapihvq.supabase.co/functions/v1/prime-ai-gemini")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    runOnUiThread {
                        busy = false
                        runTask.isEnabled = true
                        taskOutput.text = "Помилка з'єднання: ${e.localizedMessage ?: "перевірте інтернет"}"
                    }
                }
                override fun onResponse(call: Call, response: Response) {
                    val code = response.code
                    val raw = response.use { it.body?.string().orEmpty() }
                    val answer = try {
                        if (code !in 200..299) {
                            val detail = try { JSONObject(raw).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
                            "Помилка AI API ($code): ${detail?.takeIf { it.isNotBlank() } ?: raw.take(500)}"
                        } else {
                            val choices = JSONObject(raw).optJSONArray("choices")
                            if (choices == null || choices.length() == 0) "AI не повернув результат."
                            else choices.getJSONObject(0).getJSONObject("message").optString("content", "Порожня відповідь AI.")
                        }
                    } catch (e: Exception) { "Не вдалося прочитати відповідь: ${e.localizedMessage}" }
                    runOnUiThread {
                        busy = false
                        runTask.isEnabled = true
                        taskOutput.text = answer
                    }
                }
            })
        }
        addText("ЛОКАЛЬНІ ІНСТРУМЕНТИ • працюють без AI-запиту", 16f, gold)
        addText("АНАЛІЗ СТІЙКОСТІ ПАРОЛЯ", 17f, gold)
        val password = field("Введіть тестовий пароль для локального аналізу")
        val passwordResult = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel)
            text = "Результат аналізу з'явиться тут."
        }
        content.addView(passwordResult)
        action("Перевірити стійкість") {
            val value = password.text.toString()
            if (value.isEmpty()) {
                passwordResult.text = "Введіть тестовий пароль."
            } else {
                val pool = (if (value.any { it.isLowerCase() }) 26 else 0) +
                    (if (value.any { it.isUpperCase() }) 26 else 0) +
                    (if (value.any { it.isDigit() }) 10 else 0) +
                    (if (value.any { !it.isLetterOrDigit() }) 33 else 0)
                val entropy = value.length * (if (pool > 0) kotlin.math.ln(pool.toDouble()) / kotlin.math.ln(2.0) else 0.0)
                val level = when {
                    entropy < 28 -> "Дуже слабкий"
                    entropy < 36 -> "Слабкий"
                    entropy < 60 -> "Середній"
                    entropy < 80 -> "Сильний"
                    else -> "Дуже сильний"
                }
                val hints = ArrayList<String>()
                if (value.length < 12) hints.add("збільште довжину до 12+ символів")
                if (!value.any { it.isLowerCase() } || !value.any { it.isUpperCase() }) hints.add("поєднайте великі та малі літери")
                if (!value.any { it.isDigit() }) hints.add("додайте цифри")
                if (!value.any { !it.isLetterOrDigit() }) hints.add("додайте спеціальні символи")
                passwordResult.text = "Оцінка: $level\nОрієнтовна ентропія: %.1f біт\nДовжина: %d символів\nРекомендації: %s\n\nОцінка приблизна; витоки та повторне використання не перевіряються.".format(java.util.Locale.US, entropy, value.length, if (hints.isEmpty()) "використовуйте унікальний пароль" else hints.joinToString("; "))
            }
        }
        addText("АНАЛІЗ ХЕШІВ • SHA-256", 17f, gold)
        val hashInput = field("Введіть власний текст або тестовий хеш")
        val hashResult = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(hashResult)
        action("Обчислити SHA-256 / визначити формат") {
            val value = hashInput.text.toString()
            if (value.isBlank()) {
                hashResult.text = "Введіть текст або хеш."
            } else {
                val isHex = value.matches(Regex("(?i)^[0-9a-f]+$"))
                val format = if (!isHex) "Текст (не схожий на hex-хеш)" else when (value.length) {
                    32 -> "Можливий MD5"
                    40 -> "Можливий SHA-1"
                    64 -> "Можливий SHA-256"
                    128 -> "Можливий SHA-512"
                    else -> "Hex-рядок; алгоритм не визначено"
                }
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                hashResult.text = "Формат: $format\nSHA-256 від введеного значення:\n$digest\n\nВизначення за довжиною не доводить алгоритм. Відновлення паролів не виконується."
            }
        }
        addText("НАВЧАЛЬНА МОДЕЛЬ ПЕРЕБОРУ", 17f, gold)
        val lengthField = field("Довжина тестового пароля (1–32)").apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("8")
        }
        val charset = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Цифри (10 символів)", "Малі літери (26)", "Літери + цифри (36)", "Усі типові символи (95)"))
        }
        content.addView(charset)
        val estimate = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f; setPadding(dp(10), dp(8), dp(10), dp(8)) }
        content.addView(estimate)
        action("Розрахувати простір комбінацій") {
            val n = lengthField.text.toString().toIntOrNull()
            if (n == null || n !in 1..32) {
                estimate.text = "Вкажіть довжину від 1 до 32."
            } else {
                val alphabet = listOf(10, 26, 36, 95)[charset.selectedItemPosition]
                val bits = n * (kotlin.math.ln(alphabet.toDouble()) / kotlin.math.ln(2.0))
                val combinations = Math.pow(alphabet.toDouble(), n.toDouble())
                estimate.text = "Набір символів: $alphabet\nКомбінацій: %.4e\nЕнтропія простору: %.1f біт\n\nЦе математична оцінка, реальний підбір не запускається.".format(java.util.Locale.US, combinations, bits)
            }
        }
        addText("ПРАВИЛА ЛАБОРАТОРІЇ", 17f, gold)
        addText("Працюйте лише з власними паролями, файлами та тестовими хешами. Не вводьте справжні паролі від важливих акаунтів. Модуль не підбирає паролі до облікових записів, не обходить шифрування та не атакує сторонні системи.", 13f)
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

    private fun imageEndpoint(baseUrl:String):String {
        var clean=baseUrl.trim().trimEnd('/')
        if(clean.endsWith("/chat/completions")) clean=clean.removeSuffix("/chat/completions")
        return if(clean.endsWith("/v1")) "$clean/images/generations" else "$clean/v1/images/generations"
    }

    private fun showMediaWorkspace() {
        base("MEDIA WORKSPACE • МЕДІА ТА СТИЛЬ")
        addText("Єдиний простір для пошуку, створення й редагування медіа та налаштування стилю PRIME AI.", 14f, gold)
        addText("СТИЛЬ СПІЛКУВАННЯ", 14f, gold)
        val style = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Звичайний", "Різкий", "З лайкою"))
            setSelection(listOf("Звичайний", "Різкий", "З лайкою").indexOf(prefs.getString("assistant_style", "Звичайний")).coerceAtLeast(0))
        }
        content.addView(style, LinearLayout.LayoutParams(-1, dp(52)))
        action("ЗБЕРЕГТИ СТИЛЬ") { prefs.edit().putString("assistant_style", style.selectedItem.toString()).apply(); Toast.makeText(this, "Стиль збережено", Toast.LENGTH_SHORT).show() }
        addText("ПОШУК ФОТО ТА ВІДЕО У ВІДКРИТИХ ДЖЕРЕЛАХ", 14f, gold)
        val query = field("Що шукати?")
        val adultGate = CheckBox(this).apply { text = "Мені є 18 років — дозволяю законний дорослий пошук"; setTextColor(Color.WHITE); buttonTintList = android.content.res.ColorStateList.valueOf(gold) }
        content.addView(adultGate)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(results)
        action("🔎 ШУКАТИ") {
            val term = query.text.toString().trim()
            if (term.isBlank()) { Toast.makeText(this, "Введи запит", Toast.LENGTH_SHORT).show(); return@action }
            val adult = Regex("(?i)\\b(porn|porno|xxx|nude|nudes|sex|эрот|порно|нюд|интим)\\b")
            if (adult.containsMatchIn(term) && !adultGate.isChecked) { Toast.makeText(this, "Для дорослого пошуку підтверди 18+", Toast.LENGTH_LONG).show(); return@action }
            results.removeAllViews()
            results.addView(TextView(this).apply { text = "Шукаю…"; setTextColor(gold) })
            Thread {
                val report = ua.primeai.app.osint.OpenWebSearchHelper().search(term, 20)
                runOnUiThread {
                    results.removeAllViews()
                    if (report.results.isEmpty()) results.addView(TextView(this@MainActivity).apply { text = "Результатів немає. " + report.diagnostics.joinToString(" • "); setTextColor(Color.WHITE) })
                    report.results.forEachIndexed { index, item ->
                        val link = runCatching { Uri.parse(item.url) }.getOrNull()
                        val host = link?.host?.removePrefix("www.").orEmpty()
                        val card = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(12), dp(10), dp(12), dp(10))
                            setBackgroundColor(panel)
                        }
                        card.addView(TextView(this@MainActivity).apply {
                            text = "${index + 1}. ${item.title.ifBlank { "Результат пошуку" }}"
                            textSize = 14f; setTextColor(gold)
                        })
                        if (item.snippet.isNotBlank()) card.addView(TextView(this@MainActivity).apply {
                            text = item.snippet
                            textSize = 13f; setTextColor(Color.WHITE)
                            setPadding(0, dp(5), 0, dp(5))
                        })
                        card.addView(TextView(this@MainActivity).apply {
                            text = "${item.source} • ${host.ifBlank { "посилання недоступне" }}"
                            textSize = 11f; setTextColor(0xffc9c1ad.toInt())
                        })
                        if (link != null && (link.scheme == "https" || link.scheme == "http") && host.isNotBlank()) {
                            card.addView(Button(this@MainActivity).apply {
                                text = "ВІДКРИТИ САЙТ"; isAllCaps = false; setTextColor(gold)
                                setOnClickListener {
                                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, link)) }
                                        .onFailure { Toast.makeText(this@MainActivity, "Не вдалося відкрити сайт", Toast.LENGTH_SHORT).show() }
                                }
                            }, LinearLayout.LayoutParams(-1, dp(44)))
                        }
                        results.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
                    }
                }
            }.start()
        }
        addText("AI-СТУДІЯ ТА БІБЛІОТЕКА", 14f, gold)
        action("🎨 СТВОРИТИ / РЕДАГУВАТИ ЗОБРАЖЕННЯ") { showImages() }
        action("🗂 МОЯ МЕДІАБІБЛІОТЕКА") { showImages() }
        addText("Дорослий пошук — лише після підтвердження 18+ і лише для законного публічного контенту. Інтимні зображення реальних людей без їхньої згоди та сексуальний контент із неповнолітніми не підтримуються. Генерація художньої оголеності дорослих залежить від правил підключеного провайдера.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showImages() {
        base("AI PHOTO STUDIO")
        addText("Створення зображень та AI-обробка фото з галереї.",16f,gold)
        val prompt=field("Опишіть, що потрібно змінити або створити…")
        val preview=ImageView(this).apply { adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(panel) }
        content.addView(preview,LinearLayout.LayoutParams(-1,dp(240)))
        selectedImageUri?.let { uri -> try{contentResolver.openInputStream(uri)?.use{preview.setImageBitmap(BitmapFactory.decodeStream(it))}}catch(_:Exception){} }
        generatedImageBitmap?.let { preview.setImageBitmap(it) }
        action("＋ Додати фото з галереї") { openPicker("image/*",105) }
        addText("ШВИДКІ СТИЛІ",14f,gold)
        action("Портрет / фотореалізм") {
            prompt.setText("Створи якісний фотореалістичний портрет на основі мого фото. Збережи впізнаваність обличчя, природні пропорції та вік; м'яке студійне світло, деталізована шкіра.")
        }
        action("Fashion / editorial") {
            prompt.setText("Перетвори фото на професійну fashion-editorial зйомку: стильний одяг, елегантна поза, студійне освітлення, високоякісна журнальна естетика. Збережи особу та вік.")
        }
        action("Boudoir / білизна (не відверто)") {
            prompt.setText("Створи елегантний boudoir-fashion образ у закритій стильній білизні або халаті, без оголення та інтимних деталей. Збережи особу, вік і природні пропорції; м'яке художнє світло.")
        }
        action("Художній портрет") {
            prompt.setText("Перетвори фото на витончений художній портрет у стилі класичного живопису. Збережи впізнаваність обличчя, вік і природні пропорції.")
        }

        val imageStatus = TextView(this).apply {
            setTextColor(gold); textSize = 13f; setPadding(dp(6),dp(8),dp(6),dp(8))
            text = if (selectedImageUri != null) "Фото вибрано. Опишіть потрібні зміни та натисніть «Обробити фото»."
                   else "Введіть опис і натисніть «Створити зображення»."
        }
        content.addView(imageStatus)

        val generate = Button(this).apply {
            text = if (selectedImageUri != null) "✨ Обробити фото" else "✨ Створити зображення"
            setTextColor(gold); isAllCaps = false
        }
        content.addView(generate, LinearLayout.LayoutParams(-1, dp(54)))

        val save = Button(this).apply {
            text = "⬇ Зберегти результат у галерею"
            setTextColor(gold); isAllCaps = false
            isEnabled = generatedImageBitmap != null
        }
        content.addView(save, LinearLayout.LayoutParams(-1, dp(54)))
        save.setOnClickListener {
            val bitmap = generatedImageBitmap
            if (bitmap == null) {
                imageStatus.text = "Спочатку створіть або обробіть зображення."
                return@setOnClickListener
            }
            try {
                val filename = "PRIME_AI_${System.currentTimeMillis()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PRIME AI")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val imageUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("Не вдалося створити файл у галереї")
                contentResolver.openOutputStream(imageUri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw IOException("Не вдалося записати зображення")
                } ?: throw IOException("Не вдалося відкрити файл для запису")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                    contentResolver.update(imageUri, ready, null, null)
                }
                imageStatus.text = "Готово! Фото збережено в Галерея → Pictures/PRIME AI."
                Toast.makeText(this, "Зображення збережено в галерею", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                imageStatus.text = "Не вдалося зберегти фото: ${e.localizedMessage}"
            }
        }

        generate.setOnClickListener {
            val description = prompt.text.toString().trim()
            if (description.isBlank()) {
                imageStatus.text = "Спочатку опишіть, що потрібно створити або змінити."
                return@setOnClickListener
            }
            if (busy) return@setOnClickListener
            busy = true
            generate.isEnabled = false
            save.isEnabled = false
            imageStatus.text = if (selectedImageUri != null) "Обробляю вибране фото… Це може зайняти до хвилини."
                               else "Створюю зображення… Це може зайняти до хвилини."
            val parts = JSONArray().put(JSONObject().put("text", description))
            val uri = selectedImageUri
            if (uri != null) {
                try {
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.size <= 8 * 1024 * 1024) {
                        val mime = contentResolver.getType(uri) ?: "image/jpeg"
                        parts.put(JSONObject().put("inlineData", JSONObject().put("mimeType", mime).put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))))
                    } else if (bytes != null) {
                        imageStatus.text = "Фото завелике. Виберіть зображення до 8 МБ."
                        busy = false; generate.isEnabled = true; return@setOnClickListener
                    } else {
                        imageStatus.text = "Не вдалося прочитати фото з галереї."
                        busy = false; generate.isEnabled = true; return@setOnClickListener
                    }
                } catch (_: Exception) {
                    imageStatus.text = "Не вдалося прочитати фото з галереї."
                    busy = false; generate.isEnabled = true; return@setOnClickListener
                }
            }
            val body = JSONObject()
                .put("prompt", description)
                .put("contents", JSONArray().put(JSONObject().put("role","user").put("parts",parts)))
            val request = Request.Builder()
                .url("https://udwbrzpezggyhtapihvq.supabase.co/functions/v1/prime-ai-image")
                .header("Content-Type","application/json")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(request).enqueue(object: Callback {
                override fun onFailure(call: Call, e: IOException) {
                    runOnUiThread {
                        busy = false; generate.isEnabled = true
                        imageStatus.text = "Помилка з'єднання: ${e.localizedMessage}"
                    }
                }
                override fun onResponse(call: Call, response: Response) {
                    val code = response.code
                    val raw = response.use { it.body?.string().orEmpty() }
                    runOnUiThread {
                        busy = false; generate.isEnabled = true
                        try {
                            val json = JSONObject(raw)
                            if (code !in 200..299) {
                                imageStatus.text = "Помилка генерації ($code): " + json.optJSONObject("error")?.optString("message","Невідома помилка")
                            } else {
                                val encoded = json.optString("imageBase64")
                                if (encoded.isBlank()) {
                                    imageStatus.text = json.optString("text","Модель не повернула зображення.")
                                    return@runOnUiThread
                                }
                                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                                val bitmap = BitmapFactory.decodeByteArray(bytes,0,bytes.size)
                                if (bitmap == null) imageStatus.text = "Не вдалося відобразити зображення."
                                else {
                                    generatedImageBitmap = bitmap
                                    preview.setImageBitmap(bitmap)
                                    selectedImageUri = null
                                    save.isEnabled = true
                                    imageStatus.text = "Готово! Перегляньте результат і натисніть «Зберегти результат у галерею»."
                                }
                            }
                        } catch (e: Exception) {
                            imageStatus.text = "Помилка відповіді сервера: ${e.localizedMessage}"
                        }
                    }
                }
            })
        }
        addText("Оригінал не змінюється. Після обробки можна переглянути результат і окремо зберегти його в галерею телефона.",12f,0xffc9c1ad.toInt())
    }

    private fun showPlugins() {
        base("Каталог плагінів")
        addText("Додавайте модулі до локального списку PRIME AI. Для інтеграцій із приватними сервісами потрібна окрема авторизація.",13f)
        val catalog=listOf(
            Triple("chat","AI Chat","Чат із підключеним API"),
            Triple("osint","OSINT Web","Пошук у відкритих вебджерелах"),
            Triple("photo","AI Photo Studio","Генерація та редагування • потрібен Image API"),
            Triple("telegram","Telegram Connector","Приватні акаунти через офіційну авторизацію • ще не підключено"),
            Triple("files","File Analyzer","Аналіз вибраних файлів • функція обмежена"),
            Triple("voice","Voice Assistant","Голосовий модуль • ще не підключено")
        )
        val installed=try{JSONArray(prefs.getString("plugins_installed","[]")?:"[]")}catch(_:Exception){JSONArray()}
        addText("ДОДАНІ ПЛАГІНИ: ${installed.length()}",16f,gold)
        for(i in 0 until installed.length()){
            val id=installed.optString(i);val item=catalog.firstOrNull{it.first==id}?:continue
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            row.addView(TextView(this).apply{text=item.second+"\nДодано";setTextColor(Color.WHITE)},LinearLayout.LayoutParams(0,-2,1f))
            row.addView(Button(this).apply{text="Видалити";setOnClickListener{
                val next=JSONArray();for(j in 0 until installed.length())if(installed.optString(j)!=id)next.put(installed.optString(j))
                prefs.edit().putString("plugins_installed",next.toString()).apply();showPlugins()
            }})
            content.addView(row)
        }
        addText("КАТАЛОГ МОДУЛІВ",16f,gold)
        catalog.forEach{item->
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,dp(6),0,dp(6))}
            row.addView(TextView(this).apply{text=item.second+"\n"+item.third;textSize=13f;setTextColor(Color.WHITE)},LinearLayout.LayoutParams(0,-2,1f))
            val added=(0 until installed.length()).any{installed.optString(it)==item.first}
            row.addView(Button(this).apply{text=if(added)"Додано" else "＋ Додати";isEnabled=!added;setOnClickListener{
                val next=try{JSONArray(prefs.getString("plugins_installed","[]")?:"[]")}catch(_:Exception){JSONArray()}
                next.put(item.first);prefs.edit().putString("plugins_installed",next.toString()).apply();showPlugins()
            }})
            content.addView(row)
            content.addView(View(this).apply{setBackgroundColor(0xff403a2d.toInt())},LinearLayout.LayoutParams(-1,dp(1)))
        }
        addText("Увага: кнопка додає запис модуля до списку, але не завантажує сторонній виконуваний код. Підключення Telegram та приватних джерел потребує серверної частини, якої поки немає.",12f,0xffc9c1ad.toInt())
    }
    private fun showTrustedSources() {
        base("Довірені джерела та сховища")
        val store = TrustedAccessStore(this)
        addText("ПРОФІЛІ ДОСТУПУ", 17f, gold)
        addText("Створи профіль для власного хмарного сховища, NAS або імпортованого джерела. Профіль зберігається локально в зашифрованому вигляді через Android Keystore.", 13f)
        addText("Це менеджер дозволів, а не обхід входу: підключення до Google Drive, OneDrive, Dropbox, NAS та інших сервісів потребуватиме їхньої офіційної авторизації. Самі конектори ще не підключені.", 12f, 0xffc9c1ad.toInt())

        val sourceName = field("Назва джерела, наприклад Мій Drive або NAS").apply {
            setSingleLine(true)
        }
        val folderField = field("Дозволені папки (кожна з нового рядка)").apply {
            minLines = 2
            maxLines = 4
            layoutParams = LinearLayout.LayoutParams(-1, dp(100)).apply { bottomMargin = dp(8) }
        }
        addText("ДОЗВОЛЕНІ ДІЇ", 16f, gold)
        val readFiles = CheckBox(this).apply { text = "Переглядати та читати файли"; setTextColor(Color.WHITE); isChecked = true }
        val searchFiles = CheckBox(this).apply { text = "Шукати вміст та метадані"; setTextColor(Color.WHITE); isChecked = true }
        val importFiles = CheckBox(this).apply { text = "Імпортувати копії на телефон"; setTextColor(Color.WHITE); isChecked = false }
        content.addView(readFiles)
        content.addView(searchFiles)
        content.addView(importFiles)
        val trustedSwitch = Switch(this).apply {
            text = "Довірений сеанс: не питати повторно для звичайного читання/пошуку в межах дозволів"
            setTextColor(Color.WHITE)
            isChecked = true
        }
        content.addView(trustedSwitch, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        addText("СТРОК ДІЇ ПРОФІЛЮ", 16f, gold)
        val expiry = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("1 день", "7 днів", "30 днів"))
            setSelection(2)
        }
        content.addView(expiry, LinearLayout.LayoutParams(-1, dp(52)))
        action("＋ Зберегти профіль дозволів") {
            val name = sourceName.text.toString().trim()
            if (name.isBlank()) {
                Toast.makeText(this, "Вкажіть назву джерела", Toast.LENGTH_SHORT).show()
                return@action
            }
            val scopes = buildList {
                if (readFiles.isChecked) add("read")
                if (searchFiles.isChecked) add("search")
                if (importFiles.isChecked) add("import")
            }
            if (scopes.isEmpty()) {
                Toast.makeText(this, "Оберіть хоча б одну дозволену дію", Toast.LENGTH_SHORT).show()
                return@action
            }
            val folders = folderField.text.toString().lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val duration = when (expiry.selectedItemPosition) {
                0 -> 24L * 60L * 60L * 1000L
                1 -> 7L * 24L * 60L * 60L * 1000L
                else -> 30L * 24L * 60L * 60L * 1000L
            }
            val grant = TrustedSourceGrant(
                id = java.util.UUID.randomUUID().toString(),
                name = name,
                scopes = scopes,
                folders = folders,
                trusted = trustedSwitch.isChecked,
                expiresAt = System.currentTimeMillis() + duration
            )
            try {
                store.save(grant)
                Toast.makeText(this, "Профіль дозволів збережено на телефоні", Toast.LENGTH_LONG).show()
                showTrustedSources()
            } catch (e: Exception) {
                Toast.makeText(this, "Не вдалося зашифрувати профіль: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }

        addText("ЗБЕРЕЖЕНІ ПРОФІЛІ", 17f, gold)
        val grants = try { store.list() } catch (_: Exception) { emptyList() }
        if (grants.isEmpty()) {
            addText("Поки немає збережених профілів.", 13f, 0xffc9c1ad.toInt())
        }
        grants.forEach { grant ->
            val expired = grant.expiresAt <= System.currentTimeMillis()
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setBackgroundColor(panel)
            }
            card.addView(TextView(this).apply {
                text = grant.name
                textSize = 16f
                setTextColor(gold)
            })
            val date = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(grant.expiresAt))
            card.addView(TextView(this).apply {
                text = "Дозволи: ${grant.scopes.joinToString(", ")}\nПапки: ${grant.folders.joinToString(", ").ifBlank { "усі в межах підключеного джерела" }}\nДіє до: $date" +
                    if (expired) "\nСТРОК ДІЇ ЗАВЕРШИВСЯ" else "\nПрофіль дозволів збережено локально"
                textSize = 12f
                setTextColor(if (expired) 0xffff8a80.toInt() else Color.LTGRAY)
            })
            val controls = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val trust = Switch(this).apply {
                text = "Довірений сеанс"
                setTextColor(Color.WHITE)
                isChecked = grant.trusted && !expired
                isEnabled = !expired
                setOnCheckedChangeListener { _, checked ->
                    store.setTrusted(grant.id, checked)
                    Toast.makeText(this@MainActivity, if (checked) "Довірений сеанс увімкнено" else "Довірений сеанс призупинено", Toast.LENGTH_SHORT).show()
                }
            }
            controls.addView(trust, LinearLayout.LayoutParams(0, dp(52), 1f))
            controls.addView(Button(this).apply {
                text = "Відкликати"
                setTextColor(gold)
                setOnClickListener {
                    store.remove(grant.id)
                    showTrustedSources()
                }
            })
            card.addView(controls)
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
        }
        addText("Захист: профілі шифруються AES-GCM ключем Android Keystore. Паролі не зберігаються. Вимкнення довіри або відкликання профілю прибирає локальний дозвіл; провайдерські токени та OAuth-конектори будуть додані окремо.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showAccounts() {
        base("Підключені акаунти")
        addText("ПІДКЛЮЧЕННЯ СЕРВІСІВ",17f,gold)
        addText("Підключайте лише власні акаунти. PRIME AI показуватиме статус підключення та доступні дозволені джерела.",13f)
        addText("TELEGRAM • BOT API",16f,gold)
        addText("Створіть бота через офіційний @BotFather та вставте токен. Це підключить саме бота, а не особисті приватні чати.",13f)
        val botToken=field("Токен власного Telegram-бота",true).apply{setText(prefs.getString("telegram_bot_token","")?:"")}
        val botStatus=TextView(this).apply{setTextColor(Color.WHITE);textSize=13f;text=prefs.getString("telegram_bot_name","")?.takeIf{it.isNotBlank()}?.let{"Підключено: @$it"}?:"Не підключено"}
        content.addView(botStatus)
        action("Підключити / перевірити Telegram-бота") {
            val token=botToken.text.toString().trim()
            if(token.isBlank()){Toast.makeText(this,"Вставте токен бота",Toast.LENGTH_SHORT).show();return@action}
            val req=Request.Builder().url("https://api.telegram.org/bot$token/getMe").get().build()
            http.newCall(req).enqueue(object:Callback{
                override fun onFailure(call:Call,e:IOException){runOnUiThread{Toast.makeText(this@MainActivity,"Не вдалося перевірити Telegram: ${e.localizedMessage}",Toast.LENGTH_LONG).show()}}
                override fun onResponse(call:Call,response:Response){
                    val body=response.use{it.body?.string().orEmpty()}
                    try{
                        val json=JSONObject(body)
                        if(json.optBoolean("ok")){
                            val user=json.getJSONObject("result")
                            val username=user.optString("username")
                            prefs.edit().putString("telegram_bot_token",token).putString("telegram_bot_name",username).apply()
                            runOnUiThread{botStatus.text="Підключено: @$username";Toast.makeText(this@MainActivity,"Telegram-бот успішно підключено",Toast.LENGTH_LONG).show()}
                        }else runOnUiThread{Toast.makeText(this@MainActivity,"Telegram відхилив токен. Перевірте його у BotFather.",Toast.LENGTH_LONG).show()}
                    }catch(_:Exception){runOnUiThread{Toast.makeText(this@MainActivity,"Не вдалося прочитати відповідь Telegram API",Toast.LENGTH_LONG).show()}}
                }
            })
        }
        action("Відключити Telegram-бота") {
            prefs.edit().remove("telegram_bot_token").remove("telegram_bot_name").apply()
            botToken.setText("");botStatus.text="Не підключено"
        }
        action("Відкрити @BotFather") { try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/BotFather")))}catch(_:Exception){} }
        addText("ВАЖЛИВО: не надсилайте токен бота стороннім людям. Токен зберігається локально на цьому телефоні.",12f,0xffc9c1ad.toInt())
        addText("ІНШІ СОЦІАЛЬНІ МЕРЕЖІ",17f,gold)
        addText("Instagram / Facebook: потрібна Meta OAuth та налаштований застосунок Meta Developer. X: потрібен X Developer API. Discord: потрібен OAuth2-застосунок. Ці підключення ще не реалізовані в цій збірці — не показуємо їх як підключені.",13f)
        action("Meta for Developers") { try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://developers.facebook.com/")))}catch(_:Exception){} }
        action("X Developer Platform") { try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://developer.x.com/")))}catch(_:Exception){} }
        action("Discord Developer Portal") { try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://discord.com/developers/applications")))}catch(_:Exception){} }
        addText("Особистий Telegram-акаунт і приватні чати потребують окремої TDLib/Telegram API авторизації з підтвердженням входу. Bot API не надає доступу до історії приватних чатів користувача.",12f,0xffc9c1ad.toInt())
    }


    private fun showFirecrawl() {
        base("FIRECRAWL • WEB INTELLIGENCE")
        addText("Пошуковий агент для відкритих вебджерел. Працює через Firecrawl API; ключ зберігається локально у зашифрованому вигляді Android Keystore.", 13f, gold)
        val keyField = field("Firecrawl API key (fc-…)", true).apply {
            setSingleLine(true)
            setText(FirecrawlKeyStore(this@MainActivity).get())
        }
        action("ЗБЕРЕГТИ API KEY ЗАШИФРОВАНО") {
            val key = keyField.text.toString().trim()
            if (key.isBlank()) {
                FirecrawlKeyStore(this).clear()
                Toast.makeText(this, "Ключ очищено", Toast.LENGTH_SHORT).show()
            } else if (key.length < 12 || key.any { it.isWhitespace() }) {
                Toast.makeText(this, "Перевір формат ключа Firecrawl", Toast.LENGTH_LONG).show()
            } else {
                FirecrawlKeyStore(this).save(key)
                Toast.makeText(this, "Ключ зашифровано та збережено на пристрої", Toast.LENGTH_SHORT).show()
            }
        }
        val mode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Web Search • знайти сторінки", "Scrape • прочитати URL", "AI Agent • зібрати дані за завданням"))
        }
        content.addView(mode, LinearLayout.LayoutParams(-1, dp(52)))
        val query = field("Запит або URL сторінки…")
        val limit = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("10 результатів", "20 результатів", "50 результатів"))
        }
        content.addView(limit, LinearLayout.LayoutParams(-1, dp(48)))
        val output = TextView(this).apply {
            text = "Результати Firecrawl з'являться тут."
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(output, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        action("🔥 ЗАПУСТИТИ FIRECRAWL") {
            val input = query.text.toString().trim()
            if (input.isBlank()) {
                Toast.makeText(this, "Введіть запит або URL", Toast.LENGTH_SHORT).show()
                return@action
            }
            val apiKey = FirecrawlKeyStore(this).get()
            if (apiKey.isBlank()) {
                output.text = "Спочатку додайте власний Firecrawl API key. Ключ не вбудований у APK."
                return@action
            }
            val selectedMode = mode.selectedItemPosition
            val resultLimit = when (limit.selectedItemPosition) { 0 -> 10; 1 -> 20; else -> 50 }
            if (selectedMode == 1 && !(input.startsWith("https://") || input.startsWith("http://"))) {
                output.text = "Для Scrape введіть повний URL, що починається з https:// або http://"
                return@action
            }
            output.text = "Firecrawl виконує запит…"
            Thread {
                val result = try {
                    val client = ua.primeai.app.osint.FirecrawlOsintHelper(apiKey)
                    when (selectedMode) {
                        0 -> client.search(input, resultLimit)
                        1 -> client.scrape(input)
                        else -> client.agent(input)
                    }
                } catch (e: Exception) {
                    ua.primeai.app.osint.FirecrawlReport(emptyList(), "Помилка Firecrawl: ${e.message ?: "невідома помилка"}")
                }
                runOnUiThread {
                    val text = buildString {
                        append(result.message)
                        result.results.forEachIndexed { index, hit ->
                            append("\n\n${index + 1}. ${hit.title.ifBlank { hit.url }}")
                            if (hit.url.isNotBlank()) append("\n${hit.url}")
                            if (hit.description.isNotBlank()) append("\n${hit.description}")
                            if (hit.markdown.isNotBlank()) append("\n\n${hit.markdown.take(5000)}")
                        }
                        append("\n\nПеревіряйте першоджерела: збіг у вебі не підтверджує особу чи достовірність твердження.")
                    }
                    output.text = text.take(28000)
                }
            }.start()
        }
        addText("Поради: Search шукає публічні сторінки; Scrape читає конкретну доступну сторінку; AI Agent виконує багатокрокове завдання в межах публічного вебу. Повага до robots.txt, умов сайтів, авторських прав і лімітів обов'язкова. Не використовуйте для обходу входу, paywall або приватних профілів.", 12f, 0xffc9c1ad.toInt())
    }

    private fun showSettings() {
        base("Налаштування")
        addText("ПІДКЛЮЧЕННЯ AI",17f,gold)
        addText("ONLINE • мультипровайдерний AI через захищений сервер PRIME AI",14f,gold)
        addText("Провайдер для нових повідомлень",14f,gold)
        val providerIds = arrayOf("auto","openrouter","gemini","openai","groq","deepseek","mistral","xai","together","fireworks","cerebras","perplexity","novita","sambanova","anthropic")
        val providerNames = arrayOf("Автоматично • усі налаштовані","OpenRouter • каталог моделей","Google Gemini","OpenAI","Groq","DeepSeek","Mistral","xAI","Together AI","Fireworks AI","Cerebras","Perplexity","Novita AI","SambaNova","Anthropic")
        val providerSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, providerNames)
            val saved = prefs.getString("ai_provider", "auto") ?: "auto"
            setSelection(providerIds.indexOf(saved).coerceAtLeast(0))
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                    prefs.edit().putString("ai_provider", providerIds[position]).apply()
                }
            }
        }
        content.addView(providerSpinner, LinearLayout.LayoutParams(-1, dp(52)))
        addText("ID моделі (необов'язково). Для OpenRouter можна вказати, наприклад, openai/gpt-4.1-mini або anthropic/claude. Порожнє поле використовує модель за замовчуванням.",12f,0xffc9c1ad.toInt())
        val modelField = field("ID моделі, наприклад openrouter/auto").apply {
            setSingleLine(true)
            setText(prefs.getString("ai_model", "") ?: "")
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        action("Зберегти модель") {
            prefs.edit().putString("ai_model", modelField.text.toString().trim()).apply()
            Toast.makeText(this, "Налаштування AI збережено", Toast.LENGTH_SHORT).show()
        }
        addText("Провайдери працюють лише після додавання відповідних API-ключів у Supabase Secrets. Один ключ OpenRouter відкриває каталог моделей багатьох постачальників; окремі ключі дають прямі підключення.",12f,0xffc9c1ad.toInt())
        val openTopics = Switch(this).apply {
            text = "Широкий режим тем (18+)"
            textSize = 16f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("open_topics_mode", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("open_topics_mode", checked).apply()
            }
        }
        content.addView(openTopics, LinearLayout.LayoutParams(-1, dp(54)))
        addText("У широкому режимі застосунок не додає власних тематичних заборон: можна ставити запитання про дорослі теми, здоров'я, політику, OSINT, програмування та кібербезпеку. Відповіді все одно залежать від правил підключеної AI-моделі та чинного законодавства.",12f,0xffc9c1ad.toInt())
        val expertMode = Switch(this).apply {
            text = "Професійний режим EXPERT"
            textSize = 16f
            setTextColor(gold)
            isChecked = prefs.getBoolean("expert_mode", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("expert_mode", checked).apply()
            }
        }
        content.addView(expertMode, LinearLayout.LayoutParams(-1, dp(54)))
        addText("EXPERT MODE підвищує глибину аналізу, якість технічних пояснень, структурованість коду та доказовість OSINT-звітів. Не обходить правила моделей і не відкриває закриті дані.",12f,0xffc9c1ad.toInt())
        addText("API-ключі не вводяться в APK і не зберігаються на телефоні. Їх потрібно додати в Supabase → Edge Functions → Secrets. Доступні адаптери: Gemini, OpenAI, Groq, OpenRouter, DeepSeek, Mistral, xAI, Together, Fireworks, Cerebras, Perplexity, Novita, SambaNova та Anthropic.",12f,0xffc9c1ad.toInt())
        addText("Автоматичний режим послідовно використовує лише тих провайдерів, чиї ключі реально налаштовані. Резервне перемикання спрацьовує при технічній недоступності або лімітах; правила кожної моделі залишаються чинними.",12f,0xffc9c1ad.toInt())
        addText("OFFLINE",17f,gold)
        addText("Локальна модель ще не встановлена. Без інтернету чат AI поки не працює.",13f)
        addText("Версія PRIME AI 0.4.0 • Українська мова")
    }

    private fun showAgentHub() {
        base("AGENT HUB • УСІ АГЕНТИ PRIME AI")
        addText("Єдиний каталог агентів. Позначення статусу показує, що реально доступно зараз, а що потребує окремого сервера, провайдера або дозволеного підключення.", 13f, gold)
        PrimeAgentCatalog.all.forEach { agent ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(panel)
                    setStroke(dp(1), 0xff6d572d.toInt())
                    cornerRadius = dp(12).toFloat()
                }
            }
            card.addView(TextView(this).apply {
                text = agent.title
                textSize = 16f
                setTextColor(gold)
            })
            card.addView(TextView(this).apply {
                text = agent.description + "\n\nМожливості: " + agent.capability + "\nСтатус: " + agent.availability
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(0, dp(5), 0, dp(5))
            })
            val open = Button(this).apply {
                text = when (agent.id) {
                    "osint_pro" -> "ВІДКРИТИ PROFESSIONAL OSINT"
                    "web_research" -> "ВІДКРИТИ FIRECRAWL"
                    "sherlock" -> "ВІДКРИТИ SHERLOCK"
                    "maigret" -> "ВІДКРИТИ MAIGRET"
                    "telegram" -> "ВІДКРИТИ TELEGRAM OSINT"
                    "photo", "image_studio" -> "ВІДКРИТИ ФОТО ТА ГЕНЕРАЦІЮ"
                    "cyber_lab", "digital_engineering" -> "ВІДКРИТИ DIGITAL / CYBER LAB"
                    "data_analyst" -> "ВІДКРИТИ АНАЛІЗ"
                    "document_writer", "code_engineer", "orchestrator", "automation", "phone_email" -> "ВІДКРИТИ ЧАТ / OSINT"
                    else -> "ВІДКРИТИ"
                }
                setTextColor(gold)
                setOnClickListener {
                    when (agent.id) {
                        "osint_pro" -> showProfessionalOsint()
                        "web_research" -> showFirecrawl()
                        "sherlock" -> showSherlock()
                        "maigret" -> showMaigret()
                        "telegram" -> showTelegramOsint()
                        "photo", "image_studio" -> showImages()
                        "cyber_lab" -> showCyberLab()
                        "digital_engineering" -> showDigitalEngineeringLab()
                        "data_analyst" -> showAnalysis()
                        "phone_email" -> showOsint()
                        else -> showHome()
                    }
                }
            }
            card.addView(open)
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
    }

    private fun showProfessionalOsint() {
        base("PROFESSIONAL OSINT • ДОСЛІДЖЕННЯ")
        addText("Пошук виконується лише у відкритих вебджерелах. Введіть запит або ідентифікатор, а не пароль чи код доступу. Результати є зачіпками, а не підтвердженням особи.", 13f, gold)
        val category = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Загальний пошук", "Ім'я / назва", "Телефон", "Email", "Username", "Домен / сайт", "IP-адреса", "Адреса (надана)", "Фото / зображення", "Публічна організація"))
        }
        content.addView(category, LinearLayout.LayoutParams(-1, dp(50)))
        val query = field("Введіть запит для відкритого пошуку…")
        val useFirecrawl = CheckBox(this).apply {
            text = "Додати Firecrawl Search (потрібен власний API key)"
            setTextColor(Color.WHITE)
            isChecked = false
        }
        content.addView(useFirecrawl)
        val status = TextView(this).apply {
            text = "Очікує запиту."
            textSize = 13f
            setTextColor(gold)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(panel)
        }
        content.addView(status)
        var latestReport: ua.primeai.app.osint.OsintSearchReport? = null
        val output = TextView(this).apply {
            text = "Звіт з'явиться тут. Зберігайте посилання на першоджерела та перевіряйте важливі твердження незалежно."
            textSize = 13f
            setTextColor(Color.WHITE)
            setTextIsSelectable(true)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel)
        }
        content.addView(output, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        action("ЗБЕРЕГТИ ЗВІТ У ЗАШИФРОВАНУ СПРАВУ") {
            val report = latestReport
            if (report == null) {
                Toast.makeText(this, "Спочатку виконайте пошук", Toast.LENGTH_SHORT).show()
            } else {
                val id = OsintCaseStore(this).save(report)
                Toast.makeText(this, "Збережено локально • ${id.take(8)}", Toast.LENGTH_LONG).show()
            }
        }
        action("МОЇ ЗБЕРЕЖЕНІ OSINT-СПРАВИ") {
            val cases = OsintCaseStore(this).list()
            output.text = if (cases.isEmpty()) "Збережених справ поки немає." else buildString {
                append("ЗАШИФРОВАНІ ЛОКАЛЬНІ СПРАВИ: ${cases.size}\n\n")
                cases.forEachIndexed { index, item ->
                    append(index + 1).append(". ").append(item.optString("query")).append("\n")
                    append("ID: ").append(item.optString("id")).append("\n")
                    append("Посилань: ").append(item.optJSONArray("results")?.length() ?: 0).append("\n\n")
                }
                append("Справи зберігаються на цьому пристрої в зашифрованому вигляді.")
            }
        }
        action("ВІДКРИТИ ОСТАННЮ ЗБЕРЕЖЕНУ СПРАВУ") {
            val item = OsintCaseStore(this).list().lastOrNull()
            val results = item?.optJSONArray("results")
            output.text = if (item == null) "Збережених справ поки немає." else buildString {
                append("СПРАВА: ").append(item.optString("query")).append("\n")
                append("ЗБЕРЕЖЕНО: ").append(item.optLong("savedAt")).append("\n\n")
                if (results != null) for (index in 0 until results.length()) {
                    val hit = results.optJSONObject(index) ?: continue
                    append(index + 1).append(". ").append(hit.optString("title")).append("\n")
                    append(hit.optString("url")).append("\n")
                    append(hit.optString("snippet")).append("\n")
                    append("Джерело: ").append(hit.optString("source")).append(" • НЕ ПЕРЕВІРЕНО\n\n")
                }
                append("Автоматичні результати є зачіпками, а не підтвердженням особи чи факту.")
            }
        }
        action("ПОДІЛИТИСЯ / ЕКСПОРТУВАТИ ЗВІТ") {
            val reportText = output.text?.toString().orEmpty()
            if (reportText.isBlank()) {
                Toast.makeText(this, "Немає звіту для експорту", Toast.LENGTH_SHORT).show()
            } else {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "PRIME AI • OSINT report")
                    putExtra(Intent.EXTRA_TEXT, reportText)
                }
                startActivity(Intent.createChooser(send, "Експортувати OSINT-звіт"))
            }
        }
        action("ПОЧАТИ ПРОФЕСІЙНИЙ ПОШУК") {
            val type = category.selectedItem.toString()
            if (type == "Фото / зображення") {
                showPhotoReverse()
                return@action
            }
            val raw = query.text.toString().trim()
            if (raw.length < 2) {
                Toast.makeText(this, "Введіть щонайменше 2 символи", Toast.LENGTH_SHORT).show()
                return@action
            }
            val searchQuery = when (type) {
                "Телефон" -> "\"$raw\" OR $raw"
                "Email" -> "\"$raw\""
                "Username" -> "\"$raw\" profile"
                "Домен / сайт" -> "site:$raw OR \"$raw\""
                "IP-адреса" -> "\"$raw\" IP address OR ASN OR RDAP"
                "Адреса (надана)" -> "\"$raw\" (офіційний сайт OR реєстр OR карта)"
                "Ім'я / назва" -> "\"$raw\""
                "Публічна організація" -> "\"$raw\""
                else -> raw
            }
            val includeFirecrawl = useFirecrawl.isChecked
            status.text = "Пошук у DuckDuckGo, Bing та Yahoo…"
            output.text = "Збираю результати та діагностику джерел…"
            Thread {
                val webReport = try {
                    ua.primeai.app.osint.OpenWebSearchHelper().search(searchQuery, 30)
                } catch (e: Exception) {
                    ua.primeai.app.osint.OsintSearchReport(searchQuery, emptyList(), listOf("Помилка вебпошуку: ${e.message.orEmpty()}"))
                }
                val extraResults = ArrayList<ua.primeai.app.osint.OsintResult>()
                val extraDiagnostics = ArrayList<String>()
                try {
                    when (type) {
                        "Ім'я / назва" -> {
                            ua.primeai.app.osint.NameSearchHelper().search(raw).forEach { extraResults.addAll(it.results); extraDiagnostics.addAll(it.diagnostics) }
                        }
                        "Username" -> {
                            val r = ua.primeai.app.osint.UsernameOsintHelper().search(raw)
                            extraResults.addAll(r.results); extraDiagnostics.addAll(r.diagnostics)
                        }
                        "Телефон" -> {
                            val p = ua.primeai.app.osint.PhoneOsintHelper().analyze(raw)
                            extraDiagnostics.add("PHONE • E.164: ${p.normalizedE164 ?: "не визначено"} • Регіон: ${p.region ?: "невідомий"} • Можливий: ${p.possible} • Валідний за планом: ${p.validByNumberingPlan}")
                            extraDiagnostics.addAll(p.notes)
                        }
                        "Email" -> {
                            val e = ua.primeai.app.osint.EmailOsintHelper().analyze(raw)
                            extraDiagnostics.add("EMAIL • Формат: ${if (e.syntaxValid) "коректний" else "некоректний"} • Домен: ${e.domain ?: "не визначено"}")
                            extraDiagnostics.add("MX: ${if (e.mxHosts.isEmpty()) "не знайдено" else e.mxHosts.joinToString(", ")}")
                            extraDiagnostics.addAll(e.notes)
                        }
                        "Домен / сайт" -> {
                            val r = ua.primeai.app.osint.OpenDataOsintHelper().lookupDomain(raw)
                            extraResults.addAll(r.results); extraDiagnostics.addAll(r.diagnostics)
                        }
                        "IP-адреса" -> {
                            extraDiagnostics.add("IP OSINT: використовуйте також X-OSINT → IP INTELLIGENCE для RDAP, ASN та приблизної мережевої геолокації. IP-геолокація не визначає точну адресу людини.")
                        }
                        "Адреса (надана)" -> {
                            extraDiagnostics.add("ADDRESS CHECK: перевіряйте лише адресу, яку ви надали або маєте право перевіряти. Збіги з відкритих джерел не підтверджують проживання конкретної людини; приватні адреси не виводяться.")
                        }
                        "Публічна організація", "Загальний пошук" -> {
                            val r = ua.primeai.app.osint.OpenDataOsintHelper().searchPublicMentions(searchQuery, 25)
                            extraResults.addAll(r.results); extraDiagnostics.addAll(r.diagnostics)
                        }
                    }
                } catch (e: Exception) {
                    extraDiagnostics.add("Спеціалізований модуль: ${e.message.orEmpty()}")
                }
                var report = ua.primeai.app.osint.OsintSearchReport(
                    searchQuery,
                    (webReport.results + extraResults).distinctBy { it.url.substringBefore("#").trimEnd('/').lowercase() }.take(50),
                    (webReport.diagnostics + extraDiagnostics).distinct(),
                    webReport.searchedAtEpochMs
                )
                var firecrawlText = ""
                if (includeFirecrawl) {
                    val key = FirecrawlKeyStore(this).get()
                    if (key.isBlank()) {
                        firecrawlText = "\n\nFIRECRAWL: ключ не налаштовано — пропущено."
                    } else {
                        try {
                            val fc = ua.primeai.app.osint.FirecrawlOsintHelper(key).search(searchQuery, 20)
                            val firecrawlHits = fc.results.map { hit ->
                                ua.primeai.app.osint.OsintResult(
                                    hit.title.ifBlank { hit.url }, hit.url, hit.description,
                                    "Firecrawl", "web", ua.primeai.app.osint.OsintResult.Confidence.UNVERIFIED
                                )
                            }
                            report = report.copy(
                                results = (report.results + firecrawlHits)
                                    .distinctBy { it.url.substringBefore("#").trimEnd('/').lowercase() }.take(60),
                                diagnostics = (report.diagnostics + "Firecrawl: ${fc.message}").distinct()
                            )
                            firecrawlText = "\n\n=== FIRECRAWL ===\n${fc.message}"
                        } catch (e: Exception) {
                            firecrawlText = "\n\nFIRECRAWL: помилка — ${e.message.orEmpty()}"
                        }
                    }
                }
                val assessment = ua.primeai.app.osint.OsintEvidenceAnalyzer.assess(report.results)
                val rendered = buildString {
                    append("ЗАПИТ: ").append(searchQuery).append("\n")
                    append("ЧАС: ").append(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(report.searchedAtEpochMs)))
                    append("\nЗНАЙДЕНО: ").append(report.results.size).append("\n\n")
                    append("ОЦІНКА ДЖЕРЕЛ: ").append(assessment.label).append("\n")
                    append("Унікальних доменів: ").append(assessment.distinctDomains)
                    append(" • Пошукових систем: ").append(assessment.distinctSearchEngines).append("\n")
                    append(assessment.limitations).append("\n\n")
                    report.results.forEachIndexed { index, hit ->
                        append(index + 1).append(". ").append(hit.title).append("\n")
                        append(hit.url).append("\n")
                        if (hit.snippet.isNotBlank()) append(hit.snippet).append("\n")
                        append("Джерело пошуку: ").append(hit.source).append(" • Статус: НЕ ПЕРЕВІРЕНО\n\n")
                    }
                    append("ДІАГНОСТИКА:\n").append(report.diagnostics.joinToString("\n"))
                    append(firecrawlText)
                    append("\n\nОЦІНКА: результати автоматичного пошуку не підтверджують особу, власника номера чи правдивість твердження. Перевірте першоджерела та шукайте незалежне підтвердження.")
                }
                runOnUiThread {
                    latestReport = report
                    status.text = "Пошук завершено • ${report.results.size} результатів"
                    output.text = rendered.take(28000)
                }
            }.start()
        }
        addText("МОДУЛІ: телефон • email • ім’я • username • домен • IP • надана адреса • фото. Для фото відкривається окремий модуль зворотного пошуку; він перевіряє публічні копії та не ідентифікує людину за обличчям. Адреси перевіряються лише як введені користувачем адреси з відкритими офіційними джерелами. Потрібні власні дані або законна згода. Не підтримуються обхід авторизації, закриті профілі, приватні чати, приховані абонентські дані та витоки.", 12f, 0xffc9c1ad.toInt())
    }

}
