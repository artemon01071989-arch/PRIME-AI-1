package ua.primeai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrimeAgentCatalogTest {
    @Test
    fun agentIdsAreUniqueAndProfessionalResearchRolesArePresent() {
        val ids = PrimeAgentCatalog.all.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(ids.contains("orchestrator"))
        assertTrue(ids.contains("osint_pro"))
        assertTrue(ids.contains("web_research"))
        assertTrue(ids.contains("sherlock"))
        assertTrue(ids.contains("maigret"))
        assertTrue(ids.contains("cyber_lab"))
        assertTrue(ids.contains("automation"))
    }
}
