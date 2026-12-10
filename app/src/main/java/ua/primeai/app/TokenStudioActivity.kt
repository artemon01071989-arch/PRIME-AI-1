package ua.primeai.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.InputType
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.util.Base64

class TokenStudioActivity : Activity() {
    private val gold = 0xffe9b949.toInt()
    private val bg = 0xff101010.toInt()
    private val panel = 0xff202020.toInt()
    private val prefs by lazy { getSharedPreferences("prime_token_studio", MODE_PRIVATE) }
    private lateinit var list: LinearLayout

    data class Provider(val name: String, val note: String, val url: String)

    private val providers = listOf(
        Provider("Meta / Facebook / Instagram", "Meta app + OAuth permissions; Instagram access depends on account type and approved scopes.", "https://developers.facebook.com/apps/"),
        Provider("Telegram", "Bot token: @BotFather. Personal-account API ID / API Hash: my.telegram.org. These are different credentials.", "https://my.telegram.org/"),
        Provider("TikTok", "Create an app and request the required Login Kit / Display API scopes.", "https://developers.tiktok.com/"),
        Provider("X", "Developer project and app; API access and scopes depend on the plan.", "https://developer.x.com/en/portal/dashboard"),
        Provider("Google / YouTube", "Use Google Cloud OAuth consent and APIs; never treat an API key as a user access token.", "https://console.cloud.google.com/apis/credentials"),
        Provider("LinkedIn", "Create a developer app and request the product permissions you need.", "https://www.linkedin.com/developers/apps"),
        Provider("Discord", "Create an application and configure OAuth2 scopes and redirect URI.", "https://discord.com/developers/applications"),
        Provider("Reddit", "Register an application and use OAuth with its permitted scopes.", "https://www.reddit.com/prefs/apps"),
        Provider("GitHub", "Create a fine-grained personal access token or OAuth app with minimum scopes.", "https://github.com/settings/tokens")
    )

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
        header.addView(TextView(this).apply {
            text = "‹"
            textSize = 34f
            setTextColor(gold)
            setPadding(dp(8), 0, dp(18), 0)
            setOnClickListener { finish() }
        })
        header.addView(TextView(this).apply { text = "PRIME TOKEN STUDIO"; textSize = 20f; setTextColor(gold) })
        root.addView(header)
        root.addView(TextView(this).apply {
            text = "Керування власними ключами та офіційними OAuth-підключеннями. PRIME AI не підробляє токени платформ: кожен соціальний сервіс видає їх після реєстрації застосунку та авторизації."
            textSize = 13f
            setTextColor(0xffd0c8b8.toInt())
            setPadding(dp(4), dp(8), dp(4), dp(12))
        })
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        section("ВЛАСНИЙ КЛЮЧ PRIME AI")
        addButton("ЗГЕНЕРУВАТИ ЛОКАЛЬНИЙ API-КЛЮЧ") { generateLocalKey() }
        addButton("ДОДАТИ ОФІЦІЙНИЙ ТОКЕН") { chooseProviderForToken() }
        section("ПЛАТФОРМИ ТА ОФІЦІЙНІ КАБІНЕТИ")
        providers.forEach { p ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setBackgroundColor(panel)
            }
            card.addView(TextView(this).apply { text = p.name; textSize = 16f; setTextColor(gold) })
            card.addView(TextView(this).apply { text = p.note; textSize = 12f; setTextColor(0xffc6c0b4.toInt()); setPadding(0, dp(4), 0, dp(7)) })
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val open = Button(this).apply { text = "ОФІЦІЙНИЙ КАБІНЕТ"; setOnClickListener { openUrl(p.url) } }
            val add = Button(this).apply { text = "ДОДАТИ ТОКЕН"; setOnClickListener { tokenDialog(p.name) } }
            row.addView(open, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(add, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row)
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        section("ЗБЕРЕЖЕНІ ОБЛІКОВІ ДАНІ")
        renderSavedTokens()
        list.addView(TextView(this).apply {
            text = "Безпека: токени шифруються AES-GCM ключем Android Keystore на цьому пристрої. Не надсилай їх у чат і не додавай до GitHub. Для інтеграцій використовуй мінімальні дозволи та відкликай непотрібні токени в кабінеті платформи."
            textSize = 12f
            setTextColor(0xffb5b0a5.toInt())
            setPadding(dp(10), dp(12), dp(10), dp(18))
        })
    }

