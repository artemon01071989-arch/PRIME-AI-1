package ua.primeai.app.osint

data class OsintResult(
    val title: String,
    val url: String,
    val snippet: String = "",
    val source: String = "",
    val category: String = "web",
    val confidence: Confidence = Confidence.UNVERIFIED,
    val fetchedAtEpochMs: Long = System.currentTimeMillis()
) {
    enum class Confidence { CONFIRMED_BY_SOURCE, UNVERIFIED, ERROR }
}
data class OsintSearchReport(
    val query: String,
    val results: List<OsintResult>,
    val diagnostics: List<String>,
    val searchedAtEpochMs: Long = System.currentTimeMillis()
)
