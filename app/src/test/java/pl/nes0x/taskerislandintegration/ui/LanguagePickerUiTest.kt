package pl.nes0x.taskerislandintegration.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguagePickerUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun selectionAndRegionalSearch() {
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("App language").performClick()
        ui.onNode(hasText("English") and isSelected()).assertExists()
        ui.onNode(hasSetTextAction()).performTextInput("pt-PT")
        ui.onNodeWithText("Português (Portugal)").assertIsDisplayed()
        ui.onNodeWithText("Português (Brasil)").assertDoesNotExist()
    }
}
