package pl.nes0x.taskerislandintegration

import android.content.res.Configuration
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser
import pl.nes0x.islandkit.cards.core.R as CoreR
import pl.nes0x.islandkit.cards.ui.R as KitR

@RunWith(RobolectricTestRunner::class)
class SharedLocaleResourcesTest {
    @Test fun `shared locale list and German builder labels are packaged`() {
        val app = RuntimeEnvironment.getApplication()
        val tags = mutableSetOf<String>()
        app.resources.getXml(CoreR.xml.island_kit_locales_config).use { xml ->
            while (xml.eventType != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG && xml.name == "locale") {
                    tags += xml.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
                }
                xml.next()
            }
        }
        assertEquals(41, tags.size)
        val catalog = pl.nes0x.taskerislandintegration.design.LanguageUtils
        assertEquals(tags, catalog.languages.map { it.code }.toSet())
        assertNull(catalog.getLanguage("en").flagEmoji)
        assertNotEquals(catalog.getLanguage("pt-BR").flagEmoji, catalog.getLanguage("pt-PT").flagEmoji)
        assertTrue(tags.containsAll(listOf("en", "pl", "de", "pt-BR", "pt-PT", "zh-CN", "zh-TW")))
        val german = app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.GERMAN) })
        val english = app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.ENGLISH) })
        assertNotEquals(english.getString(KitR.string.builder_preview), german.getString(KitR.string.builder_preview))
        assertNotEquals(english.getString(CoreR.string.language_community_translation_notice), german.getString(CoreR.string.language_community_translation_notice))
        assertEquals("Inhalt", german.getString(KitR.string.builder_step_content))
        assertEquals("2 gespeicherte Elemente", german.resources.getQuantityString(R.plurals.saved_items_count, 2, 2))
        assertEquals("2 Symbole", german.resources.getQuantityString(KitR.plurals.symbol_result_count, 2, 2))
    }
}
