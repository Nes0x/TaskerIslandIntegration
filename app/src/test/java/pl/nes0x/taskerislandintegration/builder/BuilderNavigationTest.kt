package pl.nes0x.taskerislandintegration.builder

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
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.EditIslandAction

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuilderNavigationTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    @Test
    @Config(qualifiers = "en-w320dp-h568dp-night")
    fun openingANarrowEditorShowsTheBeginningOfTheForm() {
        val form = ui.onNodeWithTag("builder_form").fetchSemanticsNode()
        assertEquals(0f, form.config[SemanticsProperties.VerticalScrollAxisRange].value(), 0.1f)
        ui.onNodeWithText("Pill").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-w320dp-h360dp-night")
    fun shortEditorLeavesRoomForTheFormAndDock() {
        val form = ui.onNodeWithTag("builder_form").assertIsDisplayed().getUnclippedBoundsInRoot()
        val dock = ui.onNodeWithTag("builder_footer").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(form.bottom > form.top)
        assertTrue(form.bottom <= dock.top)
        ui.onNodeWithText("Options").assertIsDisplayed().performClick()
        ui.onNodeWithText("Next").assertIsDisplayed()
    }

    @Test fun dockTestOpensReviewWithoutPublishingOrLeavingTheDraft() {
        val before = ui.runOnIdle { IslandBridge.version }
        ui.onNodeWithTag("builder_test").assertIsDisplayed().performClick()
        ui.onNode(isDialog()).assertExists()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        ui.runOnIdle { assertEquals(before, IslandBridge.version) }
    }

    @Test fun previewUsesTheWholeTapTargetAndExpandsInPlace() {
        val preview = ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        preview.assertContentDescriptionEquals("Preview")
        val targetBounds = preview.getUnclippedBoundsInRoot()
        val pill = ui.onNodeWithTag("builder_preview_pill", useUnmergedTree = true)
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(pill.left >= targetBounds.left && pill.right <= targetBounds.right)
        assertTrue(targetBounds.bottom - targetBounds.top >= 48.dp)

        preview.performClick()
        ui.onNodeWithTag("builder_test").assertIsDisplayed().assertIsEnabled()
        ui.onNodeWithTag("builder_preview_details").assertIsDisplayed()
        ui.onNode(isDialog()).assertDoesNotExist()
        ui.onNodeWithText("Check before adding").assertDoesNotExist()
    }

    @Test fun reviewingBlankDefaultPillShowsItOnceAndKeepsOtherLivePills() {
        val context = ui.activity
        val peerKey = "preview_peer"
        val preview = ui.onNodeWithTag("builder_inline_preview")
        val details = hasAnyAncestor(hasTestTag("builder_preview_details"))
        fun draftDots() = ui.onAllNodes(hasText("•") and details, useUnmergedTree = true)

        try {
            preview.performClick()
            draftDots().assertCountEquals(1)
            ui.onNodeWithTag("builder_test").performClick()
            ui.onNodeWithText(context.getString(R.string.review_save)).performClick()
            ui.onNode(isDialog()).assertDoesNotExist()
            ui.runOnIdle {
                assertTrue(IslandStore.load(context, "item").any { it["key"] == "default" })
            }
            draftDots().assertCountEquals(1)

            ui.runOnIdle {
                IslandBridge.handle(context, mapOf("kind" to "item", "key" to peerKey, "text" to "Peer"))
            }
            ui.onNode(hasText("Peer") and details, useUnmergedTree = true).assertIsDisplayed()
            draftDots().assertCountEquals(1)
        } finally {
            ui.runOnIdle {
                listOf("default", peerKey).forEach { key ->
                    IslandBridge.handle(context, mapOf("action" to "remove", "kind" to "item", "key" to key))
                }
            }
        }
    }

    @Test fun blankPillStaysLandscapeInBothPreviewSizes() {
        val pill = ui.onNodeWithTag("builder_preview_pill", useUnmergedTree = true)
        val compact = pill.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(compact.right - compact.left > compact.bottom - compact.top)

        ui.onNodeWithTag("builder_inline_preview").performClick()
        val expanded = pill.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertEquals(compact.right - compact.left, expanded.right - expanded.left)
        assertEquals(compact.bottom - compact.top, expanded.bottom - expanded.top)
    }

    @Test fun capsuleStyleIsALocalPreviewChoice() {
        val before = ui.runOnIdle { IslandBridge.version }
        val header = ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        header.performClick()
        val toggle = ui.onNodeWithTag("builder_preview_capsule_toggle", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val capsule = ui.onNodeWithTag("builder_preview_capsule_style", useUnmergedTree = true)
        capsule.assertDoesNotExist()
        toggle.performClick()
        capsule.assertIsDisplayed()
        header.performClick()
        capsule.assertIsDisplayed()
        ui.runOnIdle {
            assertTrue(IslandStore.previewCapsules(ui.activity))
            assertEquals(before, IslandBridge.version)
        }
    }

    @Test fun previewStaysPinnedWhileTheFormScrollsAndExpansionPersistsAcrossSteps() {
        val preview = ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        val details = ui.onNodeWithTag("builder_preview_details")
        val before = preview.getUnclippedBoundsInRoot()
        ui.onNode(hasText("Pill text") and hasSetTextAction()).performScrollTo().assertIsDisplayed()

        val form = ui.onNodeWithTag("builder_form").fetchSemanticsNode()
        assertTrue(form.config[SemanticsProperties.VerticalScrollAxisRange].value() > 0f)
        assertEquals(before, preview.assertIsDisplayed().getUnclippedBoundsInRoot())
        preview.performClick()
        details.assertIsDisplayed()
        ui.onNodeWithText("Options").performClick()
        details.assertIsDisplayed()
        preview.performClick()
        details.assertDoesNotExist()
        ui.onNodeWithText("Export").performClick()
        preview.assertIsDisplayed()
        details.assertDoesNotExist()
    }

    @Test fun floatingNavigationKeepsStepsAndActionsReachableOnANarrowScreen() {
        val top = hasAnyAncestor(hasTestTag("builder_top_navigation"))
        val footer = hasAnyAncestor(hasTestTag("builder_footer"))
        fun step(label: String) = ui.onNode(top and hasText(label))
        fun action(label: String) = ui.onNode(footer and hasText(label))

        val topBar = ui.onNodeWithTag("builder_top_navigation").assertIsDisplayed().getUnclippedBoundsInRoot()
        val bottomBar = ui.onNodeWithTag("builder_footer").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(topBar.left > 0.dp)
        val stepBar = ui.onNodeWithTag("builder_step_navigation").assertIsDisplayed().getUnclippedBoundsInRoot()
        val previewBar = ui.onNodeWithTag("builder_preview_panel").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue((previewBar.top - stepBar.bottom).value in 4f..8f)
        val screen = ui.onNodeWithTag("builder_screen").getUnclippedBoundsInRoot()
        val leftMargin = bottomBar.left - screen.left
        val rightMargin = screen.right - bottomBar.right
        assertTrue(leftMargin.value >= 16f)
        assertTrue(kotlin.math.abs((leftMargin - rightMargin).value) <= 1f)
        assertEquals(screen.bottom, bottomBar.bottom)
        assertTrue(topBar.bottom < bottomBar.top)

        step("Content").assertIsDisplayed().assertIsSelected()
        step("Options").assertIsDisplayed().assertIsNotSelected()
        step("Export").assertIsDisplayed().assertIsNotSelected()
        ui.onNode(top and hasTestTag("builder_inline_preview")).assertIsDisplayed()
        ui.onNode(top and hasText("Feedback (", substring = true)).assertIsDisplayed()
        action("Check before adding").assertDoesNotExist()
        action("Next").performClick()
        step("Options").assertIsSelected()
        ui.onNode(footer and hasContentDescription("Back")).assertIsDisplayed().performClick()
        step("Content").assertIsSelected()
        step("Export").performClick().assertIsSelected()
        action("Save in Tasker").assertIsDisplayed()
        ui.onNodeWithTag("builder_inline_preview").performClick()
        ui.onNode(top and hasText("Check before adding")).assertDoesNotExist()
        ui.onNode(footer and hasTestTag("builder_test")).assertIsDisplayed().performClick()
        ui.onNode(isDialog()).assertExists()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithTag("builder_preview_details").assertIsDisplayed()
    }
}
