package pl.nes0x.taskerislandintegration

import android.content.res.Configuration
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalizationResourcesTest {
    @Test
    fun formattedTextAndPolishPluralCategoriesUseResources() {
        val base = RuntimeEnvironment.getApplication()
        val english = localizedContext(base, "en")
        val polish = localizedContext(base, "pl")

        assertEquals("Version 2.4 available", english.getString(R.string.update_notification_title, "2.4"))
        assertEquals("Dostępna wersja 2.4", polish.getString(R.string.update_notification_title, "2.4"))

        assertEquals("1 saved item", english.resources.getQuantityString(R.plurals.saved_items_count, 1, 1))
        assertEquals("2 saved items", english.resources.getQuantityString(R.plurals.saved_items_count, 2, 2))
        assertEquals("1 zapisany element", polish.resources.getQuantityString(R.plurals.saved_items_count, 1, 1))
        assertEquals("2 zapisane elementy", polish.resources.getQuantityString(R.plurals.saved_items_count, 2, 2))
        assertEquals("5 zapisanych elementów", polish.resources.getQuantityString(R.plurals.saved_items_count, 5, 5))
    }

    @Test
    fun formattedResourcePlaceholdersMatchAcrossLocales() {
        val base = RuntimeEnvironment.getApplication()
        val english = localizedContext(base, "en")
        val polish = localizedContext(base, "pl")
        val formattedResources = listOf(
            R.string.update_notification_title,
            R.string.host_access_revoked,
            R.string.updates_heading,
            R.string.updates_download,
            R.string.main_configuration_error,
            R.string.main_connected_schema,
        )

        formattedResources.forEach { resource ->
            val englishTokens = placeholders(english.resources.getText(resource).toString())
            val polishTokens = placeholders(polish.resources.getText(resource).toString())
            assertEquals(english.resources.getResourceEntryName(resource), englishTokens, polishTokens)
        }
    }

    @Test
    fun builderAndTaskerSetupLabelsUseLocalizedResources() {
        val base = RuntimeEnvironment.getApplication()
        val english = localizedContext(base, "en")
        val polish = localizedContext(base, "pl")

        assertEquals("JSON", english.getString(R.string.builder_json_dialog_title))
        assertEquals("JSON / json:", polish.getString(R.string.builder_json_field_label))
        assertEquals("Copy for Send Intent", english.getString(R.string.builder_send_intent_button))
        assertEquals("Kopiuj do Send Intent", polish.getString(R.string.builder_send_intent_button))
        assertEquals("Wide", english.getString(R.string.builder_shape_wide))
        assertEquals("Square", english.getString(R.string.builder_shape_square))
        assertEquals("Szeroka", polish.getString(R.string.builder_shape_wide))
        assertEquals("Kwadratowa", polish.getString(R.string.builder_shape_square))
        assertEquals("Action", english.getString(R.string.tasker_setup_action_label))
        assertEquals("Akcja", polish.getString(R.string.tasker_setup_action_label))
        assertEquals("Item ID", english.getString(R.string.plugin_key))
        assertEquals("ID elementu", polish.getString(R.string.plugin_key))
        assertEquals("Event", english.getString(R.string.plugin_event_type))
        assertEquals("Zdarzenie", polish.getString(R.string.plugin_event_type))
        assertEquals("Broadcast Receiver", english.getString(R.string.tasker_setup_broadcast_receiver))
        assertEquals("Odbiornik rozgłoszeniowy", polish.getString(R.string.tasker_setup_broadcast_receiver))
        assertEquals("Use no more than 32 characters.", english.getString(R.string.inline_field_too_long, 32))
        assertEquals("Nie wpisuj więcej niż 32 znaków.", polish.getString(R.string.inline_field_too_long, 32))
    }

    @Test
    fun allStringAndPluralResourcesHaveEnglishAndPolishEntriesWithMatchingFormats() {
        val english = readResourceFile("values")
        val polish = readResourceFile("values-pl")

        assertEquals(english.strings.keys, polish.strings.keys)
        english.strings.forEach { (name, value) ->
            assertEquals(name, placeholders(value), placeholders(polish.strings.getValue(name)))
        }

        assertEquals(english.plurals.keys, polish.plurals.keys)
        english.plurals.forEach { (name, quantities) ->
            val polishQuantities = polish.plurals.getValue(name)
            assertEquals(name, quantities.values.flatMap(::placeholders).toSet(), polishQuantities.values.flatMap(::placeholders).toSet())
        }
    }

    private data class ResourceFile(
        val strings: Map<String, String>,
        val plurals: Map<String, Map<String, String>>,
    )

    private fun readResourceFile(directory: String): ResourceFile {
        val moduleResource = File("src/main/res/$directory/strings.xml")
        val projectResource = File("app/src/main/res/$directory/strings.xml")
        val xml = (if (moduleResource.exists()) moduleResource else projectResource).readText()
        val strings = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml).associate { it.groupValues[1] to it.groupValues[2] }
        val plurals = Regex("""<plurals\s+name="([^"]+)"[^>]*>(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml).associate { match ->
                val quantities = Regex("""<item\s+quantity="([^"]+)"[^>]*>(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)
                    .findAll(match.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] }
                match.groupValues[1] to quantities
            }
        return ResourceFile(strings, plurals)
    }

    private fun placeholders(value: String) = Regex("%\\d+\\$[a-z]").findAll(value).map { it.value }.toList()

    private fun localizedContext(context: android.content.Context, language: String) =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            setLocale(Locale(language))
        })
}
