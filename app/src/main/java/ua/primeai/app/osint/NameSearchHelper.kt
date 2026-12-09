package ua.primeai.app.osint

class NameSearchHelper(private val web: OpenWebSearchHelper = OpenWebSearchHelper()) {
    fun search(name: String, extraContext: String = ""): List<OsintSearchReport> {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        require(clean.length >= 2) { "Введіть ім'я або назву (мінімум 2 символи)." }
        val context = extraContext.trim()
        val queries = linkedSetOf(
            "\"$clean\"",
            "\"$clean\" profile",
            "\"$clean\" site:linkedin.com OR site:facebook.com OR site:instagram.com",
            "\"$clean\" site:github.com OR site:gitlab.com",
            "\"$clean\" $context".trim()
        )
        return queries.map { web.search(it, 15) }
    }
}
