package ua.primeai.app.osint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OsintEvidenceAnalyzerTest {
    @Test
    fun countsIndependentDomainsAndEnginesWithoutClaimingIdentityVerification() {
        val results = listOf(
            OsintResult("A", "https://example.org/a", source = "Bing"),
            OsintResult("B", "https://news.example.net/b", source = "DuckDuckGo"),
            OsintResult("C", "https://www.public.example.ua/c", source = "Bing")
        )
        val assessment = OsintEvidenceAnalyzer.assess(results)
        assertEquals(3, assessment.resultCount)
        assertEquals(3, assessment.distinctDomains)
        assertEquals(2, assessment.distinctSearchEngines)
        assertTrue(assessment.label.contains("Кілька"))
        assertTrue(assessment.limitations.contains("не доводить"))
    }

    @Test
    fun duplicateResultsFromOneDomainRemainSingleDomainLead() {
        val results = listOf(
            OsintResult("A", "https://example.org/a", source = "Bing"),
            OsintResult("B", "https://www.example.org/b", source = "Yahoo")
        )
        val assessment = OsintEvidenceAnalyzer.assess(results)
        assertEquals(1, assessment.distinctDomains)
        assertTrue(assessment.label.contains("зачіпки"))
    }
}
