package ua.primeai.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class TrustedSourceGrant(
    val id: String,
    val name: String,
    val scopes: List<String>,
    val folders: List<String>,
    val trusted: Boolean,
    val expiresAt: Long
)

/**
 * Encrypted local storage for user-approved source permission profiles.
 * This stores grants/metadata only; it does not authenticate to providers.
 */
class TrustedAccessStore(context: Context) {
    private val prefs = context.getSharedPreferences("prime_trusted_access", Context.MODE_PRIVATE)
    private val keyAlias = "prime_ai_trusted_access_v1"
    private val keyStoreType = "AndroidKeyStore"

    @Synchronized
    fun list(): List<TrustedSourceGrant> {
        val encrypted = prefs.getString("grants", null) ?: return emptyList()
        return try {
            val json = JSONObject(decrypt(encrypted))
            val array = json.optJSONArray("items") ?: JSONArray()
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(
                        TrustedSourceGrant(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            scopes = item.optJSONArray("scopes").toStringList(),
                            folders = item.optJSONArray("folders").toStringList(),
                            trusted = item.optBoolean("trusted", false),
                            expiresAt = item.optLong("expiresAt", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun save(grant: TrustedSourceGrant) {
        val items = list().filterNot { it.id == grant.id }.toMutableList()
        items.add(grant)
        persist(items)
    }

    @Synchronized
    fun remove(id: String) {
        persist(list().filterNot { it.id == id })
    }

    @Synchronized
    fun setTrusted(id: String, trusted: Boolean) {
        persist(list().map { if (it.id == id) it.copy(trusted = trusted) else it })
    }

    private fun persist(items: List<TrustedSourceGrant>) {
        val array = JSONArray()
        items.forEach { grant ->
            array.put(
                JSONObject()
                    .put("id", grant.id)
                    .put("name", grant.name)
                    .put("scopes", JSONArray(grant.scopes))
                    .put("folders", JSONArray(grant.folders))
                    .put("trusted", grant.trusted)
                    .put("expiresAt", grant.expiresAt)
            )
        }
        prefs.edit().putString("grants", encrypt(JSONObject().put("items", array).toString())).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(keyStoreType).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, keyStoreType)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > 12) { "Invalid encrypted payload" }
        val iv = combined.copyOfRange(0, 12)
        val encrypted = combined.copyOfRange(12, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { value -> value.isNotBlank() } }
    }
}