    private fun section(label: String) {
        list.addView(TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(gold)
            setPadding(dp(4), dp(12), dp(4), dp(7))
        })
    }

    private fun addButton(label: String, action: () -> Unit) {
        list.addView(Button(this).apply {
            text = label
            setTextColor(gold)
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
    }

    private fun generateLocalKey() {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val key = "prime_live_" + Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        AlertDialog.Builder(this)
            .setTitle("Новий локальний ключ PRIME AI")
            .setMessage(key + "\n\nЦей ключ створений для власних інтеграцій PRIME AI. Він НЕ є токеном Instagram, Facebook, Telegram чи іншої платформи.")
            .setPositiveButton("КОПІЮВАТИ") { _, _ ->
                val clip = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clip.setPrimaryClip(android.content.ClipData.newPlainText("PRIME AI local API key", key))
                Toast.makeText(this, "Ключ скопійовано", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("ЗБЕРЕГТИ") { _, _ ->
                saveToken("PRIME AI (локальний ключ)", key)
                Toast.makeText(this, "Збережено в зашифрованому сховищі", Toast.LENGTH_SHORT).show()
                render()
            }
            .setNegativeButton("Закрити", null).show()
    }

    private fun chooseProviderForToken() {
        val names = providers.map { it.name }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Для якої платформи токен?")
            .setItems(names) { _, which -> tokenDialog(names[which]) }.show()
    }

    private fun tokenDialog(provider: String) {
        val input = EditText(this).apply {
            hint = "Встав офіційний токен"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.WHITE)
        }
        AlertDialog.Builder(this).setTitle("Додати токен: $provider")
            .setMessage("Встав сюди токен, отриманий у власному офіційному кабінеті. Не вставляй пароль від акаунта.")
            .setView(input)
            .setNegativeButton("Скасувати", null)
            .setPositiveButton("ЗАШИФРУВАТИ ТА ЗБЕРЕГТИ") { _, _ ->
                val value = input.text.toString().trim()
                if (value.length < 8) {
                    Toast.makeText(this, "Токен занадто короткий", Toast.LENGTH_LONG).show()
                } else {
                    saveToken(provider, value)
                    Toast.makeText(this, "Токен збережено зашифрованим на пристрої", Toast.LENGTH_LONG).show()
                    render()
                }
            }.show()
    }

    private fun saveToken(provider: String, value: String) {
        val all = readStored()
        val encrypted = encrypt(value)
        all.put(JSONObject().put("provider", provider).put("iv", encrypted.first).put("data", encrypted.second))
        prefs.edit().putString("tokens", all.toString()).apply()
    }

    private fun renderSavedTokens() {
        val all = readStored()
        if (all.length() == 0) {
            list.addView(TextView(this).apply { text = "Збережених токенів поки немає."; setTextColor(0xffb5b0a5.toInt()) })
            return
        }
        for (i in 0 until all.length()) {
            val item = all.optJSONObject(i) ?: continue
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(5), dp(8), dp(5)) }
            row.addView(TextView(this).apply { text = item.optString("provider"); setTextColor(Color.WHITE) }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Button(this).apply {
                text = "ВИДАЛИТИ"
                setOnClickListener {
                    val updated = JSONArray()
                    for (j in 0 until all.length()) if (j != i) updated.put(all.getJSONObject(j))
                    prefs.edit().putString("tokens", updated.toString()).apply()
                    render()
                }
            })
            list.addView(row)
        }
    }

    private fun readStored() = runCatching { JSONArray(prefs.getString("tokens", "[]")) }.getOrDefault(JSONArray())

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey("prime_token_studio_aes", null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("prime_token_studio_aes",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun encrypt(value: String): Pair<String, String> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val data = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) to Base64.encodeToString(data, Base64.NO_WRAP)
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
