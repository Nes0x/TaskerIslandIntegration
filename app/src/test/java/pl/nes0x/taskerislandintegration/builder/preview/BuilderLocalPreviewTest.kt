package pl.nes0x.taskerislandintegration.builder.preview

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.taskerislandintergration.EditIslandAction

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuilderLocalPreviewTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    private fun loadPreview(json: String) {
        ui.onNodeWithText("More ways to start").performScrollTo().performClick()
        ui.onNodeWithText("Import JSON").performScrollTo().assertIsDisplayed().performClick()
        ui.onNode(isDialog()).assertExists()
        ui.onNodeWithTag("builder_json_input").assertExists().performTextReplacement(json)
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithTag("builder_inline_preview").performClick()
    }

    private fun feedback() = ui.onNodeWithTag("builder_compact_preview_result")

    @Test fun audioPanelCanBeHiddenShownAndTappedWithoutPublishing() {
        val before = ui.runOnIdle { IslandBridge.version }
        loadPreview("""{"kind":"attach","exp_title":"Audio sample","exp_body":"Sample lyrics"}""")
        val lyrics = ui.onNode(hasText("Sample lyrics") and hasAnyAncestor(hasTestTag("builder_preview_details")))
        lyrics.performScrollTo().assertIsDisplayed()

        val toggle = ui.onNodeWithTag("builder_preview_attachment_visibility")
        toggle.performScrollTo().performClick()
        lyrics.assertDoesNotExist()
        feedback().assertTextEquals("Audio panel hidden in preview")

        toggle.performScrollTo().performClick()
        lyrics.performScrollTo().assertIsDisplayed()
        feedback().assertTextEquals("Audio panel shown in preview")
        lyrics.performScrollTo().performTouchInput { click() }
        feedback().assertTextContains("Panel tapped", substring = true)
        ui.onNode(isDialog()).assertDoesNotExist()
        ui.runOnIdle { assertEquals(before, IslandBridge.version) }
    }

    @Test fun aBriefTapOverrideDoesNotOpenThePreviewPageOrPublish() {
        val before = ui.runOnIdle { IslandBridge.version }
        loadPreview("""{"kind":"brief","title":"Brief sample","page":true,"exp_title":"Page sample","card_tap":"callback"}""")
        ui.onNodeWithTag("builder_preview_brief_card").performScrollTo().performClick()
        ui.onNodeWithTag("builder_preview_brief_page").assertDoesNotExist()
        feedback().assertTextContains("Brief card tapped", substring = true)
        ui.runOnIdle { assertEquals(before, IslandBridge.version) }
    }

    @Test fun tappingALineDoesNotReportThePillTapAction() {
        val before = ui.runOnIdle { IslandBridge.version }
        loadPreview("""{"kind":"item","text":"Pill sample","line_start":"Line sample","peek":true,"tap":"ignore","expanded":true,"exp_title":"Details"}""")
        ui.onNode(hasAnyAncestor(hasTestTag("builder_preview_details")) and hasContentDescription("Line") and hasClickAction())
            .performScrollTo().performClick()
        feedback().assertTextEquals("Line · Tap: Opens the expanded view")
        ui.runOnIdle { assertEquals(before, IslandBridge.version) }
    }
}
