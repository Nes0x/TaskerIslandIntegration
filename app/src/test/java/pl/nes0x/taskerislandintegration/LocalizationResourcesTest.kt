package pl.nes0x.taskerislandintegration

import android.content.res.Configuration
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import pl.nes0x.taskerislandintegration.builder.DraftImport
import pl.nes0x.taskerislandintegration.builder.UnknownDraftFields
import pl.nes0x.taskerislandintegration.builder.actionSummary
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.nes0x.islandkit.cards.configuration.configurationMessage
import pl.nes0x.islandkit.cards.configuration.validation.ListValidator
import pl.nes0x.islandkit.cards.ui.R as KitR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalizationResourcesTest {
    @Test
    fun savedAliasesUseLocalActionNamesAndPreserveUserKeys() {
        val base = RuntimeEnvironment.getApplication()
        val saved = "tasker,open+none+expand:DeskA"
        for (locale in listOf("en", "pl")) {
            val context = localizedContext(base, locale)
            assertEquals(actionSummary(context, "callback+open_app+ignore+expand:DeskA"), actionSummary(context, saved))
            assertTrue(actionSummary(context, saved).endsWith(" · DeskA"))
        }
    }

    @Test
    fun unknownFieldConfirmationWorksInBothLanguagesWithoutShowingPrivateValues() {
        val base = RuntimeEnvironment.getApplication()
        val json = """{"key":"valid","text":"A","unrecognized":"private input"}"""
        for (locale in listOf("en", "pl")) {
            val context = localizedContext(base, locale)
            val failure = runCatching { DraftImport.parse(context, json) }.exceptionOrNull()!!
            assertTrue(failure is UnknownDraftFields)
            val message = failure.configurationMessage(context, R.string.review_json)
            assertTrue("unrecognized" in message && "private input" !in message)
            val accepted = DraftImport.parse(context, json, acceptUnknown = true)
            assertEquals("A", accepted.values["text"])
            assertTrue("unrecognized" !in accepted.values)
        }
    }

    @Test
    fun formattedTextAndPolishPluralCategoriesUseResources() {
        val base = RuntimeEnvironment.getApplication()
        val english = localizedContext(base, "en")
        val polish = localizedContext(base, "pl")

        assertEquals("Version 2.4 available", english.getString(R.string.update_notification_title, "2.4"))
        assertEquals("Dostępna wersja 2.4", polish.getString(R.string.update_notification_title, "2.4"))

        assertEquals("1 saved element", english.resources.getQuantityString(R.plurals.saved_items_count, 1, 1))
        assertEquals("2 saved elements", english.resources.getQuantityString(R.plurals.saved_items_count, 2, 2))
        assertEquals("1 zapisany element", polish.resources.getQuantityString(R.plurals.saved_items_count, 1, 1))
        assertEquals("2 zapisane elementy", polish.resources.getQuantityString(R.plurals.saved_items_count, 2, 2))
        assertEquals("5 zapisanych elementów", polish.resources.getQuantityString(R.plurals.saved_items_count, 5, 5))
    }

    @Test
    fun listErrorsUseTheCurrentLanguageAndNeverDisplayMalformedJson() {
        val base = RuntimeEnvironment.getApplication()
        val polish = localizedContext(base, "pl")
        val english = localizedContext(base, "en")
        val missing = runCatching { ListValidator.checkLists(mapOf("exp_buttons" to "[{}]")) }.exceptionOrNull()!!
        assertEquals("Przyciski widoku · Dodaj nazwę w pozycji nr 1.", missing.configurationMessage(polish, R.string.review_json))
        assertEquals("View buttons · Add a label to entry 1.", missing.configurationMessage(english, R.string.review_json))
        val malformed = org.json.JSONException("private input")
        assertEquals(polish.getString(R.string.review_json), malformed.configurationMessage(polish, R.string.review_json))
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

        assertEquals("JSON", english.getString(KitR.string.builder_json_dialog_title))
        assertEquals("JSON / json:", polish.getString(R.string.builder_json_field_label))
        assertEquals("Copy for Send Intent", english.getString(R.string.builder_send_intent_button))
        assertEquals("Kopiuj do Send Intent", polish.getString(R.string.builder_send_intent_button))
        assertEquals("Wide", english.getString(KitR.string.builder_shape_wide))
        assertEquals("Square", english.getString(KitR.string.builder_shape_square))
        assertEquals("Szeroka", polish.getString(KitR.string.builder_shape_wide))
        assertEquals("Kwadratowa", polish.getString(KitR.string.builder_shape_square))
        assertEquals("Translations", english.getString(KitR.string.local_translation_title))
        assertEquals("Tłumaczenia", polish.getString(KitR.string.local_translation_title))
        assertEquals("Element ID", english.getString(KitR.string.plugin_key))
        assertEquals("ID elementu", polish.getString(KitR.string.plugin_key))
        assertEquals("Event type", english.getString(KitR.string.plugin_event_type))
        assertEquals("Typ eventu", polish.getString(KitR.string.plugin_event_type))
        assertEquals("English original", english.getString(KitR.string.local_translation_english))
        assertEquals("Przetłumacz opis", polish.getString(KitR.string.translation_row_edit_description))
        assertEquals("Use no more than 32 characters.", english.getString(KitR.string.inline_field_too_long, 32))
        assertEquals("Limit znaków: 32.", polish.getString(KitR.string.inline_field_too_long, 32))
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
        val folder = File("src/main/res/$directory").takeIf { it.isDirectory }
            ?: File("app/src/main/res/$directory")
        val xml = folder.listFiles().orEmpty().filter { it.extension == "xml" }.joinToString("\n") { it.readText() }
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
