package pl.nes0x.taskerislandintergration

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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PluginEditorTest {
    @get:Rule val ui = createAndroidComposeRule<EditBrief>()

    @Test fun saveReturnsBriefToHost() {
        val editor = shadowOf(ui.activity)
        editor.setCallingPackage("net.dinglisch.android.taskerm")
        ui.onNodeWithText("Next: options").performClick()
        ui.onNodeWithText("Next: export").performClick()
        ui.onNodeWithText("Save in Tasker").performClick()
        ui.waitForIdle()
        assertEquals(Activity.RESULT_OK, editor.resultCode)
        assertEquals(TaskerBlock.Brief, PluginProtocol.read(editor.resultIntent!!)!!.first)
    }

    @Test fun nonTaskerCallerCannotReceiveToken() {
        val editor = shadowOf(ui.activity)
        editor.setCallingPackage("example.untrusted")
        ui.onNodeWithText("Next: options").performClick()
        ui.onNodeWithText("Next: export").performClick()
        ui.onNodeWithText("Save in Tasker").performClick()
        ui.waitForIdle()
        assertEquals(Activity.RESULT_CANCELED, editor.resultCode)
        assertNull(editor.resultIntent)
    }
}
