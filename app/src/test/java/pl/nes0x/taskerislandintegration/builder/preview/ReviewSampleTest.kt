package pl.nes0x.taskerislandintegration.builder.preview

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.configuration.compactCellConfigurations
import pl.nes0x.taskerislandintegration.configuration.expandedPages

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReviewSampleTest {
    @Test fun samplesKeepLiteralTextAndDoNotChangeTheDraft() {
        val draft = mapOf(
            "title" to "Battery %BATT%",
            "subtitle" to "Room: %temp °C",
            "exp_progress" to "%progress",
            "shape" to "square",
            "page" to "false",
            "icon_b64" to "%sampleImage",
        )
        val preview = draft.withSampleValues("Example")
        assertEquals("Battery 75%", preview["title"])
        assertEquals("Room: Example °C", preview["subtitle"])
        assertEquals("42", preview["exp_progress"])
        assertEquals("square", preview["shape"])
        assertEquals("false", preview["page"])
        assertFalse(preview.containsKey("icon_b64"))
        assertEquals("Battery %BATT%", draft["title"])
        assertEquals("%sampleImage", draft["icon_b64"])
    }

    @Test fun sampleSupportsNestedContentWithoutInventingAnUnknownList() {
        val draft = mapOf(
            "compact_cells" to """[{"key":"status","text":"%status"},{"text":"Keep"}]""",
            "exp_pages" to """[{"exp_title":"%title","exp_progress":"%amount"}]""",
            "exp_buttons" to "%buttons",
        )
        val preview = draft.withSampleValues("Example")
        assertEquals(listOf("Example", "Keep"), preview.compactCellConfigurations()?.map { it["text"] })
        val page = preview.expandedPages()?.single()
        assertEquals("Example", page?.get("exp_title"))
        assertEquals("42", page?.get("exp_progress"))
        assertFalse(preview.containsKey("exp_buttons"))
    }

    @Test fun onlyDisplayVariablesCanBeSentLiterally() {
        val raw = mapOf("key" to "test", "text" to "%BATT%",
            "exp_pages" to """[{"exp_title":"%title"}]""",
            "exp_buttons" to """[{"id":"one","label":"%button","actions":"callback"}]""")
        assertTrue(raw.canSendLiteralPreview())
        assertFalse((raw + ("key" to "%key")).canSendLiteralPreview())
        assertFalse((raw + ("exp_progress" to "%number")).canSendLiteralPreview())
        assertFalse((raw + ("exp_buttons" to """[{"label":"test","actions":"%command"}]""")).canSendLiteralPreview())
        assertFalse((raw + ("action" to "remove")).canSendLiteralPreview())
        assertFalse((raw + ("exp_pages" to "%pages")).canSendLiteralPreview())
    }
}
