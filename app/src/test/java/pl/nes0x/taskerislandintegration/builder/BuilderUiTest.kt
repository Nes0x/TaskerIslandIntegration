package pl.nes0x.taskerislandintegration.builder

import android.content.ComponentName
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.islandkit.cards.configuration.ConfigurationJson
import pl.nes0x.islandkit.cards.core.R as CoreR
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.storage.Project
import pl.nes0x.taskerislandintergration.EditIslandAction
import pl.nes0x.taskerislandintergration.EditJson
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BuilderUiTest {
    @get:Rule val ui = createAndroidComposeRule<EditIslandAction>()

    @org.junit.Before fun chooseBrief() {
        click("Pill")
        ui.onNodeWithText("Brief card").performClick()
    }

    private fun click(label: String) = ui.onNodeWithText(label).performScrollTo().performClick()

    private fun inlinePreviewText(text: String) = ui.onNode(
        hasText(text) and hasAnyAncestor(hasTestTag("builder_inline_preview")),
        useUnmergedTree = true,
    )

    @Test fun builderWindowsUseResizeInsteadOfDefaultKeyboardPanning() {
        val context = ui.activity
        for (activity in listOf(MainActivity::class.java, EditIslandAction::class.java, EditJson::class.java)) {
            val info = context.packageManager.getActivityInfo(ComponentName(context, activity), 0)
            assertEquals(
                activity.simpleName,
                LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
                info.softInputMode and LayoutParams.SOFT_INPUT_MASK_ADJUST,
            )
        }
    }

    @Test fun pageOffDisablesInteractionsAndCancellingJsonPreservesValues() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement("""{"kind":"brief","title":"Report","page":false}""")
        ui.onNodeWithText("Import").performClick()
        ui.onNode(hasText("Report") and hasSetTextAction()).assertExists()
        ui.onNodeWithText("When the card page opens").assertDoesNotExist()
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement("""{"kind":"option"}""")
        ui.onNodeWithText("Cancel").performClick()
        ui.onNode(hasText("Report") and hasSetTextAction()).assertExists()
        ui.onNodeWithText("Next").performClick()
        ui.onNodeWithText("Buttons").assertDoesNotExist()
    }

    @Test fun symbolPickerKeepsManualEmojiWithoutASeparateTab() {
        click("Icon")
        ui.onNodeWithText("Search icons").performTextInput("battery full")
        ui.onNodeWithContentDescription("Battery full").performClick()
        click("Icon")
        ui.onNodeWithText("Emoji").assertDoesNotExist()
        ui.onNodeWithText("Custom").performClick()
        ui.onNodeWithText("Emoji or Tasker variable").performTextInput("🎵")
        ui.onNodeWithText("Use").performClick()
        ui.onNode(hasStateDescription("🎵")).assertExists()
        click("Icon")
        ui.onNodeWithText("Remove icon").performClick()
        ui.onNode(hasStateDescription("🎵")).assertDoesNotExist()
    }

    @Test fun pillPreviewDoesNotShowTheTextThatWouldOccupyAThirdSlot() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"item","emoji":"⚡","text":"First pill label","text2":"Hidden third label"}""",
        )
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithText("Export").performClick()
        ui.onNodeWithTag("builder_inline_preview").performClick()
        ui.onNode(hasText("First pill label") and hasAnyAncestor(hasTestTag("builder_preview_details"))).assertExists()
        ui.onNodeWithText("Hidden third label").assertDoesNotExist()
    }

    @Test fun nestedOptionPagesKeepTheirParentAndLeaveSingleOptionsInline() {
        ui.onNodeWithText("Next").performClick()
        click("Page shown when opening the card")
        click("View content")
        ui.onNodeWithText("Back to section").assertIsDisplayed()
        ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        ui.onNodeWithText("Header icon").assertExists()
        ui.onNodeWithText("Buttons").assertDoesNotExist()
        val dispatcher = ui.activity.onBackPressedDispatcher
        ui.runOnIdle { dispatcher.onBackPressed() }
        ui.onNodeWithText("Back to options").assertExists()
        click("Buttons")
        ui.onNodeWithText("Add button").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Back to section").assertDoesNotExist()
        click("Buttons")
        ui.onNodeWithText("Add button").assertDoesNotExist()
        click("Back to options")
        ui.onNodeWithText("Page shown when opening the card").assertExists()
    }

    @Test fun headerIconOffersMaterialSearchAndStillAcceptsEmoji() {
        ui.onNodeWithText("Next").performClick()
        click("Page shown when opening the card")
        click("View content")
        click("Header icon")
        ui.onNodeWithText("Search icons").performTextInput("battery full")
        ui.onNodeWithContentDescription("Battery full").performClick()
        ui.onNode(hasStateDescription("Selected icon")).assertExists()
        click("Header icon")
        ui.onNodeWithText("Custom").performClick()
        ui.onNodeWithText("Emoji or Tasker variable").performTextInput("🎵")
        ui.onNodeWithText("Use").performClick()
        ui.onNode(hasStateDescription("🎵")).assertExists()
    }

    @Test fun rightIconUsesOneFieldAndPreservesAnImageVariable() {
        ui.onNodeWithText("Next").performClick()
        click("Brief card")
        click("Brief card appearance")
        ui.onNodeWithText("Custom right icon").assertDoesNotExist()
        click(ui.activity.getString(CoreR.string.inline_right_side_emoji_icon_5a0b52f8))
        ui.onNodeWithText("Custom").performClick()
        click("Image")
        ui.onNodeWithText("Choose image file").assertExists()
        click("From the web")
        ui.onNodeWithText("Direct image link").assertExists()
        ui.onNodeWithText("Search the web").assertExists()
        click("From a Tasker variable")
        ui.onNodeWithText("Base64 image or variable").performTextInput("%right_icon")
        click("Use")
        click(ui.activity.getString(CoreR.string.inline_right_side_emoji_icon_5a0b52f8))
        ui.onNodeWithText("%right_icon").assertExists()
        ui.onNodeWithText("Close").performClick()
        ui.onNodeWithText("Export").performClick()
        click("Show JSON")
        ui.onNodeWithText("\"trailing_icon_b64\": \"%right_icon\"", substring = true).assertExists()
    }

    @Test fun expandedPanelImageSharesThePickerAndUsesTheExistingTaskerField() {
        ui.onNodeWithText("Next").performClick()
        click("Page shown when opening the card")
        click("View content")
        click("Panel image")
        ui.onNodeWithText("Choose image file").assertExists()
        click("From the web")
        ui.onNodeWithText("Direct image link").performTextInput("http://example.com/photo.jpg")
        click("Use image from link")
        ui.onNodeWithText("Use a direct HTTPS image link.").assertExists()
        click("From a Tasker variable")
        ui.onNodeWithText("Base64 image or variable").performTextInput("%panel_photo")
        click("Use")
        ui.onNode(hasStateDescription("Tasker variable")).assertExists()
        ui.onNodeWithText("Export").performClick()
        click("Show JSON")
        ui.onNodeWithText("\"exp_image_b64\": \"%panel_photo\"", substring = true).assertExists()
    }

    @Test fun templateCategoriesSeparateProfilesFromFormExamples() {
        click("Start with a template")
        ui.onNodeWithText("Brief cards").assertIsSelected()
        ui.onNodeWithText("Phone battery").assertDoesNotExist()
        ui.onNodeWithText("Tasker profiles").performClick().assertIsSelected()
        ui.onNodeWithText("Square battery card").assertDoesNotExist()
        ui.onNodeWithText("Phone battery").assertExists()
        ui.onNodeWithText("Charging indicator").assertExists()
        ui.onNodeWithText("How do I import a profile?").performScrollTo().performClick()
        ui.onNodeWithText("open each Island Action", substring = true).assertExists()
        ui.onNodeWithText("Phone battery").performScrollTo().performClick()
        ui.onNodeWithText("Only for me").assertExists()
        ui.onNodeWithText("Save without token").assertExists()
        ui.onNodeWithText(ui.activity.getString(R.string.profile_private_warning)).assertExists()
    }

    @Test fun batteryTemplateCanBeUsedWithoutSavingAProfile() {
        click("Start with a template")
        ui.onNodeWithText("Island").performClick()
        click("Phone battery")
        ui.onNodeWithText("Save a Tasker profile too?").assertExists()
        ui.onNodeWithText("Not now").performClick()
        ui.onNode(hasText("%BATT%") and hasSetTextAction()).assertExists()
        ui.onNodeWithText("Only for me").assertDoesNotExist()
    }

    @Test fun chargingTemplateOffersTheRealProfileExportChoices() {
        click("Start with a template")
        ui.onNodeWithText("Island").performClick()
        click("Charging indicator")
        ui.onNodeWithText("Save a Tasker profile too?").assertExists()
        ui.onNodeWithText("Save profile file").performClick()
        ui.onNodeWithText("Charging indicator").assertExists()
        ui.onNodeWithText("Only for me").assertExists()
        ui.onNodeWithText("Save without token").assertExists()
    }

    @Test fun templatePickerLoadsTheSquareBriefExample() {
        click("Start with a template")
        click("Square battery card")
        ui.onNode(hasText("%BATT%") and hasSetTextAction()).assertExists()
        ui.onNodeWithText("Next").performClick()
        click("Brief card")
        click("Brief card appearance")
        ui.onNodeWithText("Square").performScrollTo().assertIsSelected()
        click("Wide")
        ui.onNodeWithText("Wide").assertIsSelected()
        ui.onNodeWithText("Preview of the selected shape").assertExists()
    }

    @Test fun shapeVariableExplainsValuesAsSoonAsPercentIsSelected() {
        ui.onNodeWithText("Options").performClick()
        click("Brief card")
        click("Brief card appearance")
        ui.onNodeWithContentDescription("Tasker variable").performScrollTo().performClick()
        val hint = ui.onNodeWithText("wide (Wide), square (Square)", substring = true)
        hint.performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Tasker variable").performTextReplacement("%card_shape")
        hint.assertExists()
        click("Square")
        hint.assertDoesNotExist()
        ui.onNodeWithText("Square").assertIsSelected()
    }

    @Test fun variableOnlyShowsValidTargetsForCollapse() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement("""{"action":"collapse","kind":"%target"}""")
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithText("item (Pill), brief (Brief card)", substring = true).assertExists()
        ui.onNodeWithText("option (", substring = true).assertDoesNotExist()
        ui.onNodeWithText("attach (", substring = true).assertDoesNotExist()
    }

    @Test fun squarePreviewExplainsTaskerVariablesAndHostLayout() {
        click("Start with a template")
        click("Square battery card")
        ui.onNodeWithText("Export").performClick()
        ui.onNodeWithText("Feedback (", substring = true).performClick()
        ui.onNodeWithText("Good to know").assertExists()
        ui.onNodeWithText(ui.activity.getString(R.string.export_preview_tasker_values)).assertExists()
        ui.onNodeWithText(ui.activity.getString(R.string.brief_shape_pair_hint)).assertExists()
    }

    @Test fun libraryReopensAfterSavingAndRecreatingEditor() {
        click("More ways to start")
        click("Library")
        ui.onNodeWithText("Project name").performTextInput("Morning")
        ui.onNodeWithText("Save as new").performClick()
        ui.onNodeWithText("Close").performClick()
        ui.activityRule.scenario.recreate()
        click("Library")
        ui.onNodeWithText("Morning ·", substring = true).assertExists()
    }

    @Test
    @Config(sdk = [34], qualifiers = "en-w320dp-h568dp-night")
    fun pagesCanBeAddedMovedAndRemovedOnSmallScreens() {
        ui.onNodeWithText("Next").performClick()
        click("Page shown when opening the card")
        click("View pages")
        click("Add page")
        click("Add page")
        click("Change order")
        ui.onNodeWithText("Move up").assertDoesNotExist()
        ui.onNodeWithText("Move down").assertDoesNotExist()
        val firstHandle = ui.onNodeWithTag("builder_order_handle_0")
        val secondHandle = ui.onNodeWithTag("builder_order_handle_1")
        firstHandle.assertExists()
        secondHandle.assertExists()
        click("Cancel")
        click("Change order")
        firstHandle.performScrollTo()
        val firstCenter = firstHandle.fetchSemanticsNode().boundsInRoot.center
        val secondCenter = secondHandle.fetchSemanticsNode().boundsInRoot.center
        firstHandle.performTouchInput {
            swipe(center, center + (secondCenter - firstCenter), durationMillis = 600)
        }
        ui.waitForIdle()
        assertTrue(firstHandle.fetchSemanticsNode().boundsInRoot.center.y > secondHandle.fetchSemanticsNode().boundsInRoot.center.y)
        click("Save")
        ui.onNodeWithText("#2 ·", substring = true).performScrollTo().performClick()
        click("Remove")
        ui.onNodeWithText("#2 ·", substring = true).assertDoesNotExist()
        ui.onNodeWithText("#1 ·", substring = true).assertExists()
    }

    @Test fun tappingStepsPreservesDraftAndShowsReview() {
        ui.onNode(hasText("Card title") and hasSetTextAction()).performScrollTo().performTextInput("My card")
        ui.onNodeWithText("Export").performClick()
        ui.onNode(hasStateDescription("Step 3 of 3 · Export")).assertExists()
        ui.onNodeWithText("Content").performClick()
        ui.onNode(hasText("My card") and hasSetTextAction()).assertExists()
        ui.onNodeWithText("Options").performClick()
        ui.onNode(hasStateDescription("Step 2 of 3 · Options")).assertExists()
        ui.onNodeWithText("Content").performClick()
        ui.onNode(hasText("My card") and hasSetTextAction()).assertExists()
    }

    @Test fun characterLimitErrorIsInFeedbackAndClearsAfterCorrection() {
        val title = ui.onNode(hasText("Card title") and hasSetTextAction())
        val reason = "Content · Card title · Use no more than 32 characters."
        title.performScrollTo().performTextInput("x".repeat(33))
        ui.onNodeWithText("Feedback (", substring = true).performClick()
        ui.onNodeWithText(reason).assertExists()
        ui.onNodeWithText("Close").performClick()
        title.performTextReplacement("x".repeat(32))
        ui.onNodeWithText("Feedback (", substring = true).performClick()
        ui.onNodeWithText(reason).assertDoesNotExist()
    }

    @Test fun systemBackInTaskerEditorPreservesDraft() {
        ui.onNode(hasText("Card title") and hasSetTextAction()).performScrollTo().performTextInput("Back test")
        ui.onNodeWithText("Export").performClick()
        val dispatcher = ui.activity.onBackPressedDispatcher
        ui.runOnIdle { dispatcher.onBackPressed() }
        ui.onNode(hasStateDescription("Step 2 of 3 · Options")).assertExists()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNode(hasStateDescription("Step 1 of 3 · Content")).assertExists()
        ui.onNode(hasText("Back test") and hasSetTextAction()).assertExists()
    }

    @Test fun wizardShowsPreviewFeedbackAndTestAtEveryStep() {
        val preview = ui.onNodeWithTag("builder_inline_preview")
        val details = ui.onNodeWithTag("builder_preview_details")
        val review = ui.onNodeWithText("Check before adding")
        inlinePreviewText(ui.activity.getString(R.string.builder_shape_empty_preview)).assertExists()
        ui.onNode(hasText("Card title") and hasSetTextAction()).performScrollTo().performTextInput("Demo card")
        inlinePreviewText("Demo card").assertExists()

        for (step in listOf("Content", "Options", "Export")) {
            ui.onNodeWithText(step).performClick()
            preview.assertIsDisplayed()
            review.assertDoesNotExist()
            preview.performClick()
            details.assertExists()
            review.assertIsDisplayed().assertIsEnabled()
            ui.onNode(isDialog()).assertDoesNotExist()
            preview.performClick()
            details.assertDoesNotExist()
            ui.onNodeWithText("Feedback (", substring = true).performClick()
            ui.onNodeWithText("Feedback").assertExists()
            ui.onNodeWithText("Close").performClick()
        }
        preview.performClick()
        review.performClick()
        ui.onNodeWithText("Cancel").performClick()
        details.assertExists()
    }

    @Test fun lineOptionsHaveTheirOwnPageAndAndroidBackKeepsTheDraft() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"item","text":"Status","line_visible":true,"line_start":"Starting line"}""",
        )
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithText("Options").performClick()
        val lineSettings = ui.activity.getString(CoreR.string.inline_line_and_actions_after_sendi_9e9c5b1f)
        click(lineSettings)
        ui.onNodeWithTag("builder_options_back").assertIsDisplayed()
        ui.onNodeWithTag("builder_inline_preview").assertIsDisplayed()
        ui.onNodeWithText("Island gestures").assertDoesNotExist()
        ui.onNode(hasText("Starting line") and hasSetTextAction()).performScrollTo().performTextReplacement("Updated line")
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithTag("builder_options_back").assertDoesNotExist()
        ui.onNodeWithText("Island gestures").assertExists()
        click(lineSettings)
        ui.onNode(hasText("Updated line") and hasSetTextAction()).performScrollTo().assertIsDisplayed()
    }

    @Test fun islandGesturesSeparatePillTapFromLineBehavior() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"item","text":"Status","tap":"ignore","line_start":"Line"}""",
        )
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithText("Options").performClick()
        click("Pill")
        ui.onNodeWithText("Tap the pill").assertDoesNotExist()
        ui.onNodeWithTag("builder_options_back").performScrollTo().performClick()
        click("Island gestures")
        ui.onNodeWithText("Tap the pill").assertExists()
        ui.onNodeWithText("Long press").assertExists()
        ui.onNodeWithTag("builder_options_back").performScrollTo().performClick()
        click(ui.activity.getString(CoreR.string.inline_line_and_actions_after_sendi_9e9c5b1f))
        val lineHint = ui.activity.getString(R.string.builder_line_tap_note)
        ui.onNodeWithText(lineHint).assertDoesNotExist()
        ui.onNodeWithText("Feedback (", substring = true).performClick()
        ui.onNodeWithText(lineHint).assertExists()
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-night")
    fun inlinePreviewFitsBothThePillAndTheConfiguredLine() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"item","text":"Pill sample","line_start":"Ready","line_emoji":"⚡","peek":true}""",
        )
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithText("Options").performClick()

        val lineText = inlinePreviewText("Ready").assertIsDisplayed()
        val textLayouts = mutableListOf<TextLayoutResult>()
        lineText.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(textLayouts) }
        assertTrue("The short line text should fit beside the pill", !textLayouts.single().isLineEllipsized(0))
        inlinePreviewText("Pill sample").assertIsDisplayed()
        val pill = ui.onNodeWithTag("builder_preview_pill", useUnmergedTree = true)
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val line = ui.onNodeWithTag("builder_preview_line", useUnmergedTree = true)
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(pill.right - pill.left > pill.bottom - pill.top)
        assertTrue(pill.right < line.left)

        ui.onNodeWithTag("builder_inline_preview").performClick()
        ui.onNode(hasText("Pill sample") and hasAnyAncestor(hasTestTag("builder_preview_details"))).performScrollTo().assertIsDisplayed()
        ui.onNode(hasText("Ready") and hasAnyAncestor(hasTestTag("builder_preview_details"))).performScrollTo().assertIsDisplayed()
    }

    @Test fun pillAndLineCanBeTriedWithoutPublishing() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"item","key":"preview","text":"Pill sample","line_start":"Line sample","peek":true,"tap":"callback","long_press":"ignore"}""",
        )
        ui.onNodeWithText("Import").performClick()
        val before = ui.runOnIdle { IslandBridge.version }
        ui.onNodeWithTag("builder_inline_preview").performClick()

        val preview = hasAnyAncestor(hasTestTag("builder_preview_details"))
        ui.onNode(preview and hasContentDescription("Pill") and hasClickAction())
            .performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithText("Pill · Tap:", substring = true).assertIsDisplayed()
        ui.onNode(preview and hasContentDescription("Line") and hasClickAction())
            .performScrollTo().assertIsDisplayed().performTouchInput { longClick() }
        ui.onNodeWithText("Line · Hold:", substring = true).assertIsDisplayed()
        ui.onNode(isDialog()).assertDoesNotExist()
        ui.runOnIdle { assertEquals(before, IslandBridge.version) }
    }

    @Test fun previewReportsPageNumberWithoutAnExtraActionAndNeverPublishes() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"brief","key":"preview","title":"Header","page_header":0,"exp_pages":[{"exp_title":"First"},{"exp_body":"Second"}]}""",
        )
        ui.onNodeWithText("Import").performClick()
        val before = ui.runOnIdle { IslandBridge.version }
        ui.onNodeWithTag("builder_inline_preview").performClick()
        ui.onNodeWithTag("builder_preview_brief_page").assertDoesNotExist()
        ui.onNodeWithTag("builder_preview_brief_card").performScrollTo().performClick()
        ui.onNodeWithTag("builder_preview_brief_page").assertExists()
        ui.onNode(hasText("Next") and hasAnyAncestor(hasTestTag("builder_preview_brief_page"))).performScrollTo().performClick()
        ui.onNodeWithText("Second").assertExists()
        ui.onNodeWithText("Page changed · 2").assertExists()
        ui.onAllNodes(hasText("Header") and hasAnyAncestor(hasTestTag("builder_preview_details"))).assertCountEquals(1)
        ui.onNode(hasText("Back") and hasAnyAncestor(hasTestTag("builder_preview_brief_page"))).performScrollTo().performClick()
        ui.onNodeWithTag("builder_preview_brief_page").assertDoesNotExist()
        ui.onNodeWithTag("builder_preview_brief_card").assertExists()
        ui.runOnIdle { assertEquals(before, IslandBridge.version) }
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-night")
    fun offlineAudioReviewIncludesPanelContent() {
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("JSON / json:").performTextReplacement(
            """{"kind":"attach","exp_title":"Audio panel","exp_body":"Lyrics"}""",
        )
        ui.onNodeWithText("Import").performClick()
        inlinePreviewText(ui.activity.getString(KitR.string.preview_audio_fallback)).assertExists()
        ui.onNodeWithTag("builder_inline_preview").performClick()
        ui.onNodeWithText("Check before adding").performClick()
        ui.onNode(hasText("Lyrics") and hasAnyAncestor(isDialog())).assertExists()
        ui.onNodeWithText("Save in app").assertDoesNotExist()
    }

    @Test fun clipboardRoundTrip() {
        val clip = ui.activity.getSystemService(android.content.ClipboardManager::class.java)
        ui.runOnIdle {
            clip.setPrimaryClip(android.content.ClipData.newPlainText("test", """json:{"kind":"brief","title":"Café ☕"}"""))
        }
        click("More ways to start")
        click("Import JSON")
        ui.onNodeWithText("Paste").performClick()
        ui.onNodeWithText("Import").performClick()
        ui.onNode(hasText("Café ☕") and hasSetTextAction()).assertExists()
        click("Import JSON")
        ui.onNodeWithText(ui.activity.getString(R.string.builder_send_intent_button)).performClick()
        ui.runOnIdle {
            val text = clip.primaryClip!!.getItemAt(0).text.toString()
            org.junit.Assert.assertEquals("Café ☕", ConfigurationJson.parse(text).getString("title"))
        }
    }

    @Test fun fieldHelpIsOptionalAndDoesNotChangeTheDraft() {
        val detail = ui.activity.getString(CoreR.string.inline_give_the_item_an_id_such_as_c006808f)
        ui.onNodeWithText("Element ID").performScrollTo().performTextReplacement("report")
        ui.onNodeWithText(detail).assertDoesNotExist()
        ui.onNodeWithContentDescription("Help for Element ID").performScrollTo().performClick()
        ui.onNodeWithText(detail).assertExists()
        ui.onNodeWithText("Close").performClick()
        ui.onNodeWithText("report").assertExists()
    }

    @Test fun pageSwitchPreservesExplicitValuesAndVariables() {
        ui.onNodeWithText("Options").performClick()
        val pageLabel = ui.activity.getString(CoreR.string.inline_enable_card_page_f5236807)
        ui.onNodeWithText(pageLabel).assertIsOn().performClick()
        ui.onNodeWithText("Buttons").assertDoesNotExist()
        ui.onNodeWithContentDescription(ui.activity.getString(KitR.string.more_for, pageLabel)).performClick()
        ui.onNodeWithText("Tasker variable").performClick()
        ui.onNodeWithText("true (Yes), false (No)", substring = true).assertExists()
        ui.onNodeWithText("Tasker variable").performTextReplacement("%showpage")
        click("Page shown when opening the card")
        ui.onNodeWithText("Buttons").assertExists()
        ui.onNodeWithText("Export").performClick()
        ui.onNodeWithText("Content").performClick()
        ui.onNode(hasText("Card title") and hasSetTextAction()).performScrollTo().performTextReplacement("Battery %BATT%")
        ui.onNodeWithText("Export").performClick()
        val before = ui.runOnIdle { IslandStore.load(ui.activity, "brief") }
        ui.onNodeWithTag("builder_inline_preview").performClick()
        ui.onNodeWithText("Check before adding").assertIsDisplayed().assertIsEnabled().performClick()
        ui.onNodeWithText("This preview uses sample data.", substring = true).assertExists()
        ui.onNodeWithText("Battery 75%").assertExists()
        ui.onNodeWithText("Send command").assertDoesNotExist()
        ui.onNodeWithText("Save in app").assertDoesNotExist()
        ui.onNodeWithText("Close").performClick()
        ui.onNodeWithText("Save in Tasker").assertIsEnabled()
        ui.onNodeWithText("Content").performClick()
        ui.onNode(hasText("Battery %BATT%") and hasSetTextAction()).assertExists()
        ui.runOnIdle { org.junit.Assert.assertEquals(before, IslandStore.load(ui.activity, "brief")) }
    }

    @Test fun taskerEditorCanSaveLiteralTextWithoutChangingTheDraft() {
        val key = "test_tasker_literal"
        try {
            ui.onNodeWithText("Element ID").performScrollTo().performTextReplacement(key)
            ui.onNode(hasText("Card title") and hasSetTextAction()).performScrollTo().performTextReplacement("Battery %BATT%")
            ui.onNodeWithText("Export").performClick()
            ui.onNodeWithTag("builder_inline_preview").performClick()
            ui.onNodeWithText("Check before adding").performClick()
            ui.onNodeWithText("Battery 75%").assertExists()
            ui.runOnIdle { org.junit.Assert.assertFalse(IslandStore.load(ui.activity, "brief").any { it["key"] == key }) }
            ui.onNodeWithText("Save anyway").performClick()
            ui.runOnIdle {
                org.junit.Assert.assertEquals("Battery %BATT%", IslandStore.load(ui.activity, "brief").single { it["key"] == key }["title"])
            }
            ui.onNodeWithText("Feedback (", substring = true).performClick()
            ui.onNodeWithText("Recent results").assertExists()
            ui.onNodeWithText(ui.activity.getString(R.string.review_saved_offline)).assertExists()
            ui.onNodeWithText("Close").performClick()
            ui.onNodeWithText("Save in Tasker").assertIsEnabled()
        } finally {
            ui.runOnIdle { IslandBridge.handle(ui.activity, mapOf("action" to "remove", "kind" to "brief", "key" to key)) }
        }
    }

    @Test fun partialUpdateDistinguishesUnchangedFromExplicitOff() {
        ui.onNodeWithText("Options").performClick()
        click(ui.activity.getString(CoreR.string.builder_update_item))
        ui.onNodeWithTag("builder_options_back").assertDoesNotExist()
        click(ui.activity.getString(CoreR.string.inline_update_supplied_fields_only_a1da7613))
        ui.onNodeWithText("Keep current").assertIsSelected()
        click("No")
        ui.onNodeWithText("No").assertIsSelected()
        ui.onNodeWithText("Buttons").assertDoesNotExist()
        click("Keep current")
        click("Page shown when opening the card")
        ui.onNodeWithText("Buttons").assertExists()
    }

    @Test fun exportNamesTheFieldBlockingSave() {
        ui.onNode(hasText("Card title") and hasSetTextAction()).performScrollTo().performTextReplacement("a".repeat(33))
        ui.onNodeWithText("Export").performClick()
        ui.onNodeWithText("Save in Tasker").assertIsNotEnabled()
        ui.onNodeWithText("Feedback (", substring = true).performClick()
        ui.onNodeWithText("Needs fixing").assertExists()
        ui.onNodeWithText("Content · Card title · Use no more than 32 characters.").assertExists()
    }
    @Test fun colorPickerFillsTheFieldWithoutRemovingManualInput() {
        ui.onNodeWithText("Options").performClick()
        click("Page shown when opening the card")
        click("Appearance and size")
        ui.onNodeWithContentDescription("Choose color for View background color").performScrollTo().performClick()
        ui.onNodeWithContentDescription("#1E88E5").performScrollTo().performClick()
        ui.onNodeWithText("#1E88E5").assertExists()
        ui.onNode(hasText("View background color") and hasSetTextAction()).performTextReplacement("%selected_color")
        ui.onNodeWithText("%selected_color").assertExists()
    }

    @Test fun customFormColorAndTaskerVariableUseTheSameField() {
        ui.onNodeWithText("Options").performClick()
        click("Page shown when opening the card")
        click("Appearance and size")
        fun openPicker() = ui.onNodeWithContentDescription("Choose color for View background color").performScrollTo().performClick()
        openPicker()
        ui.onNodeWithText("Custom color").performScrollTo().performClick()
        ui.onNode(hasText("HEX color") and hasSetTextAction()).performScrollTo().performTextReplacement("#6B053A85")
        ui.onNodeWithText("Use color").performClick()
        ui.onNodeWithText("#6B053A85").assertExists()

        openPicker()
        ui.onNodeWithText("Tasker variable").performScrollTo().performClick()
        ui.onNode(hasText("Tasker variable") and hasSetTextAction()).performTextReplacement("%card_color")
        ui.onNodeWithText("Use variable").performClick()
        ui.onNodeWithText("%card_color").assertExists()
    }

}
