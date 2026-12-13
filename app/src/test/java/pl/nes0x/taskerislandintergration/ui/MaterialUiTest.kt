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
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun builderDraftSurvivesActivityRecreation() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Wybierz szablon").performScrollTo().performClick()
        composeRule.onNodeWithText("Szablony").assertExists()
        composeRule.onNodeWithText("Brief · przyciski").performScrollTo().performClick()
        composeRule.onNodeWithText("Dalej: opcje").performClick()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText("Przyciski").assertExists()
        composeRule.onNodeWithText("Dalej: eksport").performClick()
        composeRule.onNodeWithText("Odśwież").assertExists()
    }

    @Test
    fun sendToIslandButtonStaysAvailableAcrossBuilderSteps() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Wyślij aktualny element na wyspę").assertExists()
        composeRule.onNodeWithText("Dalej: opcje").performClick()
        composeRule.onNodeWithText("Wyślij aktualny element na wyspę").assertExists()
        composeRule.onNodeWithText("Dalej: eksport").performClick()
        composeRule.onNodeWithText("Wyślij aktualny element na wyspę").assertExists()
    }

    @Test
    fun briefTemplateFlowsFromBasicsToOptionsAndExport() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Wybierz szablon").performScrollTo().performClick()
        composeRule.onNodeWithText("Szablony").assertExists()
        composeRule.onNodeWithText("Brief · przyciski").performScrollTo().performClick()
        composeRule.onNodeWithText("Dzisiaj").assertExists()
        composeRule.onNodeWithText("Dalej: opcje").performClick()
        composeRule.onNodeWithText("Przyciski").assertExists()
        composeRule.onNodeWithText("Dalej: eksport").performClick()
        composeRule.onNodeWithText("Odśwież").assertExists()
        composeRule.onNodeWithText("Kopiuj do Taskera").performClick()
        composeRule.runOnIdle {
            val clipboard = composeRule.activity.getSystemService(ClipboardManager::class.java)
            val extra = clipboard.primaryClip!!.getItemAt(0).text.toString()
            assertTrue(extra.startsWith("json:"))
            val exported = parseConfiguration(extra.removePrefix("json:"))
            assertEquals("brief", exported["kind"])
            assertEquals("Dzisiaj", exported["title"])
            assertEquals(listOf("refresh", "done"), SurfaceButton.parse(exported.stringValue("exp_buttons")).map { it.identifier })
        }
    }

    @Test
    fun briefPageNavigationChangesOnlyTheCurrentPageInThePreview() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Wybierz szablon").performScrollTo().performClick()
        composeRule.onNodeWithText("Szablony").assertExists()
        composeRule.onNodeWithText("Brief · strony").performScrollTo().performClick()
        composeRule.onNodeWithText("Dalej: opcje").performClick()
        composeRule.onNodeWithText("Dalej: eksport").performClick()

        composeRule.onNodeWithText("Rano").assertExists()
        composeRule.onNodeWithText("Poprzednia").assertIsNotEnabled()
        composeRule.onNodeWithText("Następna").performScrollTo().performClick()
        composeRule.onNodeWithText("Po południu").assertExists()
        composeRule.onNodeWithText("Następna").assertIsNotEnabled()
        composeRule.onNodeWithText("page · callback · %value = 2").assertExists()
        composeRule.onNodeWithText("Poprzednia").performScrollTo().performClick()
        composeRule.onNodeWithText("Rano").assertExists()
    }
}
