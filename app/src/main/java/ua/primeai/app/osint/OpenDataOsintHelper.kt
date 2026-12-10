package ua.primeai.app.osint

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Aggregates public, documented data sources. No account enumeration, private-data
 * endpoints, credential guessing, or access-control bypass is performed here.
 */
class OpenDataOsintHelper(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(18, TimeUnit.SECONDS)
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    fun searchPublicMentions(query: String, limit: Int = 30): OsintSearchReport {
        val q = query.trim()
        if (q.length < 2) return OsintSearchReport(q, emptyList(), listOf("Запит надто короткий"))
        val pool = java.util.concurrent.Executors.newFixedThreadPool(3)
        val tasks = listOf(
            java.util.concurrent.Callable { gdelt(q, limit.coerceIn(1, 20)) },
            java.util.concurrent.Callable { wikidata(q, 10) },
            java.util.concurrent.Callable { githubRepositories(q, 10) }
        )
        val reports = try { pool.invokeAll(tasks).mapNotNull { runCatching { it.get() }.getOrNull() } }
        finally { pool.shutdownNow() }
        val merged = reports.flatMap { it.results }
            .distinctBy { it.url.substringBefore("#").trimEnd('/').lowercase() }
            .take(limit.coerceIn(1, 50))
        return OsintSearchReport(q, merged, reports.flatMap { it.diagnostics })
    }

    fun lookupDomain(domainInput: String): OsintSearchReport {
        val domain = domainInput.trim().lowercase().removePrefix("https://").removePrefix("http://")
            .substringBefore('/').substringBefore(':').removePrefix("www.")
        if (!domain.matches(Regex("(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}"))) {
            return OsintSearchReport(domainInput, emptyList(), listOf("Некоректне доменне ім'я"))
        }
        val results = ArrayList<OsintResult>()
        val diagnostics = ArrayList<String>()
        requestJson("https://rdap.org/domain/$domain", "application/rdap+json")?.let { json ->
            val registrar = json.optJSONArray("entities")?.optJSONObject(0)?.optJSONArray("roles")
            results += OsintResult(
                "RDAP: $domain",
                "https://rdap.org/domain/$domain",
                "Статус: " + (json.optJSONArray("status")?.join(", ") ?: "не вказано") +
                    " • Реєстратор/контакти можуть бути приховані. Події реєстрації: " +
                    (json.optJSONArray("events")?.length() ?: 0),
                "ICANN RDAP", "domain", OsintResult.Confidence.CONFIRMED_BY_SOURCE
            )
        } ?: diagnostics.add("RDAP: не вдалося отримати відповідь")
        listOf("A", "AAAA", "MX", "NS", "TXT").forEach { type ->
            val url = "https://cloudflare-dns.com/dns-query?name=" +
                enc(domain) + "&type=$type"
            requestJson(url, "application/dns-json")?.let { json ->
                val answers = json.optJSONArray("Answer")
                if (answers != null && answers.length() > 0) {
                    val values = (0 until minOf(answers.length(), 8)).mapNotNull {
                        answers.optJSONObject(it)?.optString("data")?.takeIf(String::isNotBlank)
                    }
                    results += OsintResult(
                        "DNS $type • $domain", url, values.joinToString("\n"),
                        "Cloudflare DNS", "dns", OsintResult.Confidence.CONFIRMED_BY_SOURCE
                    )
                }
            } ?: diagnostics.add("DNS $type: помилка запиту")
        }
        val waybackUrl = "https://web.archive.org/cdx/search/cdx?url=$domain&output=json&filter=statuscode:200&fl=timestamp,original&collapse=urlkey&limit=10"
        requestText(waybackUrl)?.let { body ->
            val count = Regex("\\[\\\"").findAll(body).count()
            results += OsintResult(
                "Wayback Machine • архів $domain",
                "https://web.archive.org/web/*/$domain",
                "Архівний індекс отримано. Відкрийте історію знімків для перегляду.",
                "Internet Archive", "archive", OsintResult.Confidence.CONFIRMED_BY_SOURCE
            )
        } ?: diagnostics.add("Wayback: архівний індекс недоступний")
        return OsintSearchReport(domain, results, diagnostics)
    }

    fun lookupIp(ipInput: String): OsintSearchReport {
        val ip = ipInput.trim()
        val valid = runCatching { java.net.InetAddress.getByName(ip).hostAddress == ip }.getOrDefault(false)
        if (!valid || ip.contains("%")) return OsintSearchReport(ip, emptyList(), listOf("Некоректна IP-адреса"))
        val url = "https://rdap.org/ip/$ip"
        val json = requestJson(url, "application/rdap+json")
            ?: return OsintSearchReport(ip, emptyList(), listOf("RDAP не повернув інформацію"))
        val name = json.optString("name", "не вказано")
        val country = json.optString("country", "не вказано")
        val handle = json.optString("handle", "не вказано")
        return OsintSearchReport(ip, listOf(
            OsintResult("RDAP • $ip", url, "Мережа: $name • Країна реєстру: $country • Handle: $handle",
                "ICANN RDAP", "ip", OsintResult.Confidence.CONFIRMED_BY_SOURCE)
        ), emptyList())
    }

    private fun gdelt(query: String, limit: Int): OsintSearchReport {
        val url = "https://api.gdeltproject.org/api/v2/doc/doc?query=" + enc(query) +
            "&mode=ArtList&format=json&maxrecords=$limit&sort=HybridRel"
        val json = requestJson(url) ?: return OsintSearchReport(query, emptyList(), listOf("GDELT: API недоступний"))
        val articles = json.optJSONArray("articles") ?: return OsintSearchReport(query, emptyList(), listOf("GDELT: статей не знайдено"))
        val items = (0 until articles.length()).mapNotNull { i ->
            val a = articles.optJSONObject(i) ?: return@mapNotNull null
            val link = a.optString("url")
            if (!link.startsWith("http")) return@mapNotNull null
            OsintResult(
                a.optString("title", "Публікація").take(240), link,
                listOf(a.optString("domain"), a.optString("seendate"), a.optString("language"))
                    .filter(String::isNotBlank).joinToString(" • "),
                "GDELT", "news", OsintResult.Confidence.UNVERIFIED
            )
        }
        return OsintSearchReport(query, items, emptyList())
    }

    private fun wikidata(query: String, limit: Int): OsintSearchReport {
        val url = "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=" +
            enc(query) + "&language=uk&uselang=uk&format=json&limit=$limit"
        val json = requestJson(url) ?: return OsintSearchReport(query, emptyList(), listOf("Wikidata: API недоступний"))
        val items = json.optJSONArray("search") ?: return OsintSearchReport(query, emptyList(), listOf("Wikidata: збігів немає"))
        val results = (0 until items.length()).mapNotNull { i ->
            val item = items.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) return@mapNotNull null
            OsintResult(
                item.optString("label", id), "https://www.wikidata.org/wiki/$id",
                item.optString("description"), "Wikidata", "knowledge",
                OsintResult.Confidence.UNVERIFIED
            )
        }
        return OsintSearchReport(query, results, emptyList())
    }

    private fun githubRepositories(query: String, limit: Int): OsintSearchReport {
        val url = "https://api.github.com/search/repositories?q=" + enc(query) +
            "&per_page=$limit&sort=updated"
        val json = requestJson(url) ?: return OsintSearchReport(query, emptyList(), listOf("GitHub: API недоступний або rate limit"))
        val items = json.optJSONArray("items") ?: return OsintSearchReport(query, emptyList(), listOf("GitHub: репозиторіїв не знайдено"))
        val results = (0 until items.length()).mapNotNull { i ->
            val item = items.optJSONObject(i) ?: return@mapNotNull null
            val link = item.optString("html_url")
            if (!link.startsWith("https://github.com/")) return@mapNotNull null
            OsintResult(
                item.optString("full_name"), link, item.optString("description"),
                "GitHub", "repository", OsintResult.Confidence.UNVERIFIED
            )
        }
        return OsintSearchReport(query, results, emptyList())
    }

    private fun requestJson(url: String, accept: String = "application/json"): JSONObject? =
        requestText(url, accept)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun requestText(url: String, accept: String = "application/json"): String? = runCatching {
        val request = Request.Builder().url(url)
            .header("User-Agent", "PRIME-AI-Android/0.5 (public-source lookup)")
            .header("Accept", accept).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()?.take(1_500_000)
        }
    }.getOrNull()

    private fun enc(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
