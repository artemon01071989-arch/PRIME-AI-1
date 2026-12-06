package ua.primeai.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private val gold = Color.rgb(233,185,73)
    private val bg = Color.rgb(15,15,15)
    private val prefs by lazy { getSharedPreferences("prime_ai", MODE_PRIVATE) }
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun base(title: String) {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(20,18,20,18) }
        val header = TextView(this).apply { text = "◆ PRIME AI"; textSize = 24f; setTextColor(gold); gravity = Gravity.CENTER; setPadding(8,14,8,18) }
        root.addView(header)
        val scroller = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(4,8,4,24) }
        scroller.addView(content)
        root.addView(scroller, LinearLayout.LayoutParams(-1,0,1f))
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        listOf("Чат" to ::showHome, "Фото" to ::showImages, "Плагіни" to ::showPlugins, "Налаштування" to ::showSettings).forEach { (label, action) ->
            nav.addView(Button(this).apply { text=label; setTextColor(gold); setOnClickListener { action() } }, LinearLayout.LayoutParams(0,-2,1f))
        }
        root.addView(nav)
        setContentView(root)
        addText(title, 21f, gold)
    }

    private fun addText(value:String, size:Float=16f, color:Int=Color.WHITE) {
        content.addView(TextView(this).apply { text=value; textSize=size; setTextColor(color); setPadding(8,10,8,10) })
    }
    private fun field(hint:String, secret:Boolean=false): EditText = EditText(this).apply {
        this.hint=hint; setTextColor(Color.WHITE); setHintTextColor(0xff999999.toInt())
        if(secret) inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        content.addView(this)
    }
    private fun action(label:String, fn:()->Unit) {
        content.addView(Button(this).apply { text=label; setTextColor(gold); setOnClickListener { fn() } })
    }

    private fun showHome() {
        base("Ваш AI-помічник")
        addText("Український AI-помічник у чорно-золотому стилі.",17f)
        addText("ONLINE: підключення до сумісного AI API. OFFLINE: локальна модель, яку потрібно окремо завантажити.")
        val prompt=field("Напишіть повідомлення…")
        action("Надіслати") {
            val q=prompt.text.toString().trim()
            if(q.isEmpty()) Toast.makeText(this,"Введіть повідомлення",Toast.LENGTH_SHORT).show()
            else {
                addText("Ви: $q")
                addText("Для відповіді ONLINE відкрийте Налаштування та вкажіть API URL, модель і ключ. Локальна модель ще не підключена.")
                prompt.setText("")
            }
        }
    }
    private fun showImages() {
        base("Генерація та редагування фото")
        addText("Генерація зображень потребує підключеного сервера або сумісної локальної моделі.")
        val p=field("Опишіть зображення, яке хочете створити…")
        action("Зберегти запит") { prefs.edit().putString("last_image_prompt",p.text.toString()).apply(); Toast.makeText(this,"Запит збережено",Toast.LENGTH_SHORT).show() }
        addText("Стилі: фотореалізм • 3D • аніме • кіно • живопис • реклама")
    }
    private fun showPlugins() {
        base("Менеджер розширень")
        addText("Плагіни будуть підключатися лише через сумісний формат і з окремим підтвердженням дозволів.")
        listOf("Доступ до мережі","Доступ до файлів, вибраних користувачем","Доступ до камери/мікрофона").forEach { label ->
            val cb=CheckBox(this).apply { text=label; setTextColor(Color.WHITE); isChecked=false; isEnabled=false }
            content.addView(cb)
        }
        addText("Каталог плагінів та інсталяція модулів — наступний етап розробки.")
    }
    private fun showSettings() {
        base("Налаштування")
        addText("Параметри ONLINE API")
        val url=field("API URL (наприклад https://…/v1/chat/completions)").apply { setText(prefs.getString("url","") ?: "") }
        val model=field("Назва моделі").apply { setText(prefs.getString("model","") ?: "") }
        val key=field("API ключ",true).apply { setText(prefs.getString("key","") ?: "") }
        action("Зберегти налаштування") {
            prefs.edit().putString("url",url.text.toString().trim()).putString("model",model.text.toString().trim()).putString("key",key.text.toString()).apply()
            Toast.makeText(this,"Збережено на пристрої",Toast.LENGTH_SHORT).show()
        }
        addText("Безпека: не передавайте API ключі стороннім. Для повноцінної ONLINE-відповіді потрібна реалізація мережевого клієнта та серверного захисту ключа.")
        addText("Пристрій: Moto G55 5G. Розмір і швидкість OFFLINE-моделі залежать від її формату та пам’яті.")
    }
}
