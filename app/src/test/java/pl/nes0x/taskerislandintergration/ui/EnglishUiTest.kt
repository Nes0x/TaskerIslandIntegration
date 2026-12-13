package pl.nes0x.taskerislandintergration

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    @Test
    fun englishBriefTemplate() {
        app.onNodeWithText("Open builder").performClick()
        app.onNodeWithText("Choose a template").performScrollTo().performClick()
        app.onNodeWithText("Brief · buttons").performScrollTo().performClick()
        app.onNodeWithText("Today").assertExists()
        app.onNodeWithText("Next: options").performClick()
        app.onNodeWithText("Buttons").assertExists()
        app.onNodeWithText("Next: export").performClick()
        app.onNodeWithText("Refresh").assertExists()
    }
}
