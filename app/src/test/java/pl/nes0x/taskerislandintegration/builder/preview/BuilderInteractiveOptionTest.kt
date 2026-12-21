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
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.EditIslandAction

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuilderInteractiveOptionTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    @Test fun anOptionCanBeToggledInTheExpandedPreviewWithoutChangingTheDraftOrPublishing() {
        val context = ui.activity
        val beforeEntries = ui.runOnIdle { IslandStore.load(context, "option") }
        val beforeVersion = ui.runOnIdle { IslandBridge.version }
        ui.onNodeWithText("More ways to start").performScrollTo().performClick()
        ui.onNodeWithText("Import JSON").performScrollTo().performClick()
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"option","key":"demo","title":"Sample switch","checked":false}""",
        )
        ui.onNodeWithText("Import").performClick()
        val header = ui.onNodeWithTag("builder_inline_preview")
        val sample = ui.onNodeWithTag("builder_preview_option_switch", useUnmergedTree = true)
        sample.assertHasNoClickAction()

        header.performClick()
        sample.performScrollTo().assertIsOff().performClick().assertIsOn()
        sample.performClick().assertIsOff()
        sample.performClick().assertIsOn()
        ui.onNode(isDialog()).assertDoesNotExist()

        header.performClick()
        header.performClick()
        sample.performScrollTo().assertIsOff()
        ui.runOnIdle {
            assertEquals(beforeEntries, IslandStore.load(context, "option"))
            assertEquals(beforeVersion, IslandBridge.version)
        }
    }
}
