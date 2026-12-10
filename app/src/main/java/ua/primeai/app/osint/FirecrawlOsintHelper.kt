package ua.primeai.app.osint

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class FirecrawlHit(
    val title: String = "",
    val url: String = "",
    val description: String = "",
    val markdown: String = ""
)

data class FirecrawlReport(
    val results: List<FirecrawlHit>,
    val message: String
)

/**
 * Firecrawl v2 adapter for PRIME AI.
 * Uses the official HTTPS API; no third-party Firecrawl source code is copied.
 */
class FirecrawlOsintHelper(
    private val apiKey: String,
    private val baseUrl: String = "https://api.firecrawl.dev/v2"
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    init {
        require(apiKey.isNotBlank()) { "Firecrawl API key не налаштовано." }
        require(baseUrl.startsWith("https://")) { "Firecrawl endpoint повинен використовувати HTTPS." }
    }

    fun search(query: String, limit: Int = 10): FirecrawlReport {
        require(query.trim().length >= 2) { "Запит має містити щонайменше 2 символи." }
        val body = JSONObject().put("query", query.trim()).put("limit", limit.coerceIn(1, 50))
        val root = post("/search", body)
        val data = root.optJSONObject("data") ?: root
        val hits = ArrayList<FirecrawlHit>()
        val web = data.optJSONArray("web") ?: data.optJSONArray("results") ?: JSONArray()
        for (i in 0 until web.length()) {
            val item = web.optJSONObject(i) ?: continue
            val url = item.optString("url")
            if (!isHttpUrl(url)) continue
            hits += FirecrawlHit(
                title = item.optString("title", url),
                url = url,
                description = item.optString("description").ifBlank { item.optString("snippet") },
                markdown = item.optString("markdown")
            )
        }
        return FirecrawlReport(hits.distinctBy { it.url }, "Firecrawl Search: ${hits.size} сторінок.")
    }

    fun scrape(url: String): FirecrawlReport {
        require(isHttpUrl(url)) { "Потрібен коректний HTTP(S) URL." }
        val body = JSONObject()
            .put("url", url)
            .put("formats", JSONArray().put("markdown"))
        val root = post("/scrape", body)
        val data = root.optJSONObject("data") ?: root
        val metadata = data.optJSONObject("metadata") ?: JSONObject()
        val markdown = data.optString("markdown").ifBlank { data.optString("content") }
        val finalUrl = metadata.optString("sourceURL").ifBlank { metadata.optString("url", url) }
        val hit = FirecrawlHit(
            title = metadata.optString("title").ifBlank { finalUrl },
            url = finalUrl,
            description = metadata.optString("description"),
            markdown = markdown
        )
        return FirecrawlReport(listOf(hit), "Firecrawl Scrape завершено.")
    }

    /** Runs a cloud Agent job and polls its status with a bounded timeout. */
    fun agent(prompt: String): FirecrawlReport {
        require(prompt.trim().length >= 8) { "Опишіть завдання детальніше (від 8 символів)." }
        val started = post("/agent", JSONObject().put("prompt", prompt.trim()))
        val jobId = started.optString("id").ifBlank { started.optString("jobId") }
        if (jobId.isBlank()) {
            val data = started.optJSONObject("data")
            val inline = data?.toString() ?: started.toString()
            return FirecrawlReport(listOf(FirecrawlHit(title = "Agent response", markdown = inline)), "Firecrawl Agent повернув відповідь без job ID.")
        }
        var last = JSONObject()
        repeat(30) {
            Thread.sleep(2000)
            last = get("/agent/$jobId")
            val status = last.optString("status").lowercase()
            if (status in setOf("completed", "failed", "cancelled")) {
                if (status != "completed") return FirecrawlReport(emptyList(), "Firecrawl Agent завершився зі статусом: $status")
                val data = last.optJSONObject("data") ?: last
                val output = data.optJSONArray("data") ?: data.optJSONArray("results")
                val hits = ArrayList<FirecrawlHit>()
                if (output != null) {
                    for (i in 0 until output.length()) {
                        val item = output.optJSONObject(i) ?: continue
                        val url = item.optString("url")
                        hits += FirecrawlHit(
                            title = item.optString("title").ifBlank { "Agent result ${i + 1}" },
                            url = if (isHttpUrl(url)) url else "",
                            description = item.optString("description"),
                            markdown = item.optString("markdown").ifBlank { item.toString() }
                        )
                    }
                } else {
                    hits += FirecrawlHit(title = "Agent result", markdown = data.toString())
                }
                return FirecrawlReport(hits, "Firecrawl Agent завершив завдання.")
            }
        }
        return FirecrawlReport(emptyList(), "Завдання Firecrawl Agent ще виконується. Спробуйте повторити запит пізніше.")
    }

    private fun post(path: String, payload: JSONObject): JSONObject {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        return execute(request)
    }

    private fun get(path: String): JSONObject {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()
        return execute(request)
    }

    private fun execute(request: Request): JSONObject {
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                throw IOException("HTTP ${response.code}: ${detail.ifBlank { raw.take(400) }}")
            }
            return JSONObject(raw)
        }
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("https://") || value.startsWith("http://")
}
