package pl.nes0x.taskerislandintegration.translation

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.translation.TranslationStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en", application = android.app.Application::class)
class TranslationContributionTest {
    @Test fun oneBundleKeepsHostAndSharedResourceOwnership() {
        val app = RuntimeEnvironment.getApplication()
        val store = TranslationStore.get(app)
        val host = R.string.app_language
        val shared = KitR.string.local_translation_count
        val repository = "Nes0x/TaskerIslandIntegration"
        try {
            val originalHost = store.bundled(app, host, "en")
            val originalShared = store.bundled(app, shared, "en")
            assertTrue(store.save(app, host, "en", "Community test label"))
            assertTrue(store.save(app, shared, "en", "Updated count: %1\$d"))
            val bundle = JSONObject(store.exportContribution(app, "en", repository))
            assertEquals(1, bundle.getInt("schema"))
            assertEquals(repository, bundle.getString("app"))
            assertEquals("en", bundle.getString("locale"))
            val array = bundle.getJSONArray("entries")
            val entries = (0 until array.length()).map { array.getJSONObject(it) }.associateBy { it.getString("key") }
            val hostEntry = entries.getValue("app_language")
            assertEquals(repository, hostEntry.getString("repository"))
            assertEquals(originalHost, hostEntry.getString("source"))
            assertEquals(originalHost, hostEntry.getString("baseline"))
            assertFalse(hostEntry.getBoolean("reviewRequired"))
            val kitEntry = entries.getValue("local_translation_count")
            assertEquals("Nes0x/nesland-island-kit", kitEntry.getString("repository"))
            assertTrue(kitEntry.getString("sourcePath").startsWith("island-cards-ui/"))
            assertEquals(originalShared, kitEntry.getString("source"))
            assertFalse(kitEntry.getBoolean("reviewRequired"))
        } finally {
            store.reset(app, host, "en")
            store.reset(app, shared, "en")
        }
    }
}
