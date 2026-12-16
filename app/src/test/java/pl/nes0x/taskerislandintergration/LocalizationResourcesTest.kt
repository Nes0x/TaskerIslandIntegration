package pl.nes0x.taskerislandintergration

import android.content.res.Configuration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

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

    private fun localizedContext(context: android.content.Context, language: String) =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            setLocale(Locale(language))
        })
}
