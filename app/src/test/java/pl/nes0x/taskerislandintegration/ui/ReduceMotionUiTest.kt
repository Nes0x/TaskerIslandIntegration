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
import pl.nes0x.taskerislandintegration.island.model.Pill
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReduceMotionUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun reduceMotionPersistsAndDoesNotInterruptTheBuilder() {
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Appearance").performScrollTo().performClick()
        val toggle = ui.onNode(hasText("Reduce motion") and hasClickAction())
        toggle.performScrollTo().assertIsOff().performClick().assertIsOn()
        ui.runOnIdle { assertTrue(IslandStore.reduceMotion(ui.activity)) }

        ui.activityRule.scenario.recreate()
        toggle.performScrollTo().assertIsOn()

        ui.onNodeWithText("Builder").performClick()
        ui.onNode(hasText("Pill text") and hasSetTextAction()).performScrollTo().performTextReplacement("Draft")
        ui.onNodeWithText("Options").performClick().assertIsSelected()
        ui.onNodeWithText("Basics").performClick().assertIsSelected()
        ui.onNode(hasText("Draft") and hasSetTextAction()).assertExists()
    }
}
