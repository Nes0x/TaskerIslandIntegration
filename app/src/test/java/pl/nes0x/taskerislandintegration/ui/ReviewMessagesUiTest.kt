package pl.nes0x.taskerislandintegration.ui

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintergration.MainActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReviewMessagesUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun offlineRemoveExplainsRemovalInsteadOfSaving() {
        openReview("""{"action":"remove","key":"existing"}""")
        assertOfflineRemoval()
    }

    @Test fun offlineClearExplainsRemovalInsteadOfSaving() {
        openReview("""{"action":"clear"}""")
        assertOfflineRemoval()
    }

    @Test fun unsupportedAttachmentWithVariableExplainsBothLimits() {
        openReview("""{"kind":"attach","key":"test_audio","match_title":"%track"}""", hasPreview = true)

        text(R.string.review_sample_warning).assertExists()
        text(R.string.review_audio_unavailable).assertExists()
        text(R.string.review_literal_unavailable).assertDoesNotExist()
        text(R.string.review_send_literal).assertDoesNotExist()
        text(R.string.review_save_literal).assertDoesNotExist()
    }

    private fun text(@StringRes id: Int) = ui.onNodeWithText(ui.activity.getString(id))

    private fun assertOfflineRemoval() {
        text(R.string.review_offline_remove).assertExists()
        text(R.string.review_offline).assertDoesNotExist()
        text(R.string.main_remove).assertExists()
    }

    private fun openReview(json: String, hasPreview: Boolean = false) {
        ui.onNodeWithText("Open builder").performClick()
        text(KitR.string.inline_more_ways_to_start_025aa8ea).performScrollTo().performClick()
        ui.onNodeWithText("Import JSON").performScrollTo().performClick()
        ui.onNodeWithText("JSON / json:").performTextReplacement(json)
        ui.onNodeWithText("Import").performClick()
        text(KitR.string.builder_step_export).performClick()
        if (hasPreview) ui.onNodeWithTag("builder_inline_preview").performClick()
        text(R.string.review_test).assertDoesNotExist()
        ui.onNodeWithTag("builder_test").assertIsDisplayed().performClick()
    }
}
