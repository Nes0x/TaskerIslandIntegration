package pl.nes0x.taskerislandintegration.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WhatsNewUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun updateShowsOnceAndAboutReopensHighlights() {
        val activity = ui.activity
        ui.runOnIdle {
            activity.getSharedPreferences("whats_new", Context.MODE_PRIVATE).edit().clear().apply()
            WhatsNewState.record(activity, WhatsNewVersion("1.6.0", 10L))
            val packageInfo = shadowOf(activity.packageManager).getInternalMutablePackageInfo(activity.packageName)
            packageInfo.versionName = "1.7.0"
            packageInfo.setLongVersionCode(11L)
            packageInfo.firstInstallTime = 100L
            packageInfo.lastUpdateTime = 200L
        }
        ui.activityRule.scenario.recreate()

        ui.onNodeWithText("Version 1.7.0").assertIsDisplayed()
        ui.onNodeWithText("Clearer supported options").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Existing profiles").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Done").assertIsDisplayed().performClick()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("What's new").assertDoesNotExist()

        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("About").performScrollTo().performClick()
        ui.onNodeWithText("What's new").performScrollTo().performClick()
        ui.onNodeWithText("Version 1.7.0").assertIsDisplayed()
    }
}
