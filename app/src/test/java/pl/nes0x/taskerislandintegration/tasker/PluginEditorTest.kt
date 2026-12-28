package pl.nes0x.taskerislandintegration.tasker

import android.app.Activity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.EditIslandAction

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PluginEditorTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    @Test fun saveReturnsIslandActionToHost() = saveFrom(AutomationHosts.TASKER)
    @Test fun macroDroidCanSaveAnAction() = saveFrom(AutomationHosts.MACRODROID)
    @Test fun automateCanSaveAnAction() = saveFrom(AutomationHosts.AUTOMATE)

    private fun saveFrom(host: String) {
        val editor = shadowOf(ui.activity)
        editor.setCallingPackage(host)
        ui.onNodeWithText("Next").performClick()
        ui.onNodeWithText("Next").performClick()
        // The test rule creates the activity before Robolectric sets the caller.
        ui.onNodeWithText("Save in Tasker").performClick()
        ui.waitForIdle()
        assertEquals(Activity.RESULT_OK, editor.resultCode)
        assertEquals(TaskerBlock.IslandAction, PluginProtocol.read(editor.resultIntent!!)!!.first)
    }

    @Test fun untrustedCallerCannotReceiveToken() {
        val editor = shadowOf(ui.activity)
        editor.setCallingPackage("example.untrusted")
        ui.onNodeWithText("Next").performClick()
        ui.onNodeWithText("Next").performClick()
        ui.onNodeWithText("Save in Tasker").performClick()
        ui.waitForIdle()
        assertEquals(Activity.RESULT_CANCELED, editor.resultCode)
        assertNull(editor.resultIntent)
    }
}
