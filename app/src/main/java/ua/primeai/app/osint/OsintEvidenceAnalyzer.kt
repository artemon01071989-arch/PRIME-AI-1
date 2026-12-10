package ua.primeai.app.osint

import java.net.URI

data class OsintEvidenceAssessment(
    val resultCount: Int,
    val distinctDomains: Int,
    val distinctSearchEngines: Int,
    val domainBreakdown: List<Pair<String, Int>>,
    val label: String,
    val limitations: String
)

/**
 * Conservative corroboration summary. It counts independent-looking domains and
 * search engines, but never upgrades an OSINT lead to a verified identity.
 */
object OsintEvidenceAnalyzer {
    fun assess(results: List<OsintResult>): OsintEvidenceAssessment {
        val domains = results.mapNotNull { result ->
            runCatching {
                URI(result.url).host?.lowercase()?.removePrefix("www.")
                    ?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }
        val engines = results.map { it.source.trim().lowercase() }
            .filter { it.isNotBlank() }.distinct()
        val breakdown = domains.groupingBy { it }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
        val independentDomains = domains.distinct().size
        val label = when {
            results.isEmpty() -> "Даних не знайдено"
            independentDomains >= 3 && engines.size >= 2 -> "Кілька доменів і пошукових систем"
            independentDomains >= 2 -> "Є кілька доменів для перевірки"
            else -> "Окремі зачіпки — потрібне підтвердження"
        }
        return OsintEvidenceAssessment(
            resultCount = results.size,
            distinctDomains = independentDomains,
            distinctSearchEngines = engines.size,
            domainBreakdown = breakdown,
            label = label,
            limitations = "Кількість доменів і пошукових систем не доводить правдивість інформації або особу людини. Потрібна перевірка першоджерел та незалежних доказів."
        )
    }
}
