package pl.nes0x.taskerislandintegration.builder

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import java.io.File
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.design.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintergration.EditIslandAction

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pl-w390dp-h844dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LocalBuilderRenderTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()
    private fun capture(name: String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val root = ui.activity.window.decorView
            val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            val file = File("build/views/$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    @Test fun light() {
        ui.runOnIdle { IslandStore.setTheme(ui.activity, AppTheme.LIGHT) }
        ui.activityRule.scenario.recreate()
        capture("content")
        ui.onNodeWithText("Opcje").performClick()
        capture("options")
        ui.onNodeWithText("Eksport").performClick()
        ui.onNodeWithTag("builder_inline_preview").performClick()
        capture("export")
    }
    @Test @Config(qualifiers = "pl-w320dp-h568dp-night-mdpi")
    fun narrow() {
        ui.runOnIdle { IslandStore.setTheme(ui.activity, AppTheme.DARK) }
        ui.activityRule.scenario.recreate()
        capture("narrow")
        ui.onNodeWithText("Opcje").performClick()
        capture("narrow-options")
    }
}
