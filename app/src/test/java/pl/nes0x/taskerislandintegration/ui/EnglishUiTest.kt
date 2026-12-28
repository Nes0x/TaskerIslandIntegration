package pl.nes0x.taskerislandintegration.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.islandkit.cards.core.R as CoreR
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.design.AppPalette
import pl.nes0x.taskerislandintegration.design.AppTheme
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EnglishUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Test fun offlineReviewSavesOnlyAfterConfirmationAndDoesNotPromiseDisplay() {
        fun clear() = composeRule.runOnIdle { IslandBridge.handle(composeRule.activity, mapOf("action" to "clear")) }
        clear()
        try {
            composeRule.onNodeWithText("Open builder").performClick()
            composeRule.onNodeWithText("Next").performClick()
            composeRule.onNodeWithText("Next").performClick()
            composeRule.onNodeWithTag("builder_inline_preview").performClick()
            composeRule.onNodeWithText("Check before adding").performClick()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.review_offline)).assertExists()
            composeRule.runOnIdle { assertEquals(0, IslandStore.load(composeRule.activity, "item").size) }
            composeRule.onNodeWithText("Save in app").performClick()
            composeRule.onNodeWithText("Feedback (", substring = true).performClick()
            composeRule.onNodeWithText("Recent results").assertExists()
            composeRule.onNodeWithText("Saved in the app. Not sent.", substring = true).assertExists()
            composeRule.onNodeWithText("Sent to Essentials", substring = true).assertDoesNotExist()
            composeRule.runOnIdle { assertEquals(1, IslandStore.load(composeRule.activity, "item").size) }
        } finally {
            clear()
        }
    }

    @Test fun standaloneBuilderCanSaveTheLiteralPlaceholderButNotTheSample() {
        val key = "test_app_literal"
        try {
            composeRule.onNodeWithText("Open builder").performClick()
            composeRule.onNodeWithText("Element ID").performScrollTo().performTextReplacement(key)
            composeRule.onNodeWithText("Pill text").performScrollTo().performTextReplacement("%BATT%")
            composeRule.onNodeWithText("Export").performClick()
            composeRule.onNodeWithTag("builder_inline_preview").performClick()
            composeRule.onNodeWithText("Check before adding").performClick()
            composeRule.onNodeWithText("75%").assertExists()
            composeRule.onNodeWithText("Save anyway").performClick()
            composeRule.runOnIdle {
                assertEquals("%BATT%", IslandStore.load(composeRule.activity, "item").single { it["key"] == key }["text"])
            }
        } finally {
            composeRule.runOnIdle { IslandBridge.handle(composeRule.activity, mapOf("action" to "remove", "key" to key)) }
        }
    }

    @Test fun missingHostShowsInstallationBeforeSetupSteps() {
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.essentials_not_found)).assertExists()
        composeRule.onNodeWithText("In Essentials, open", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Open builder").assertExists()
    }

    @Test
    fun settingsCategoriesAreLocalized() {
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.onNodeWithText("App theme").assertExists()
        composeRule.onNodeWithText("Back to settings").performClick()
        composeRule.onNodeWithText("Access and integration").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithText("API token").assertExists()
    }

    @Test fun paletteAndLightModeAreSavedSeparately() {
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.onNodeWithText("Ocean").performScrollTo().performClick()
        composeRule.onNodeWithText("Light").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(AppPalette.OCEAN, IslandStore.palette(composeRule.activity))
            assertEquals(AppTheme.LIGHT, IslandStore.theme(composeRule.activity))
        }
    }

    @Test fun customAppPaletteIsSavedAndRemainsOpaque() {
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.onNodeWithText("Custom").performScrollTo().performClick()
        composeRule.onNode(hasText("HEX color") and hasSetTextAction()).performScrollTo().performTextReplacement("#AF125C")
        composeRule.onNodeWithText("Use color").performClick()
        composeRule.runOnIdle {
            assertEquals(AppPalette.CUSTOM, IslandStore.palette(composeRule.activity))
            assertEquals("#AF125C", IslandStore.customPaletteColor(composeRule.activity))
        }
    }

    @Test
    fun englishBriefTemplate() {
        composeRule.onNodeWithText("Open builder").performClick()
        composeRule.onNodeWithText("Start with a template").performScrollTo().performClick()
        composeRule.onNodeWithText("Brief cards").performClick()
        composeRule.onNodeWithText("Checklist buttons").performScrollTo().performClick()
        composeRule.onNode(hasText("Today") and hasSetTextAction()).assertExists()
        composeRule.onNodeWithText("Next").performClick()
        val otherSection = composeRule.activity.getString(CoreR.string.builder_update_item)
        composeRule.onNodeWithText(otherSection).assertExists()
        composeRule.onNodeWithText("Page shown when opening the card").performScrollTo().performClick()
        composeRule.onNodeWithTag("builder_options_back").assertIsDisplayed()
        composeRule.onNodeWithText(otherSection).assertDoesNotExist()
        composeRule.onNodeWithText("Buttons").assertExists()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithTag("builder_preview_brief_card").performScrollTo().performClick()
        composeRule.onNodeWithText("Refresh").assertExists()
    }

    @Test fun editingOrCancellingTokenRotationLeavesExistingActionsAuthorized() {
        val original = IslandStore.token(composeRule.activity)
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Access and integration").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithText(original).assertDoesNotExist()
        composeRule.onNodeWithText("Show or change token").performScrollTo().performClick()
        composeRule.onNodeWithText("Token").performTextReplacement("edited")
        assertEquals(original, IslandStore.token(composeRule.activity))
        composeRule.onNodeWithText("Cancel").performScrollTo().performClick()
        composeRule.onNodeWithText("Generate a new token").performScrollTo().performClick()
        composeRule.onNodeWithText("Change the token?").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(original, IslandStore.token(composeRule.activity))
    }
}
