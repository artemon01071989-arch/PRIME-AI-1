package ua.primeai.app.osint

import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Best-effort public-web search. HTML scraping is not a stable search API. */
class OpenWebSearchHelper(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(18, TimeUnit.SECONDS).connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS).followRedirects(true).build()
) {
    private data class Engine(val name: String, val url: String)

    fun search(query: String, maxResults: Int = 30): OsintSearchReport {
        val clean = query.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return OsintSearchReport(query, emptyList(), listOf("Порожній запит"))
        val limit = maxResults.coerceIn(1, 50)
        val encoded = URLEncoder.encode(clean, Charsets.UTF_8.name())
        val engines = listOf(
            Engine("DuckDuckGo", "https://html.duckduckgo.com/html/?q=$encoded&kl=ua-uk"),
            Engine("Bing", "https://www.bing.com/search?q=$encoded&count=30&setlang=uk-UA"),
            Engine("Yahoo", "https://search.yahoo.com/search?p=$encoded")
        )
        val found = LinkedHashMap<String, OsintResult>()
        val diagnostics = ArrayList<String>()
        for (engine in engines) {
            if (found.size >= limit) break
            try {
                val request = Request.Builder().url(engine.url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "uk-UA,uk;q=0.9,en-US;q=0.7,en;q=0.6").build()
                client.newCall(request).execute().use { response ->
                    val html = response.body?.string().orEmpty()
                    diagnostics += "${engine.name}: HTTP ${response.code}"
                    if (!response.isSuccessful || html.isBlank()) return@use
                    val doc = Jsoup.parse(html, response.request.url.toString())
                    val primary = when (engine.name) {
                        "DuckDuckGo" -> doc.select("a.result__a, a.result-link, .result a[href]")
                        "Bing" -> doc.select("li.b_algo h2 a, h2 a[href]")
                        else -> doc.select("h3 a[href], .algo a[href]")
                    }
                    // Search engines frequently change markup; fall back to heading links.
                    val anchors = if (primary.isNotEmpty()) primary
                        else doc.select("h2 a[href], h3 a[href], a:has(h2), a:has(h3)")
                    for (a in anchors) {
                        val title = a.text().trim()
                        val href = unwrap(a.absUrl("href").ifBlank { a.attr("href") })
                        val host = runCatching { java.net.URI(href).host.orEmpty().lowercase() }.getOrDefault("")
                        if (title.length < 3 || !(href.startsWith("https://") || href.startsWith("http://")) ||
                            host.isBlank() || isSearchHost(host)) continue
                        val block = a.closest("li, .result, .web-result, .algo, .b_algo") ?: a.parent()
                        val snippet = block?.selectFirst(".result__snippet, .b_caption p, .compText, p")?.text()?.trim().orEmpty()
                        val key = href.substringBefore("#").trimEnd('/').lowercase()
                        if (!found.containsKey(key)) found[key] = OsintResult(
                            title.take(240), href, snippet.take(700), engine.name, "web",
                            OsintResult.Confidence.UNVERIFIED
                        )
                        if (found.size >= limit) break
                    }
                }
            } catch (e: Exception) {
                diagnostics += "${engine.name}: ${e.javaClass.simpleName}: ${e.message.orEmpty().take(100)}"
            }
        }
        return OsintSearchReport(clean, found.values.take(limit), diagnostics)
    }

    private fun unwrap(raw: String): String = runCatching {
        val uri = java.net.URI(raw)
        val host = uri.host.orEmpty().lowercase()
        val params = uri.rawQuery.orEmpty().split("&").mapNotNull {
            val p = it.split("=", limit = 2)
            if (p.size == 2) p[0] to java.net.URLDecoder.decode(p[1], "UTF-8") else null
        }.toMap()
        when {
            host.contains("duckduckgo.com") -> params["uddg"] ?: raw
            host.contains("google.") -> params["q"] ?: params["url"] ?: raw
            else -> raw
        }
    }.getOrDefault(raw)

    private fun isSearchHost(host: String): Boolean =
        host == "duckduckgo.com" || host.endsWith(".duckduckgo.com") ||
        host == "bing.com" || host.endsWith(".bing.com") ||
        host == "google.com" || host.endsWith(".google.com") ||
        host == "search.yahoo.com" || host.endsWith(".yahoo.com")
}
