package pl.nes0x.taskerislandintegration

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.EditIslandAction

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuilderVisualAccuracyTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    private fun click(label: String) = ui.onNodeWithText(label).performScrollTo().performClick()

    private fun importBrief(shape: String) {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"brief","shape":"$shape","title":"Weather","subtitle":"Rain","trailing_text":"Now"}""",
        )
        ui.onNodeWithText("Import").performClick()
    }

    private fun previewBounds(text: String) = ui.onNode(
        hasText(text) and hasAnyAncestor(hasTestTag("builder_inline_preview")),
        useUnmergedTree = true,
    ).getUnclippedBoundsInRoot()

    @Test fun wideCardPreviewShowsSubtitleBesideTheTitle() {
        importBrief("wide")
        ui.onNodeWithText("Options").performClick()
        assertTrue(previewBounds("Weather").right < previewBounds("Rain").left)
    }

    @Test fun squareCardPreviewShowsTrailingTextAboveTheTitle() {
        importBrief("square")
        ui.onNodeWithText("Options").performClick()
        val title = previewBounds("Weather")
        assertTrue(previewBounds("Now").bottom < title.top)
        assertTrue(title.bottom < previewBounds("Rain").top)
    }

    @Test fun squareLayoutHintDoesNotAppearWithAWideCard() {
        importBrief("wide")
        ui.onNodeWithText("Options").performClick()
        click("Brief card")
        click("Brief card appearance")

        val hint = ui.activity.getString(R.string.brief_shape_pair_hint)
        ui.onNodeWithText(hint).assertDoesNotExist()
        click("Square")
        ui.onNodeWithText(hint).assertDoesNotExist()
        ui.onNodeWithText("Feedback (", substring = true).performClick()
        ui.onNodeWithText(hint).performScrollTo().assertIsDisplayed()
    }
}
