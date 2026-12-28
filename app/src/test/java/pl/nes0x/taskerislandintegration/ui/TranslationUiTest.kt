package pl.nes0x.taskerislandintegration.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.translation.TranslationStore
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TranslationUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun holdingTheEndOfTheLanguageRowOpensTheEditorWithoutSelectingALanguage() {
        val app = ui.activity
        val store = TranslationStore.get(app)
        val id = R.string.app_language
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Translations").assertExists()
        try {
            ui.runOnIdle { store.setEditingEnabled(true) }
            val row = ui.onNode(hasText("App language") and hasClickAction())
            row.performTouchInput { down(Offset(width - 18f, center.y)) }
            ui.mainClock.advanceTimeBy(900)
            row.performTouchInput { up() }
            ui.onNodeWithText("Edit translation").performClick()
            ui.onNodeWithText("English original").assertExists()
            ui.onNode(hasSetTextAction()).performTextReplacement("Language preference")
            ui.onNodeWithText("Save").performClick()
            ui.onNodeWithText("Language preference").assertExists()
            ui.runOnIdle {
                assertEquals("Language preference", store.editedValue(app, id, "en"))
                assertNull(store.editedValue(app, id, "pl"))
                assertTrue(store.exportXml("en").contains("app_language"))
            }
        } finally {
            ui.runOnIdle { store.reset(app, id, "en"); store.setEditingEnabled(false) }
        }
    }

    @Test fun holdingTheUpdateButtonPaddingOffersTranslationWithoutStartingACheck() {
        val store = TranslationStore.get(ui.activity)
        try {
            ui.runOnIdle { store.setEditingEnabled(true) }
            ui.onNodeWithText("Settings").performClick()
            ui.onNodeWithText("Updates").performScrollTo().performClick()
            val button = ui.onNode(hasText("Check for updates") and hasClickAction()).performScrollTo()
            button.performTouchInput { down(Offset(width - 12f, center.y)) }
            ui.mainClock.advanceTimeBy(900)
            button.performTouchInput { up() }
            ui.onNodeWithText("Edit translation").assertExists()
            ui.onNodeWithText("Checking…").assertDoesNotExist()
            ui.onNodeWithText("Check for updates").assertIsEnabled()
        } finally {
            ui.runOnIdle { store.setEditingEnabled(false) }
        }
    }

    @Test fun translationSettingsOpenTheSharedSequentialEditor() {
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Translations").performClick()
        ui.onNodeWithText("Translate one by one").performScrollTo().performClick()
        ui.waitUntil(10_000) {
            ui.onAllNodesWithText("English original").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Your translation").assertExists()
        ui.onNodeWithText("Save and next").assertExists()
    }

    @Test fun appAndKitCatalogSupportsValidationResetAndXmlWithoutProfileData() {
        val app = ui.activity
        val store = TranslationStore.get(app)
        val id = KitR.string.local_translation_count
        ui.runOnIdle {
            assertNull(store.resourceKey(app, android.R.string.ok))
            assertNull(store.resourceKey(app, R.string.app_name))
            assertNull(store.resourceKey(app, KitR.string.template_charging_json))
            assertFalse(store.save(app, id, "en", "No number"))
            try {
                assertTrue(store.save(app, id, "en", "Changes & fixes %1\$d"))
                assertEquals("Changes & fixes 3", store.resolve(app, id, 3))
                store.setOverridesVisible(false)
                assertEquals(app.getString(id, 3), store.resolve(app, id, 3))
                val xml = store.exportXml("en")
                assertTrue(xml.contains("Changes &amp; fixes"))
                assertTrue(xml.contains("nesland-island-kit/island-cards-ui/"))
            } finally {
                store.setOverridesVisible(true)
                store.reset(app, id, "en")
            }
            assertNull(store.editedValue(app, id, "en"))
        }
    }
}
