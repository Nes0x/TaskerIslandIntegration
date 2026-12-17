package pl.nes0x.taskerislandintergration

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PluginEventUiTest {
    @get:Rule val ui = createAndroidComposeRule<EditAnyEvent>()

    @Test fun eventKeyFilterShowsAndClearsCharacterLimitError() {
        val key = ui.onNodeWithText("Key")
        key.performTextReplacement("x".repeat(41))
        ui.onNodeWithText("Maximum 40 characters.").assertExists()
        key.performTextReplacement("x".repeat(40))
        ui.onNodeWithText("Maximum 40 characters.").assertDoesNotExist()
        ui.onNodeWithText("Save in Tasker").assertIsEnabled()
    }
}
