package pl.nes0x.taskerislandintegration.ui

import android.content.ClipboardManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.events
import pl.nes0x.islandkit.cards.configuration.SurfaceButton
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pl")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaterialUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun horizontalSwipesEnterAndLeaveTheBuilder() {
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.onNodeWithTag("builder_form").assertIsDisplayed().performTouchInput { swipeRight() }
        composeRule.onNodeWithTag("main_navigation").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "pl-w320dp-h568dp-night")
    fun mainNavigationIsCenteredAndInsetWithoutABottomGap() {
        val bar = composeRule.onNodeWithTag("main_navigation")
        fun tab(label: String) = composeRule.onNode(hasText(label) and hasAnyAncestor(hasTestTag("main_navigation")))
        fun assertDockedNavigation() {
            val root = composeRule.onRoot().getUnclippedBoundsInRoot()
            val bounds = bar.assertIsDisplayed().getUnclippedBoundsInRoot()
            val leftMargin = bounds.left - root.left
            val rightMargin = root.right - bounds.right
            assertEquals(root.bottom, bounds.bottom)
            assertTrue(leftMargin.value >= 16f)
            assertTrue(kotlin.math.abs((leftMargin - rightMargin).value) <= 1f)
            for (label in listOf("Wyspa", "Kreator", "Ustawienia")) {
                assertTrue(tab(label).assertIsDisplayed().getUnclippedBoundsInRoot().bottom < bounds.bottom)
            }
        }
        assertDockedNavigation()
        tab("Wyspa").assertIsSelected()
        tab("Ustawienia").performClick().assertIsSelected()
        assertDockedNavigation()
        tab("Kreator").performClick()
        bar.assertDoesNotExist()
        composeRule.onNodeWithTag("builder_top_navigation").assertIsDisplayed()
        val footer = composeRule.onNodeWithTag("builder_footer").assertIsDisplayed().getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        assertEquals(root.bottom, footer.bottom)
        assertTrue((footer.left - root.left).value >= 16f)
        assertTrue(kotlin.math.abs(((footer.left - root.left) - (root.right - footer.right)).value) <= 1f)
        composeRule.onNodeWithContentDescription("Wyjdź z kreatora").performClick()
        assertDockedNavigation()
        tab("Wyspa").assertIsSelected()
    }

    @Test
    fun settingsShowOnlyTheSelectedCategory() {
        composeRule.onNodeWithText("Ustawienia").performClick()
        composeRule.onNodeWithText("Wygląd").assertExists()
        composeRule.onNodeWithText("Token API").assertDoesNotExist()
        composeRule.onNodeWithText("Dostęp i integracja").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Token API").assertExists()
        composeRule.onNodeWithText("Motyw aplikacji").assertDoesNotExist()
        composeRule.onNodeWithText("Wróć do ustawień").performClick()
        composeRule.onNodeWithText("Wygląd").performClick()
        composeRule.onNodeWithText("Motyw aplikacji").assertExists()
        composeRule.onNodeWithText("Token API").assertDoesNotExist()
    }

    @Test
    fun polishDiagnosticsExplainsWhereToPasteDataAndFindRecentEvents() {
        composeRule.onNodeWithText("Ustawienia").performClick()
        composeRule.onNodeWithText("Diagnostyka").performScrollTo().performClick()
        composeRule.onNodeWithText("Test z danymi JSON").assertExists()
        composeRule.onNodeWithText("Wklej JSON").assertExists()
        composeRule.onNodeWithText("Ostatnie eventy").assertExists()
    }

    @Test
    @Config(qualifiers = "en")
    fun englishDiagnosticsIdentifiesJsonAndRecentEvents() {
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Diagnostics").performScrollTo().performClick()
        composeRule.onNodeWithText("Test with JSON").assertExists()
        composeRule.onNodeWithText("Paste JSON").assertExists()
        composeRule.onNodeWithText("Recent events").assertExists()
    }

    @Test
    fun polishBuilderExplainsPillAndUsesTranslatedChoices() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Mały element przy aparacie", substring = true).assertExists()
        composeRule.onNodeWithText("Więcej sposobów rozpoczęcia").performScrollTo().performClick()
        composeRule.onNodeWithText("Importuj JSON").performScrollTo().performClick()
        composeRule.onNodeWithText("JSON / json:").performTextReplacement("""{"kind":"item","emoji":"⚡"}""")
        composeRule.onNodeWithText("Importuj").performClick()
        composeRule.onNodeWithText("Opcje").performClick()
        composeRule.onNodeWithText("Pigułka").performScrollTo().performClick()
        composeRule.onNodeWithText("Wygląd pigułki").performScrollTo().performClick()
        composeRule.onNodeWithText("Wróć do sekcji").assertIsDisplayed()
        composeRule.onNodeWithText("Położenie i kolejność").assertDoesNotExist()
        composeRule.onNodeWithText("Kolor ikon linii i własnego układu").assertDoesNotExist()
        composeRule.onNodeWithText("Kolor ikony pigułki").performScrollTo().assertExists()
        composeRule.onNodeWithText("Akcent wyspy").assertExists()
        composeRule.onNodeWithText("Kolor pierwszego tekstu").assertDoesNotExist()
        val textColorNote = composeRule.onNodeWithText("Kolor tekstu pigułki ustala Essentials.")
        textColorNote.assertDoesNotExist()
        composeRule.onNodeWithText("Uwagi (", substring = true).performClick()
        textColorNote.assertExists()
        composeRule.onNodeWithText("Zamknij").performClick()
        composeRule.onNodeWithText("tone").assertDoesNotExist()
        composeRule.onNodeWithText("accent").assertDoesNotExist()
        composeRule.onNodeWithTag("builder_options_back").performScrollTo().performClick()
        composeRule.onNodeWithText("Wygląd pigułki").assertExists()
        composeRule.onNodeWithTag("builder_options_back").performScrollTo().performClick()
        composeRule.onNodeWithText("Wspólne kolory").performScrollTo().performClick()
        composeRule.onNodeWithText("Kolor ikon linii i własnego układu").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Treść").performClick()
        composeRule.onNode(hasStateDescription("Krok 1 z 3 · Treść")).assertExists()
    }

    @Test
    fun optionsDistinguishAllowingTheLineFromShowingItAfterSending() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Opcje").performClick()
        composeRule.onNodeWithText("Zezwól na linię").assertExists()
        composeRule.onNodeWithText("Pokaż linię po wysłaniu").assertExists()
        val lineNote = composeRule.onNodeWithText("Samo zezwolenie nie pokazuje linii", substring = true)
        lineNote.assertDoesNotExist()
        composeRule.onNodeWithText("Uwagi (", substring = true).performClick()
        lineNote.assertExists()
        composeRule.onNodeWithText("Linia").assertExists()
    }

    @Test
    fun automaticDisplayKeepsBothChoicesVisibleAndNestsPanelButtons() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Opcje").performClick()
        composeRule.onNodeWithText("Ustawienia widoku rozwiniętego").assertDoesNotExist()
        composeRule.onNodeWithText("Widok rozwinięty").performScrollTo().performClick()

        val line = composeRule.onNodeWithText("Pokaż linię po wysłaniu")
        val expand = composeRule.onNodeWithText("Rozwiń po wysłaniu")
        line.performScrollTo().performClick().assertIsOn()
        expand.performScrollTo().performClick().assertIsOn()
        line.assertIsOff().performScrollTo().performClick().assertIsOn()
        expand.assertIsOff()

        composeRule.onNodeWithText("Przyciski").assertDoesNotExist()
        composeRule.onNodeWithText("Ustawienia widoku rozwiniętego").performScrollTo().performClick()
        composeRule.onNodeWithText("Przyciski").assertExists()
    }

    @Test
    fun systemBackReturnsThroughStepsBeforeLeavingBuilder() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Eksport").performClick()
        composeRule.onNode(hasStateDescription("Krok 3 z 3 · Eksport")).assertExists()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNode(hasStateDescription("Krok 2 z 3 · Opcje")).assertExists()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNode(hasStateDescription("Krok 1 z 3 · Treść")).assertExists()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Otwórz kreator").assertExists()
    }

    @Test
    fun commandBackSkipsOptions() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Pigułka").performScrollTo().performClick()
        composeRule.onNodeWithText("Polecenie").performClick()
        composeRule.onNodeWithTag("builder_inline_preview").assertDoesNotExist()
        composeRule.onNodeWithText("Eksport").performClick()
        composeRule.onNode(hasStateDescription("Krok 2 z 2 · Eksport")).assertExists()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNode(hasStateDescription("Krok 1 z 2 · Treść")).assertExists()
    }

    @Test
    fun builderDraftSurvivesActivityRecreation() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Zacznij od szablonu").performScrollTo().performClick()
        composeRule.onNodeWithText("Szablony").assertExists()
        composeRule.onNodeWithText("Karty podsumowania").performClick()
        composeRule.onNodeWithText("Przyciski listy zadań").performScrollTo().performClick()
        composeRule.onNodeWithText("Dalej").performClick()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText("Strona po otwarciu karty").performScrollTo().performClick()
        composeRule.onNodeWithText("Przyciski").assertExists()
        composeRule.onNodeWithText("Dalej").performClick()
        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithTag("builder_preview_brief_card").performScrollTo().performClick()
        composeRule.onNodeWithText("Odśwież").assertExists()
        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithTag("builder_preview_details").assertDoesNotExist()
    }

    @Test
    fun reviewStepProvidesLiveTestAfterGuidedSetup() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        composeRule.onNode(hasStateDescription("Krok 1 z 3 · Treść")).assertExists()
        composeRule.onNodeWithText("Wyślij aktualny element na wyspę").assertDoesNotExist()
        composeRule.onNodeWithText("Dalej").performClick()
        composeRule.onNode(hasStateDescription("Krok 2 z 3 · Opcje")).assertExists()
        composeRule.onNodeWithText("Wyślij aktualny element na wyspę").assertDoesNotExist()
        composeRule.onNodeWithText("Dalej").performClick()
        composeRule.onNode(hasStateDescription("Krok 3 z 3 · Eksport")).assertExists()
        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithText("Sprawdź przed dodaniem").assertDoesNotExist()
        composeRule.onNodeWithTag("builder_test").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "pl-w320dp-h640dp-night")
    fun polishShapeHintKeepsTaskerValuesAndExplainsTheirMeaning() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Więcej sposobów rozpoczęcia").performScrollTo().performClick()
        composeRule.onNodeWithText("Importuj JSON").performScrollTo().performClick()
        composeRule.onNodeWithText("JSON / json:").performTextReplacement("""{"kind":"brief","shape":"%forma"}""")
        composeRule.onNodeWithText("Importuj").performClick()
        composeRule.onNodeWithText("Opcje").performClick()
        composeRule.onNodeWithText("Karta podsumowania").performScrollTo().performClick()
        composeRule.onNodeWithText("Wygląd karty podsumowania").performScrollTo().performClick()
        composeRule.onNodeWithText("wide (Szeroka), square (Kwadratowa)", substring = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("%forma") and hasSetTextAction()).assertExists()
    }

    @Test
    fun briefTemplateFlowsFromBasicsToOptionsAndExport() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Zacznij od szablonu").performScrollTo().performClick()
        composeRule.onNodeWithText("Szablony").assertExists()
        composeRule.onNodeWithText("Karty podsumowania").performClick()
        composeRule.onNodeWithText("Przyciski listy zadań").performScrollTo().performClick()
        composeRule.onNode(hasText("Dzisiaj") and hasSetTextAction()).assertExists()
        composeRule.onNodeWithText("Dalej").performClick()
        composeRule.onNodeWithText("Strona po otwarciu karty").performScrollTo().performClick()
        composeRule.onNodeWithText("Przyciski").assertExists()
        composeRule.onNodeWithText("Dalej").performClick()
        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithTag("builder_preview_brief_card").performScrollTo().performClick()
        composeRule.onNodeWithText("Odśwież").assertExists()
        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithTag("builder_preview_details").assertDoesNotExist()
        composeRule.onNodeWithText("Kopiuj do Taskera").performClick()
        composeRule.runOnIdle {
            val clipboard = composeRule.activity.getSystemService(ClipboardManager::class.java)
            val extra = clipboard.primaryClip!!.getItemAt(0).text.toString()
            assertTrue(extra.startsWith("json:"))
            val exported = parseConfiguration(composeRule.activity, extra.removePrefix("json:"))
            assertEquals("brief", exported["kind"])
            assertEquals("Dzisiaj", exported["title"])
            assertEquals(listOf("refresh", "done"), SurfaceButton.parse(exported.stringValue("exp_buttons")).map { it.identifier })
        }
    }

    @Test
    fun briefPageNavigationChangesOnlyTheCurrentPageInThePreview() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Zacznij od szablonu").performScrollTo().performClick()
        composeRule.onNodeWithText("Szablony").assertExists()
        composeRule.onNodeWithText("Karty podsumowania").performClick()
        composeRule.onNodeWithText("Plan dnia").performScrollTo().performClick()
        composeRule.onNodeWithText("Dalej").performClick()
        composeRule.onNodeWithText("Dalej").performClick()

        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithTag("builder_preview_brief_card").performScrollTo().performClick()
        composeRule.onNodeWithText("Rano").assertExists()
        composeRule.onNodeWithText("Poprzednia").assertIsNotEnabled()
        composeRule.onNodeWithText("Następna").performScrollTo().performClick()
        composeRule.onNodeWithText("Po południu").assertExists()
        composeRule.onNodeWithText("Następna").assertIsNotEnabled()
        composeRule.onNodeWithText("Zmiana strony · 2 · Wyślij event").assertExists()
        composeRule.onNodeWithText("Poprzednia").performScrollTo().performClick()
        composeRule.onNodeWithText("Rano").assertExists()
    }

    @Test
    @Config(qualifiers = "pl-w320dp-h640dp-notnight")
    fun audioPreviewDistinguishesTheFallbackFromAnExactTrackOnANarrowScreen() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Pigułka").performScrollTo().performClick()
        composeRule.onNodeWithText("Dodatek audio").performClick()
        composeRule.onNodeWithText("Gdy żaden tytuł utworu nie pasuje").assertIsDisplayed()
        composeRule.onNode(hasText("Dopasuj do tytułu utworu") and hasSetTextAction())
            .performScrollTo().performTextReplacement("Deszcz")
        composeRule.onNodeWithText("Dla utworu „Deszcz”").assertIsDisplayed()
        composeRule.onNodeWithTag("builder_inline_preview").performClick()
        composeRule.onNodeWithTag("builder_test").assertIsDisplayed().performClick()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.review_audio_unavailable)).assertExists()
        composeRule.onNodeWithText("Zamknij").performClick()
    }

    @Test fun polishClearConfirmationShowsScopeWithoutRawJson() {
        composeRule.onNodeWithText("Otwórz kreator").performClick()
        composeRule.onNodeWithText("Pigułka").performScrollTo().performClick()
        composeRule.onNodeWithText("Polecenie").performClick()
        composeRule.onNodeWithText("Usuń wszystkie").performScrollTo().performClick()
        composeRule.onNodeWithText("Eksport").performClick()
        composeRule.onNodeWithTag("builder_test").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("elementów do usunięcia z aplikacji i Essentials", substring = true).assertExists()
        composeRule.onNodeWithText("{", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Anuluj").performClick()
        composeRule.onNodeWithText("Usuń wszystkie · Wszystkie rodzaje").assertExists()
    }
}
