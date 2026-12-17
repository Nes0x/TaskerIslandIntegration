package pl.nes0x.taskerislandintergration

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EnglishUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Test fun missingHostShowsInstallationBeforeSetupSteps() {
        composeRule.onNodeWithText("Install Essentials", substring = true).assertExists()
        composeRule.onNodeWithText("In Essentials, open", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Open builder").assertExists()
    }

    @Test
    fun settingsCategoriesAreLocalized() {
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.onNodeWithText("App theme").assertExists()
        composeRule.onNodeWithText("Back to settings").performClick()
        composeRule.onNodeWithText("Access and integration").performClick()
        composeRule.onNodeWithText("API token").assertExists()
    }

    @Test
    fun englishBriefTemplate() {
        composeRule.onNodeWithText("Open builder").performClick()
        composeRule.onNodeWithText("Start with a template").performScrollTo().performClick()
        composeRule.onNodeWithText("Brief · buttons").performScrollTo().performClick()
        composeRule.onNodeWithText("Today").assertExists()
        composeRule.onNodeWithText("Next: options").performClick()
        composeRule.onNodeWithText("Buttons").assertExists()
        composeRule.onNodeWithText("Next: export").performClick()
        composeRule.onNodeWithText("Refresh").assertExists()
    }

    @Test fun editingOrCancellingTokenRotationLeavesExistingActionsAuthorized() {
        val original = IslandStore.token(composeRule.activity)
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Access and integration").performClick()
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
