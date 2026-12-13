package pl.nes0x.taskerislandintergration

import com.sameerasw.island.sdk.IslandActionType
import org.junit.Assert.*
import org.junit.Test

class BriefConfigurationTest {
    @Test
    fun briefPageAndTapDefaultsPreserveExistingCards() {
        assertTrue(emptyMap<String, String>().hasBriefPage())
        assertEquals("default", emptyMap<String, String>().briefTap())
        assertFalse(mapOf("page" to " FALSE ").hasBriefPage())
        assertEquals("callback", mapOf("tap" to "callback").briefTap())
        assertEquals("callback+collapse", mapOf("tap" to "ignore", "brief_tap" to "callback+collapse").briefTap())
        assertEquals("brief.tasks", mapOf("key" to "tasks").surfaceKey("brief"))
        assertEquals("attach.tasks", mapOf("key" to "tasks").surfaceKey("attach"))
    }

    @Test
    fun actionsKeepOrderAndPreserveTargetCase() {
        assertEquals(listOf("callback", "collapse", "expand:MyTimer"),
            Gestures.tokens("Tasker+Collapse,expand:MyTimer+CALLBACK", allowOpen = false))
        assertEquals(listOf("open_app", "collapse"), Gestures.tokens("open+collapse", allowOpen = true))
        assertEquals(listOf("callback", "collapse"), Gestures.tokens("open+collapse", allowOpen = false))
    }

    @Test
    fun legacyButtonsRetainTaskerIdAndClosingActions() {
        assertEquals(listOf(
            SurfaceButton("Gotowe", "done", "callback+collapse+remove"),
            SurfaceButton("Zamknij", actions = "collapse"),
        ), SurfaceButton.parse("Gotowe=done@collapse@remove;Zamknij=@collapse"))
        assertEquals(SurfaceButton("OK", "done", "callback"), SurfaceButton.parse("""[{"label":"OK","id":"done"}]""").single())
    }

    @Test
    fun explicitButtonsCanChooseLocalOnlyAndSendValues() {
        val buttons = listOf(
            SurfaceButton("Tryb A; B", "mode@toggle", "callback+collapse", "a=b"),
            SurfaceButton("Zamknij", "local", "collapse"),
            SurfaceButton("Wyślij bez id", actions = "callback", value = "ok"),
            SurfaceButton("Pomiń", actions = ""),
        )
        assertEquals(buttons, SurfaceButton.parse(SurfaceButton.encode(buttons + buttons)))
        assertEquals(buttons.first().copy(id = "a"), SurfaceButton.parse(
            """[false,{"label":"Tryb A; B","id":"a","actions":"callback+collapse","value":"a=b"}]"""
        ).single())
    }

    @Test
    fun creatorImportsAndCopiesBriefWithoutLosingActions() {
        val state = BuilderState()
        assertEquals(tr("Wczytano.", "Loaded."), state.load("""json:{"kind":"brief","key":"desk","tap":"callback+collapse","title":"Biurko","exp_buttons":[{"label":"Tak","id":"yes","actions":"callback+remove","value":"true"}]}"""))
        val spec = state.spec()
        assertEquals("brief", spec["kind"])
        assertEquals("callback+collapse", spec["brief_tap"])
        assertEquals(SurfaceButton("Tak", "yes", "callback+remove", "true"), SurfaceButton.parse(spec.s("exp_buttons")).single())
    }

    @Test
    fun shutdownWithoutOpeningIsNotSerializedAsHostDefault() {
        val action = Gestures.hostAction("ignore", "timer", Gesture.TAP)
        assertEquals(IslandActionType.CALLBACK, action.type)
        assertEquals("ignore:timer", action.target)
    }

    @Test
    fun optionalLayoutAndPillFieldsReachTheSdk() {
        val item = Payloads.item(mapOf(
            "key" to "timer", "text" to "5", "text2" to "min", "text2_solo_only" to "true", "text2_tone" to "alert",
            "line_visible" to "false", "exp_height" to "720", "exp_scrollable" to "true",
        ), mutableMapOf())
        assertNull(item.line)
        assertTrue(item.compact.last().soloOnly)
        assertEquals("alert", item.compact.last().tone)
        assertEquals(640, item.expanded?.heightDp)
        assertEquals(true, item.expanded?.scrollable)
        assertNull(Payloads.brief(mapOf("key" to "task", "page" to "false"), mutableMapOf()).pageHeightDp)
    }

    @Test
    fun obsoleteSwipesAreOmittedFromImportedConfiguration() {
        val builder = BuilderState()
        val result = builder.load("""{"kind":"brief","key":"desk","swipe_left":"callback","swipe":true,"exp_scrollable":true,"expanded_tap":"callback"}""")
        assertTrue(result.contains("swipe_left"))
        assertEquals(mapOf("kind" to "brief", "key" to "desk", "expanded_tap" to "callback"), builder.spec())
    }

    @Test
    fun compactCellConfigurationOverridesLegacyLayoutAndKeepsSdkFields() {
        val spec = mapOf("key" to "music", "text" to "legacy", "compact_cells" to
            """[{"key":"name","text":"Track","tone":"alert","solo_only":true},{"text":"2/3"}]""")
        val cells = Payloads.item(spec, mutableMapOf()).compact
        assertEquals(listOf("Track", "2/3"), cells.map { it.text })
        assertEquals("music.key.name", cells.first().key)
        assertEquals("alert", cells.first().tone)
        assertTrue(cells.first().soloOnly)
        assertEquals("legacy", Payloads.item(spec + ("compact_cells" to "[]"), mutableMapOf()).compact.single().text)
    }

}
