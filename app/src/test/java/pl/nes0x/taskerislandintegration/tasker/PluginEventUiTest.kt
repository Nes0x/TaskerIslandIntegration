package pl.nes0x.taskerislandintegration.tasker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.EditAnyEvent

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PluginEventUiTest {
    @get:Rule val ui = createAndroidComposeRule<EditAnyEvent>()

    @Test fun eventKeyFilterShowsAndClearsCharacterLimitError() {
        ui.onNodeWithText("Filters").performClick()
        val key = ui.onNodeWithText("Element ID")
        key.performTextReplacement("x".repeat(41))
        ui.onNodeWithText("Filters").performClick()
        ui.onNodeWithText("Element ID · Use no more than 40 characters.").assertExists()
        ui.onNodeWithText("Filters").performClick()
        ui.onNodeWithText("Save in Tasker").assertIsNotEnabled()
        key.performTextReplacement("x".repeat(40))
        ui.onNodeWithText("Use no more than 40 characters.", substring = true).assertDoesNotExist()
        ui.onNodeWithText("Save in Tasker").assertIsEnabled()
    }

    @Test fun filtersFollowTheSelectedEventAndKeepConflictingValuesEditable() {
        ui.onNodeWithText("Element ID").assertDoesNotExist()
        ui.onNodeWithText("Any event").performClick()
        ui.onNodeWithText("Button pressed").performClick()
        ui.onNodeWithText("Filters").performClick()
        ui.onNodeWithText("Button ID").performTextInput("refresh")
        ui.onNodeWithText("Button pressed").performClick()
        ui.onNodeWithText("Long press").performClick()
        ui.onNodeWithText("A filter does not match", substring = true).assertExists()
        ui.onNodeWithText("refresh").performTextClearance()
        ui.onNodeWithText("A filter does not match", substring = true).assertDoesNotExist()
        ui.onNodeWithText("Button or switch ID").assertDoesNotExist()
        ui.onNodeWithText("Element type").assertDoesNotExist()
    }

    @Test fun taskVariableHelpListsTheActualPluginVariables() {
        ui.onNodeWithText("%ti_gesture", substring = true).assertDoesNotExist()
        ui.onNodeWithContentDescription("Help for Task variables").performClick()
        for (name in listOf("kind", "key", "gesture", "id", "value", "data")) {
            ui.onNodeWithText("%ti_$name", substring = true).assertExists()
        }
    }
}
