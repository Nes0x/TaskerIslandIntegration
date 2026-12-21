package pl.nes0x.taskerislandintegration

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.EditIslandAction

class BuilderSwipeTargetTest {
    @Test fun onlyLongDominantHorizontalSwipesChangeSteps() {
        assertNull(builderSwipeTarget(-63f, 0f, 64f, 0, 2, rtl = false))
        assertNull(builderSwipeTarget(-100f, 70f, 64f, 0, 2, rtl = false))
        assertNull(builderSwipeTarget(0f, 200f, 64f, 0, 2, rtl = false))
        assertEquals(2, builderSwipeTarget(-100f, 20f, 64f, 0, 2, rtl = false))
        assertEquals(0, builderSwipeTarget(100f, 20f, 64f, 0, 2, rtl = false))
    }

    @Test fun previewRequiresAVerticalSwipeInTheDirectionThatChangesItsState() {
        assertTrue(changesBuilderPreview(8f, 64f, 48f, expanded = false))
        assertTrue(changesBuilderPreview(8f, -64f, 48f, expanded = true))
        assertTrue(!changesBuilderPreview(0f, 47f, 48f, expanded = false))
        assertTrue(!changesBuilderPreview(50f, 64f, 48f, expanded = false))
        assertTrue(!changesBuilderPreview(0f, 64f, 48f, expanded = true))
        assertTrue(!changesBuilderPreview(0f, -64f, 48f, expanded = false))
    }

    @Test fun expandedPreviewKeepsSlowDragsForScrollableContent() {
        assertTrue(collapsesExpandedBuilderPreview(0f, -72f, 48f, 600, 500f, scrollable = false))
        assertTrue(collapsesExpandedBuilderPreview(0f, -72f, 48f, 120, 500f, scrollable = true))
        assertTrue(!collapsesExpandedBuilderPreview(0f, -72f, 48f, 600, 500f, scrollable = true))
        assertTrue(!collapsesExpandedBuilderPreview(0f, -72f, 48f, 200, 500f, scrollable = true))
        assertTrue(!collapsesExpandedBuilderPreview(60f, -72f, 48f, 90, 500f, scrollable = true))
        assertTrue(!collapsesExpandedBuilderPreview(0f, 72f, 48f, 90, 500f, scrollable = false))
    }

    @Test fun swipesFollowReadingDirectionAndNeverWrap() {
        assertEquals(2, builderSwipeTarget(100f, 0f, 64f, 0, 2, rtl = true))
        assertEquals(0, builderSwipeTarget(-100f, 0f, 64f, 0, 2, rtl = true))
        assertNull(builderSwipeTarget(100f, 0f, 64f, null, 2, rtl = false))
        assertNull(builderSwipeTarget(-100f, 0f, 64f, 0, null, rtl = false))
        assertNull(builderSwipeTarget(100f, 0f, 64f, 0, null, rtl = true))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuilderStepSwipeTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    private fun form() = ui.onNodeWithTag("builder_form")
    private fun formSwipe(forward: Boolean) = form().performTouchInput {
        val near = 8.dp.toPx()
        val far = width - near
        val y = height * 0.4f
        swipe(Offset(if (forward) far else near, y), Offset(if (forward) near else far, y))
    }

    @Test fun swipesCanStartOnTheClickablePreviewAndFooter() {
        ui.onNodeWithTag("builder_inline_preview").performTouchInput { swipeLeft() }
        ui.onNodeWithText("Options").assertIsSelected()
        ui.onNodeWithTag("builder_preview_details").assertDoesNotExist()
        ui.onNodeWithTag("builder_footer").performTouchInput { swipeRight() }
        ui.onNodeWithText("Basics").assertIsSelected()
    }

    @Test fun verticalSwipesOnThePreviewHeaderExpandAndCollapseOneTime() {
        val preview = ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        val details = ui.onNodeWithTag("builder_preview_details")
        fun drag(distance: Int) = preview.performTouchInput {
            val start = Offset(centerX, centerY)
            swipe(start, start + Offset(0f, distance.dp.toPx()))
        }

        drag(-64)
        details.assertDoesNotExist()
        drag(32)
        details.assertDoesNotExist()
        drag(64)
        details.assertIsDisplayed()
        // The same swipe must not toggle the already-expanded preview back.
        drag(64)
        details.assertIsDisplayed()
        drag(-64)
        details.assertDoesNotExist()
        ui.onNodeWithText("Basics").assertIsSelected()
    }

    @Test fun draggingUpFromTheTestButtonCollapsesAShortPreviewWithoutOpeningTheTest() {
        ui.onNodeWithTag("builder_inline_preview").performClick()
        val preview = ui.onNodeWithTag("builder_preview_details").assertIsDisplayed()
        ui.onNodeWithText("Check before adding").performTouchInput {
            val start = Offset(centerX, centerY)
            swipe(start, start - Offset(0f, 64.dp.toPx()), durationMillis = 480)
        }
        preview.assertDoesNotExist()
        ui.onNode(isDialog()).assertDoesNotExist()
        ui.onNodeWithText("Basics").assertIsSelected()
    }

    @Test fun aTallPreviewScrollsWithASlowDragAndCollapsesWithAQuickSwipe() {
        fun click(label: String) = ui.onNodeWithText(label).performScrollTo().performClick()
        click("More ways to start")
        click("Import JSON")
        val rows = (1..18).joinToString(",") { """{"label":"Row $it","value":"Plenty of content"}""" }
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"item","text":"Card","expanded":true,"exp_title":"Details","exp_rows":[$rows]}""",
        )
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithTag("builder_inline_preview").performClick()
        val preview = ui.onNodeWithTag("builder_preview_details")
        val content = ui.onNodeWithTag("builder_preview_scroll").assertIsDisplayed()
        val range = content.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(range.maxValue() > 0)

        fun drag(duration: Long) = content.performTouchInput {
            val start = Offset(centerX, height * 0.75f)
            swipe(start, start - Offset(0f, 72.dp.toPx()), durationMillis = duration)
        }
        drag(720)
        preview.assertIsDisplayed()
        assertTrue(content.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value() > 0)
        drag(96)
        preview.assertDoesNotExist()
        ui.onNode(isDialog()).assertDoesNotExist()
    }

    @Test fun swipingUsesExistingStepsWithoutWrapping() {
        ui.onNodeWithText("Basics").assertIsSelected()
        formSwipe(forward = false)
        ui.onNodeWithText("Basics").assertIsSelected()
        formSwipe(forward = true)
        ui.onNodeWithText("Options").assertIsSelected()
        formSwipe(forward = true)
        ui.onNodeWithText("Export").assertIsSelected()
        formSwipe(forward = true)
        ui.onNodeWithText("Export").assertIsSelected()
        formSwipe(forward = false)
        ui.onNodeWithText("Options").assertIsSelected()
    }

    @Test fun verticalDragScrollsAndSwipingFromATextFieldPreservesTheDraft() {
        form().performTouchInput {
            val x = centerX
            swipe(Offset(x, height * 0.8f), Offset(x, height * 0.2f))
        }
        val scroll = form().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(scroll.value() > 0)
        ui.onNodeWithText("Basics").assertIsSelected()

        val text = ui.onNode(hasText("Pill text") and hasSetTextAction()).performScrollTo()
        text.performTextInput("Keep this draft")
        text.performTouchInput { swipeLeft() }
        ui.onNodeWithText("Options").assertIsSelected()
        formSwipe(forward = false)
        ui.onNodeWithText("Basics").assertIsSelected()
        ui.onNode(hasText("Keep this draft") and hasSetTextAction()).assertExists()
    }
}
