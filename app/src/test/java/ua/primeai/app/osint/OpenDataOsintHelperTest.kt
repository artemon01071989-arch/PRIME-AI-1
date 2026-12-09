package ua.primeai.app.osint

import org.junit.Assert.assertTrue
import org.junit.Test

class OpenDataOsintHelperTest {
    @Test
    fun rejectsInvalidDomainWithoutNetworkRequest() {
        val report = OpenDataOsintHelper().lookupDomain("not-a-domain")
        assertTrue(report.results.isEmpty())
        assertTrue(report.diagnostics.any { it.contains("Некоректне") })
    }

    @Test
    fun rejectsTooShortPublicSearchQuery() {
        val report = OpenDataOsintHelper().searchPublicMentions("x")
        assertTrue(report.results.isEmpty())
        assertTrue(report.diagnostics.isNotEmpty())
    }
}
