package ua.primeai.app.osint

/**
 * Searches only exact public-web mentions of a user-supplied phone/email.
 * It does not enrich a private person's identity, infer an address, or access
 * private accounts. Results always remain source-linked leads.
 */
class PublicContactSearchHelper(
    private val web: OpenWebSearchHelper = OpenWebSearchHelper()
) {
    fun searchPhone(e164: String, nationalDigits: String, limit: Int = 25): OsintSearchReport {
        val queries = listOf("\"$e164\"", "\"$nationalDigits\"")
            .distinct()
        return merge(queries, limit, "Публічні згадки номера")
    }

    fun searchEmail(email: String, limit: Int = 25): OsintSearchReport {
        val clean = email.trim().lowercase()
        if (!clean.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            return OsintSearchReport(email, emptyList(), listOf("Некоректний формат email"))
        }
        return merge(listOf("\"$clean\""), limit, "Публічні згадки email")
    }

    private fun merge(queries: List<String>, limit: Int, label: String): OsintSearchReport {
        val reports = queries.map { q ->
            runCatching { web.search(q, limit.coerceIn(1, 30)) }
                .getOrElse { OsintSearchReport(q, emptyList(), listOf("Пошук: ${it.javaClass.simpleName}")) }
        }
        val items = reports.flatMap { it.results }
            .distinctBy { it.url.substringBefore("#").trimEnd('/').lowercase() }
            .take(limit.coerceIn(1, 40))
        return OsintSearchReport(
            label,
            items,
            reports.flatMap { it.diagnostics }.distinct()
        )
    }
}
