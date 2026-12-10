package ua.primeai.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import ua.primeai.app.osint.OsintSearchReport
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** User-triggered encrypted local vault for OSINT case notes and source links. */
class OsintCaseStore(context: Context) {
    private val prefs = context.getSharedPreferences("prime_osint_vault", Context.MODE_PRIVATE)
    private val alias = "prime_ai_osint_vault_aes"

    @Synchronized
    fun save(report: OsintSearchReport): String {
        val all = readArray()
        val id = UUID.randomUUID().toString()
        val item = JSONObject()
            .put("id", id)
            .put("query", report.query)
            .put("savedAt", System.currentTimeMillis())
            .put("searchedAt", report.searchedAtEpochMs)
            .put("diagnostics", JSONArray(report.diagnostics))
        val results = JSONArray()
        report.results.forEach { hit ->
            results.put(JSONObject()
                .put("title", hit.title)
                .put("url", hit.url)
                .put("snippet", hit.snippet)
                .put("source", hit.source)
                .put("category", hit.category)
                .put("confidence", hit.confidence.name)
                .put("fetchedAt", hit.fetchedAtEpochMs))
        }
        item.put("results", results)
        all.put(item)
        writeEncrypted(all.toString())
        return id
    }

    @Synchronized
    fun list(): List<JSONObject> {
        val array = readArray()
        return (0 until array.length()).mapNotNull { index -> array.optJSONObject(index) }
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
        runCatching {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            store.deleteEntry(alias)
        }
    }

    private fun readArray(): JSONArray = runCatching {
        val iv = prefs.getString("iv", null) ?: return JSONArray()
        val encrypted = prefs.getString("data", null) ?: return JSONArray()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        JSONArray(String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), Charsets.UTF_8))
    }.getOrDefault(JSONArray())

    private fun writeEncrypted(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
