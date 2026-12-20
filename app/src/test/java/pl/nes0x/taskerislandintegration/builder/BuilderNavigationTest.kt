package pl.nes0x.taskerislandintegration

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.EditIslandAction

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuilderNavigationTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    @Test fun previewCaptionSitsInsideTheRoundedTapTargetAndStillOpensThePreview() {
        val preview = ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        val caption = ui.onNode(
            hasText(ui.activity.getString(R.string.preview_approximate)) and
                hasAnyAncestor(hasTestTag("builder_inline_preview")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        val targetBounds = preview.getUnclippedBoundsInRoot()
        val captionBounds = caption.getUnclippedBoundsInRoot()
        assertTrue(captionBounds.left > targetBounds.left)
        assertTrue(captionBounds.top > targetBounds.top)

        preview.performClick()
        ui.onNodeWithText(ui.activity.getString(R.string.inline_live_preview_approximate_bcee1a01)).assertIsDisplayed()
    }

    @Test fun previewStaysPinnedWhileTheFormScrollsAndCanBeHiddenAcrossSteps() {
        val preview = ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        val before = preview.getUnclippedBoundsInRoot()
        ui.onNode(hasText("Pill text") and hasSetTextAction()).performScrollTo().assertIsDisplayed()

        val form = ui.onNodeWithTag("builder_form").fetchSemanticsNode()
        assertTrue(form.config[SemanticsProperties.VerticalScrollAxisRange].value() > 0f)
        assertEquals(before, preview.assertIsDisplayed().getUnclippedBoundsInRoot())
        preview.performClick()
        ui.onNodeWithText(ui.activity.getString(R.string.inline_live_preview_approximate_bcee1a01)).assertIsDisplayed()
        ui.onNodeWithText("Close").performClick()

        ui.onNodeWithContentDescription("Hide mini preview").assertIsDisplayed().performClick()
        preview.assertDoesNotExist()
        ui.onNodeWithText("Options").performClick()
        preview.assertDoesNotExist()
        ui.onNodeWithText("Preview").performClick()
        ui.onNodeWithText(ui.activity.getString(R.string.inline_live_preview_approximate_bcee1a01)).assertIsDisplayed()
        ui.onNodeWithText("Close").performClick()

        ui.onNodeWithContentDescription("Show mini preview").assertIsDisplayed().performClick()
        preview.assertIsDisplayed()
        ui.onNodeWithText("Export").performClick()
        preview.assertIsDisplayed()
    }

    @Test fun floatingNavigationKeepsStepsAndActionsReachableOnANarrowScreen() {
        val top = hasAnyAncestor(hasTestTag("builder_top_navigation"))
        val footer = hasAnyAncestor(hasTestTag("builder_footer"))
        fun step(label: String) = ui.onNode(top and hasText(label))
        fun action(label: String) = ui.onNode(footer and hasText(label))

        val topBar = ui.onNodeWithTag("builder_top_navigation").assertIsDisplayed().getUnclippedBoundsInRoot()
        val bottomBar = ui.onNodeWithTag("builder_footer").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(topBar.left > 0.dp)
        assertTrue(bottomBar.left > 0.dp)
        assertTrue(topBar.bottom < bottomBar.top)

        step("Basics").assertIsDisplayed().assertIsSelected()
        step("Options").assertIsDisplayed().assertIsNotSelected()
        step("Export").assertIsDisplayed().assertIsNotSelected()
        step("Preview").assertIsDisplayed()
        ui.onNode(top and hasText("Feedback (", substring = true)).assertIsDisplayed()
        assertTrue(
            action("Check before adding").assertIsDisplayed().getUnclippedBoundsInRoot().bottom <
                action("Next: options").assertIsDisplayed().getUnclippedBoundsInRoot().top
        )
        action("Next: options").performClick()
        step("Options").assertIsSelected()
        action("Back").assertIsDisplayed().performClick()
        step("Basics").assertIsSelected()
        step("Export").performClick().assertIsSelected()
        action("Save in Tasker").assertIsDisplayed()
        action("Check before adding").assertIsDisplayed()
    }
}
