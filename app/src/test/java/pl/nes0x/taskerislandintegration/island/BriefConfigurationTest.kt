package pl.nes0x.taskerislandintegration.island

import com.sameerasw.island.sdk.IslandActionType
import com.sameerasw.island.sdk.IslandCardShape
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.configuration.Gesture
import pl.nes0x.taskerislandintegration.configuration.Gestures
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.configuration.briefTap
import pl.nes0x.taskerislandintegration.configuration.hasBriefPage
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.taskerislandintegration.host.hostAction
import pl.nes0x.taskerislandintegration.host.surfaceKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BriefConfigurationTest {
    @Test
    fun briefPageAndTapDefaultsPreserveExistingCards() {
        assertTrue(emptyMap<String, String>().hasBriefPage())
        assertEquals("default", emptyMap<String, String>().briefTap())
        assertFalse(mapOf("page" to " FALSE ").hasBriefPage())
        assertEquals("callback", mapOf("tap" to "callback").briefTap())
        assertEquals("callback+collapse", mapOf("tap" to "ignore", "brief_tap" to "callback+collapse").briefTap())
        assertEquals("brief.tasks", mapOf("key" to "tasks").surfaceKey("brief"))
        assertEquals("card.square.tasks", mapOf("key" to "tasks", "shape" to "square").surfaceKey("card"))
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
        assertEquals(buttons.first().copy(identifier = "a"), SurfaceButton.parse(
            """[false,{"label":"Tryb A; B","id":"a","actions":"callback+collapse","value":"a=b"}]"""
        ).single())
    }

    @Test
    fun creatorImportsAndCopiesBriefWithoutLosingActions() {
        val state = BuilderState()
        val context = RuntimeEnvironment.getApplication()
        assertEquals(context.getString(R.string.inline_loaded_b73f304a), state.load(context, """json:{"kind":"brief","key":"desk","tap":"callback+collapse","title":"Biurko","exp_buttons":[{"label":"Tak","id":"yes","actions":"callback+remove","value":"true"}]}"""))
        val configuration = state.buildConfiguration()
        assertEquals("brief", configuration["kind"])
        assertEquals("callback+collapse", configuration["brief_tap"])
        assertEquals(SurfaceButton("Tak", "yes", "callback+remove", "true"), SurfaceButton.parse(configuration.stringValue("exp_buttons")).single())
    }

    @Test
    fun shutdownWithoutOpeningIsNotSerializedAsHostDefault() {
        val action = Gestures.hostAction("ignore", "timer", Gesture.TAP)
        assertEquals(IslandActionType.CALLBACK, action.type)
        assertEquals("ignore:timer", action.target)
    }

    @Test
    fun optionalLayoutAndPillFieldsReachTheSdk() {
        val item = HostPayloadFactory.item(mapOf(
            "key" to "timer", "text" to "5", "text2" to "min", "text2_solo_only" to "true", "text2_tone" to "alert",
            "line_visible" to "false", "exp_height" to "720", "exp_scrollable" to "true",
        ), mutableMapOf())
        assertNull(item.line)
        assertTrue(item.compact.last().soloOnly)
        assertEquals("alert", item.compact.last().tone)
        assertEquals(640, item.expanded?.heightDp)
        assertEquals(true, item.expanded?.scrollable)
        assertNull(HostPayloadFactory.brief(mapOf("key" to "task", "page" to "false"), mutableMapOf()).pageHeightDp)
    }

    @Test
    fun briefCardShapeAndProviderDrawingRequireHostCapability() {
        val configuration = mapOf("key" to "task", "shape" to "square", "draws_content" to "true", "card_tap" to "callback")
        val fallback = HostPayloadFactory.brief(configuration, mutableMapOf())
        assertEquals(IslandCardShape.WIDE, fallback.shape)
        assertFalse(fallback.drawsContent)
        assertNull(fallback.onTap)

        val supported = HostPayloadFactory.brief(configuration, mutableMapOf(), supportsCardShapes = true)
        assertEquals(IslandCardShape.SQUARE, supported.shape)
        assertTrue(supported.drawsContent)
        assertEquals(IslandActionType.CALLBACK, supported.onTap?.type)
        assertEquals("card_tap:task", supported.onTap?.target)
    }

    @Test
    fun obsoleteSwipesAreOmittedFromImportedConfiguration() {
        val builder = BuilderState()
        val context = RuntimeEnvironment.getApplication()
        val result = builder.load(context, """{"kind":"brief","key":"desk","swipe_left":"callback","swipe":true,"exp_scrollable":true,"expanded_tap":"callback"}""")
        assertTrue(result.contains("swipe_left"))
        assertEquals(mapOf("kind" to "brief", "key" to "desk", "expanded_tap" to "callback"), builder.buildConfiguration())
    }

    @Test
    fun compactCellConfigurationOverridesLegacyLayoutAndKeepsSdkFields() {
        val configuration = mapOf("key" to "music", "text" to "legacy", "compact_cells" to
            """[{"key":"name","text":"Track","tone":"alert","solo_only":true},{"text":"2/3"}]""")
        val cells = HostPayloadFactory.item(configuration, mutableMapOf()).compact
        assertEquals(listOf("Track", "2/3"), cells.map { it.text })
        assertEquals("music.key.name", cells.first().key)
        assertEquals("alert", cells.first().tone)
        assertTrue(cells.first().soloOnly)
        assertEquals("legacy", HostPayloadFactory.item(configuration + ("compact_cells" to "[]"), mutableMapOf()).compact.single().text)
    }

    @Test
    fun gestureAliasesAreDeduplicatedWithoutChangingTargetCase() {
        assertEquals(
            listOf("ignore", "expand:MyTimer", "expand:mytimer", "callback"),
            Gestures.tokens(" NONE, expand:MyTimer + IGNORE + EXPAND:mytimer, expand:MyTimer, open_app + tasker ", allowOpen = false),
        )
    }

    @Test
    fun emptySeparatorsDoNotChangeAuthorizedGestureActions() {
        assertEquals(listOf("callback", "open_app", "ignore"), Gestures.tokens("Tasker, +,open,OPEN_APP,+ NONE", allowOpen = true))
    }

    @Test
    fun blankGestureListDoesNotAddAnyActions() {
        assertTrue(Gestures.tokens(" , + ", allowOpen = true).isEmpty())
    }
}
