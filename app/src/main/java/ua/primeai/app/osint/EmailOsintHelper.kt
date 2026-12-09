package ua.primeai.app.osint

import okhttp3.OkHttpClient
import okhttp3.Request

data class EmailOsintSummary(val input: String, val syntaxValid: Boolean, val domain: String?, val mxHosts: List<String>, val notes: List<String>)

/** Checks syntax and public DNS MX records; never attempts mailbox login or delivery. */
class EmailOsintHelper(private val client: OkHttpClient = OkHttpClient()) {
    fun analyze(email: String): EmailOsintSummary {
        val clean = email.trim()
        val parts = clean.split("@")
        val valid = parts.size == 2 && parts[0].length in 1..64 &&
            parts[0].matches(Regex("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+")) &&
            parts[1].length <= 253 && parts[1].contains(".") && parts[1].matches(Regex("(?i)[A-Z0-9.-]+"))
        if (!valid) return EmailOsintSummary(clean, false, null, emptyList(), listOf("Некоректний формат email."))
        val domain = parts[1].lowercase()
        val mx = runCatching {
            val req = Request.Builder().url("https://dns.google/resolve?name=$domain&type=MX")
                .header("Accept", "application/dns-json").build()
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) emptyList() else {
                    val json = org.json.JSONObject(response.body?.string().orEmpty())
                    val answers = json.optJSONArray("Answer") ?: org.json.JSONArray()
                    (0 until answers.length()).mapNotNull { i ->
                        answers.optJSONObject(i)?.optString("data")?.substringAfter(' ')?.trimEnd('.')?.takeIf { it.isNotBlank() }
                    }.distinct()
                }
            }
        }.getOrDefault(emptyList())
        return EmailOsintSummary(clean, true, domain, mx, listOf(
            if (mx.isEmpty()) "MX-записи не отримано; це не доводить, що скринька не існує."
            else "MX-записи знайдено; це підтверджує поштову конфігурацію домену, а не існування конкретної скриньки."
        ))
    }
}
