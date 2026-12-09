package ua.primeai.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SherlockManifestTest {
    @Test
    fun bundledSherlockManifestContainsHundredsOfPublicSites() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manifest = context.assets.open("sherlock/data.json")
            .bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }

        assertTrue("Sherlock manifest should contain at least 400 sites", manifest.length() >= 400)

        var nonNsfwSites = 0
        val keys = manifest.keys()
        while (keys.hasNext()) {
            val site = manifest.optJSONObject(keys.next())
            if (site != null && !site.optBoolean("isNSFW", false)) {
                nonNsfwSites++
                assertTrue("Each site needs a profile URL", site.optString("url").startsWith("http"))
            }
        }
        assertTrue("At least 350 non-NSFW sites should be enabled", nonNsfwSites >= 350)
    }
}
