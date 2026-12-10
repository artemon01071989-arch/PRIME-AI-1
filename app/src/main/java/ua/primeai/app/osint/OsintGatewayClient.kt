package ua.primeai.app.osint

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GatewayFinding(val title: String, val value: String, val type: String, val source: String, val url: String, val confidence: String)
data class GatewayScan(val id: String, val status: String, val target: String, val targetType: String,
    val findings: List<GatewayFinding>, val engineStatus: Map<String, String>)

class OsintGatewayClient(baseUrl: String, private val token: String) {
    private val base = baseUrl.trim().trimEnd('/')
    private val http = OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS).build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private fun request(path: String): Request.Builder {
        require(base.startsWith("https://")) { "Для віддаленого доступу потрібен HTTPS." }
        require(token.isNotBlank()) { "Не задано ключ доступу до OSINT Gateway." }
        return Request.Builder().url(base + path).header("Authorization", "Bearer $token").header("Accept", "application/json")
    }
    fun check(): JSONObject {
        val health = http.newCall(Request.Builder().url(base + "/health").get().build()).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Gateway health HTTP ${response.code}")
            JSONObject(response.body?.string().orEmpty())
        }
        val caps = http.newCall(request("/v1/capabilities").get().build()).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Gateway auth/capabilities HTTP ${response.code}")
            JSONObject(response.body?.string().orEmpty())
        }
        return JSONObject().put("health", health).put("capabilities", caps)
    }
    fun start(target: String, targetType: String, engines: List<String>): String {
        val body = JSONObject().put("target", target).put("target_type", targetType).put("engines", JSONArray(engines))
            .put("consent_confirmed", true).put("scope", "self_or_consented").put("mode", "passive")
        val request = request("/v1/scans").post(body.toString().toRequestBody(jsonType)).build()
        return http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("Запуск HTTP ${response.code}: ${raw.take(500)}")
            JSONObject(raw).getString("scan_id")
        }
    }
    fun getScan(id: String): GatewayScan {
        val response = http.newCall(request("/v1/scans/$id").get().build()).execute()
        return response.use {
            val raw = it.body?.string().orEmpty()
            if (!it.isSuccessful) throw IllegalStateException("Отримання результату HTTP ${it.code}: ${raw.take(400)}")
            val obj = JSONObject(raw); val array = obj.optJSONArray("findings") ?: JSONArray()
            val findings = (0 until array.length()).mapNotNull { index ->
                val row = array.optJSONObject(index) ?: return@mapNotNull null
                GatewayFinding(row.optString("title"), row.optString("value"), row.optString("type"),
                    row.optString("source"), row.optString("url"), row.optString("confidence", "unverified"))
            }
            val statusObj = obj.optJSONObject("engine_status") ?: JSONObject()
            val status = linkedMapOf<String, String>()
            statusObj.keys().forEach { key -> status[key] = statusObj.optString(key) }
            GatewayScan(obj.optString("scan_id", id), obj.optString("status"), obj.optString("target"),
                obj.optString("target_type"), findings, status)
        }
    }
}
