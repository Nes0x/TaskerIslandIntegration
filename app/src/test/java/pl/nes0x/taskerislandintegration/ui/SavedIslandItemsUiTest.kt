package pl.nes0x.taskerislandintegration.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SavedIslandItemsUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun removingOneOfTwoKindsWithTheSameIdKeepsTheOtherRow() {
        ui.runOnIdle {
            IslandBridge.handle(ui.activity, mapOf("kind" to "item", "key" to "sample", "text" to "Test pill"))
            IslandBridge.handle(ui.activity, mapOf("kind" to "brief", "key" to "sample", "title" to "Test card"))
        }
        scrollTo("Test card")
        scrollTo("Test pill")
        ui.onNode(hasText("Remove") and hasAnyAncestor(hasTestTag("entry:item:0:sample"))).performClick()
        ui.onNode(hasText("Remove") and hasAnyAncestor(isDialog())).performClick()
        closeResult()
        scrollTo("Test card")
        ui.onNodeWithText("Test pill").assertDoesNotExist()
        ui.runOnIdle { assertTrue(IslandStore.load(ui.activity, "item").isEmpty()) }
    }

    @Test fun clearingTheListWorksWithReducedMotion() {
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Appearance").performScrollTo().performClick()
        val reduceMotion = ui.onNode(hasText("Reduce motion") and hasClickAction()).performScrollTo()
        if (!IslandStore.reduceMotion(ui.activity)) reduceMotion.performClick()
        reduceMotion.assertIsOn()
        ui.onNodeWithText("Island").performClick()
        ui.runOnIdle {
            IslandBridge.handle(ui.activity, mapOf("kind" to "item", "key" to "sample", "text" to "Test pill"))
        }
        scrollTo("Remove all elements").performClick()
        ui.onNode(hasText("Remove") and hasAnyAncestor(isDialog())).performClick()
        closeResult()
        scrollTo(ui.activity.getString(R.string.main_saved_items_empty)).assertIsDisplayed()
        ui.runOnIdle { assertTrue(IslandStore.load(ui.activity, "item").isEmpty()) }
    }

    private fun closeResult() {
        ui.onNodeWithText(ui.activity.getString(KitR.string.inline_close_573daf18)).performClick()
    }

    private fun scrollTo(label: String): SemanticsNodeInteraction {
        ui.onNodeWithTag("saved_island_items").performScrollToNode(hasText(label))
        return ui.onNodeWithText(label)
    }
}
