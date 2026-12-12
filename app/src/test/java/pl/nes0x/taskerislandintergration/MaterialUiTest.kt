package pl.nes0x.taskerislandintergration

import android.content.ClipboardManager
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pl")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaterialUiTest {
    @get:Rule
    val app = createAndroidComposeRule<MainActivity>()

    @Test
    fun builderDraftSurvivesActivityRecreation() {
        app.onNodeWithText("Otwórz kreator").performClick()
        app.onNodeWithText("Wybierz szablon").performScrollTo().performClick()
        app.onNodeWithText("Szablony").assertExists()
        app.onNodeWithText("Brief · przyciski").performScrollTo().performClick()
        app.onNodeWithText("Dalej: opcje").performClick()

        app.activityRule.scenario.recreate()

        app.onNodeWithText("Przyciski").assertExists()
        app.onNodeWithText("Dalej: eksport").performClick()
        app.onNodeWithText("Odśwież").assertExists()
    }

    @Test
    fun sendToIslandButtonStaysAvailableAcrossBuilderSteps() {
        app.onNodeWithText("Otwórz kreator").performClick()
        app.onNodeWithText("Wyślij aktualny element na wyspę").assertExists()
        app.onNodeWithText("Dalej: opcje").performClick()
        app.onNodeWithText("Wyślij aktualny element na wyspę").assertExists()
        app.onNodeWithText("Dalej: eksport").performClick()
        app.onNodeWithText("Wyślij aktualny element na wyspę").assertExists()
    }

    @Test
    fun briefTemplateFlowsFromBasicsToOptionsAndExport() {
        app.onNodeWithText("Otwórz kreator").performClick()
        app.onNodeWithText("Wybierz szablon").performScrollTo().performClick()
        app.onNodeWithText("Szablony").assertExists()
        app.onNodeWithText("Brief · przyciski").performScrollTo().performClick()
        app.onNodeWithText("Dzisiaj").assertExists()
        app.onNodeWithText("Dalej: opcje").performClick()
        app.onNodeWithText("Przyciski").assertExists()
        app.onNodeWithText("Dalej: eksport").performClick()
        app.onNodeWithText("Odśwież").assertExists()
        app.onNodeWithText("Kopiuj do Taskera").performClick()
        app.runOnIdle {
            val clipboard = app.activity.getSystemService(ClipboardManager::class.java)
            val extra = clipboard.primaryClip!!.getItemAt(0).text.toString()
            assertTrue(extra.startsWith("json:"))
            val exported = jsonToSpec(extra.removePrefix("json:"))
            assertEquals("brief", exported["kind"])
            assertEquals("Dzisiaj", exported["title"])
            assertEquals(listOf("refresh", "done"), SurfaceButton.parse(exported.s("exp_buttons")).map { it.id })
        }
    }

    @Test
    fun briefPageNavigationChangesOnlyTheCurrentPageInThePreview() {
        app.onNodeWithText("Otwórz kreator").performClick()
        app.onNodeWithText("Wybierz szablon").performScrollTo().performClick()
        app.onNodeWithText("Szablony").assertExists()
        app.onNodeWithText("Brief · strony").performScrollTo().performClick()
        app.onNodeWithText("Dalej: opcje").performClick()
        app.onNodeWithText("Dalej: eksport").performClick()

        app.onNodeWithText("Rano").assertExists()
        app.onNodeWithText("Poprzednia").assertIsNotEnabled()
        app.onNodeWithText("Następna").performScrollTo().performClick()
        app.onNodeWithText("Po południu").assertExists()
        app.onNodeWithText("Następna").assertIsNotEnabled()
        app.onNodeWithText("page · callback · %value = 2").assertExists()
        app.onNodeWithText("Poprzednia").performScrollTo().performClick()
        app.onNodeWithText("Rano").assertExists()
    }
}
