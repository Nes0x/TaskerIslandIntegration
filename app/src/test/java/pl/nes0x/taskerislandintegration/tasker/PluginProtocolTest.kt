package pl.nes0x.taskerislandintegration.tasker

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import java.time.Duration
import net.dinglisch.android.tasker.TaskerPlugin
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.app.PluginEditor
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.islandkit.cards.configuration.ConfigurationJson
import pl.nes0x.islandkit.cards.configuration.MAX_EMBEDDED_IMAGE_CHARS
import pl.nes0x.islandkit.cards.configuration.briefTap
import pl.nes0x.islandkit.cards.configuration.hasBriefPage
import pl.nes0x.islandkit.cards.configuration.pairs
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.events.IslandEventFilter
import pl.nes0x.taskerislandintegration.events.PendingEvents
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.PluginReceiver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PluginProtocolTest {
    @Test fun emptyOrUnresolvedTargetsNeverClearOrReplaceAnotherEntry() {
        runBlock(TaskerBlock.IslandAction, "key" to "desk", "text" to "keep")
        val clear = config(TaskerBlock.IslandAction, "action" to "clear", "kind" to "%target")
        clear.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!.putString("ti_field_kind", "")
        assertTrue(runCatching { PluginProtocol.execute(application, clear) }.isFailure)
        assertTrue(runCatching { runBlock(TaskerBlock.IslandAction, "key" to "%name", "text" to "conflict") }.isFailure)
        val existing = IslandStore.load(application, "item").single()
        assertEquals("desk", existing["key"])
        assertEquals("keep", existing["text"])
    }

    @Test fun nestedTypedVariablesAndInvalidShorthandFailBeforeSavingAnyPartOfTheBatch() {
        val invalid = listOf(
            """{"exp_pages":[{"exp_rows":"%rows"}]}""",
            """{"exp_buttons":[{"label":"A","haptic":"%pulse"}]}""",
            """{"exp_rows":"=2"}""",
            """{"peek":"%pending"}""",
            """{"compact_cells":[{"key":"%name","text":"ok"}]}""",
        )
        for (entry in invalid) {
            val result = runCatching { runBlock(TaskerBlock.IslandAction, "action" to "batch",
                "entries" to """[{"key":"first"},$entry]""") }
            assertTrue(entry, result.isFailure)
            assertTrue(IslandStore.load(application, "item").isEmpty())
        }
    }

    private val application get() = RuntimeEnvironment.getApplication()
    private fun config(block: TaskerBlock, vararg fields: Pair<String, String>) =
        PluginProtocol.createConfigurationIntent(application, block, mapOf(*fields)).setAction(
            if (block.type in setOf(TaskerBlockType.STATE, TaskerBlockType.EVENT)) TaskerPluginConstants.ACTION_QUERY_CONDITION
            else TaskerPluginConstants.ACTION_FIRE_SETTING
        )

    private fun runBlock(block: TaskerBlock, vararg fields: Pair<String, String>) =
        PluginProtocol.execute(application, config(block, *fields))

    @Before fun clear() {
        IslandStore.rotateToken(application)
        IslandStore.setAllowUnauthenticatedAccess(application, false)
        runBlock(TaskerBlock.IslandAction, "action" to "clear")
    }

    @Test fun legacyBriefTapAliasSurvivesFieldFilteringAndExplicitActionWins() {
        runBlock(TaskerBlock.IslandAction, "kind" to "brief", "tap" to "callback")
        assertEquals("callback", IslandStore.load(application, "brief").single()["brief_tap"])
        runBlock(TaskerBlock.IslandAction, "kind" to "brief", "tap" to "callback", "brief_tap" to "default")
        val saved = IslandStore.load(application, "brief").single()
        assertEquals("default", saved["brief_tap"])
        assertFalse("tap" in saved)
    }

    @Test fun substitutedOversizedImageIsOmittedAndFeedbackKeepsTheRestOfTheAction() {
        val intent = config(TaskerBlock.IslandAction, "key" to "panel", "text" to "Keep me",
            "exp_image_b64" to "%panel_image", "exp_body" to "Panel")
        intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!
            .putString("ti_field_exp_image_b64", "A".repeat(MAX_EMBEDDED_IMAGE_CHARS + 1))

        val result = PluginProtocol.execute(application, intent)!!
        assertEquals("offline", result.getString("%ti_delivery"))
        assertTrue(result.getString("%ti_feedback")!!.contains(application.getString(R.string.image_size_omitted)))
        val saved = IslandStore.load(application, "item").single { it["key"] == "panel" }
        assertEquals("Keep me", saved["text"])
        assertEquals("Panel", saved["exp_body"])
        assertEquals("", saved.stringValue("exp_image_b64"))
    }

    @Test fun customJsonDropsOnlyOversizedImagesAndKeepsVariablesAndTypes() {
        val image = "A".repeat(MAX_EMBEDDED_IMAGE_CHARS + 1)
        val raw = """{"expanded":true,"exp_progress":5,"exp_pages":[{"exp_image_b64":"$image","exp_title":"%title"}],
            "compact_cells":[{"icon_b64":"$image"},{"text":"Keep"}]}"""
        val checked = checkTaskerEditorImages(TaskerBlock.Json, mapOf("json" to raw))
        val json = ConfigurationJson.parse(checked.configuration.getValue("json"))
        assertTrue(checked.omitted)
        assertEquals(true, json.get("expanded"))
        assertEquals(5, json.get("exp_progress"))
        assertEquals("%title", json.getJSONArray("exp_pages").getJSONObject(0).getString("exp_title"))
        assertEquals("", json.getJSONArray("exp_pages").getJSONObject(0).getString("exp_image_b64"))
        assertEquals(1, json.getJSONArray("compact_cells").length())
        assertEquals("Keep", json.getJSONArray("compact_cells").getJSONObject(0).getString("text"))
    }

    @Test fun validImageAndVariableAtSaveAreNotChanged() {
        val original = mapOf("icon_b64" to "A".repeat(MAX_EMBEDDED_IMAGE_CHARS), "exp_image_b64" to "%panel_image")
        val checked = checkTaskerEditorImages(TaskerBlock.IslandAction, original)
        assertFalse(checked.omitted)
        assertEquals(original, checked.configuration)
    }

    @Test fun combinedImagesAreBudgetedInSerializedTaskerResult() {
        val image = "A".repeat(MAX_EMBEDDED_IMAGE_CHARS)
        assertTrue(with(PluginProtocol) {
            config(TaskerBlock.IslandAction, "icon_b64" to image).fitsTaskerResultBudget()
        })
        assertFalse(with(PluginProtocol) {
            config(TaskerBlock.IslandAction, "icon_b64" to image, "exp_image_b64" to image).fitsTaskerResultBudget()
        })
    }

    @Test fun commandSubstitutionCannotBroadenAScopedClear() {
        runBlock(TaskerBlock.IslandAction, "key" to "keep")
        runBlock(TaskerBlock.IslandAction, "kind" to "brief", "key" to "drop")
        val state = BuilderState()
        state.importJson(application, """{"action":"%Command","kind":"brief"}""")
        val intent = config(TaskerBlock.IslandAction, *state.buildConfiguration().toList().toTypedArray())
        intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!.putString("ti_field_action", " CLEAR ")
        PluginProtocol.execute(application, intent)
        assertTrue(IslandStore.load(application, "brief").isEmpty())
        assertEquals("keep", IslandStore.load(application, "item").single()["key"])
    }

    @Test fun offlineActionReportsLocalAcceptanceSeparatelyFromDelivery() {
        val result = runBlock(TaskerBlock.IslandAction, "key" to "offline", "text" to "private")!!
        assertEquals("offline", result.getString("%ti_delivery"))
        assertTrue(result.getString("%ti_feedback")!!.contains(Delivery.OFFLINE.message(application)))
        assertFalse(result.getString("%ti_feedback")!!.contains("private"))
        assertEquals("true", runBlock(TaskerBlock.IslandQuery, "query_type" to "Active", "key" to "offline")!!.getString("%ti_active"))
        assertEquals("no_view", runBlock(TaskerBlock.IslandAction, "action" to "expand", "key" to "offline")!!.getString("%ti_delivery"))
    }

    @Test fun publishedIdentitySurvivesNamespaceChanges() {
        val published = "pl.nes0x.taskerislandintergration"
        assertEquals(published, application.packageName)
        assertEquals("pl.nes0x.taskerislandintegration.TAPPED", TaskerEvents.ACTION)
        assertEquals("$published.PluginReceiver", PluginReceiver::class.java.name)
        for (block in TaskerBlock.entries) {
            assertEquals("$published.Edit${block.name}", block.activity)
        }
    }

    @Test fun allBlocksRoundTripAndHaveAnEditor() {
        for (block in TaskerBlock.entries) {
            assertTrue(PluginEditor::class.java.isAssignableFrom(Class.forName(block.activity)))
            val intent = config(block, "key" to "%example", "token" to "private")
            assertEquals(block to mapOf("key" to "%example", "token" to "private"), PluginProtocol.read(intent))
            assertFalse(intent.getStringExtra(TaskerPluginConstants.EXTRA_STRING_BLURB)!!.contains("private"))
        }
    }

    @Test fun newlySavedPluginConfigurationsCaptureTheCurrentApiToken() {
        val configured = PluginProtocol.createConfigurationIntent(application, TaskerBlock.IslandAction, mapOf("key" to "battery"))
        assertEquals(IslandStore.token(application), PluginProtocol.read(configured)?.second?.get("token"))
    }

    @Test fun taskerVariablesHaveSpecificDescriptions() {
        val descriptions = PluginProtocol.relevantVariables(
            application, listOf("kind", "key", "gesture", "id", "value", "data", "installed", "connected", "version", "isfork", "active", "items()")
        ).map { it.substringAfterLast('\n') }
        assertEquals(12, descriptions.distinct().size)
        assertTrue(descriptions.all { it.isNotBlank() })
        assertFalse(descriptions.any { it == application.getString(IslandEventFilter.Button.label) })
    }

    @Test fun substitutionDoesNotBreakPlainTextOrJsonQuotes() {
        val intent = config(TaskerBlock.IslandAction, "key" to "battery", "text" to "%BATT%")
        val bundle = intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!
        val replacements = TaskerPlugin.Host.getSettingVariableReplaceKeys(bundle)
        assertTrue("ti_field_text" in replacements)
        assertFalse("ti_field_token" in replacements)
        assertFalse("ti_block" in replacements)
        bundle.putString("ti_field_text", "85% \"ready\"")
        PluginProtocol.execute(application, intent)
        assertEquals("85% \"ready\"", IslandStore.load(application, "item").single()["text"])
    }

    @Test fun creationQueriesAndCommands() {
        for (kind in IslandEntries.kinds) {
            runBlock(TaskerBlock.IslandAction, "kind" to kind, "key" to kind, "text" to "x")
            assertEquals("true", runBlock(TaskerBlock.IslandQuery, "query_type" to "Active", "key" to kind)?.getString("%ti_active"))
            assertNotNull(runBlock(TaskerBlock.ActiveState, "key" to kind))
            assertEquals(kind, runBlock(TaskerBlock.IslandQuery, "query_type" to "Items", "kind" to kind)?.getString("%ti_items1"))
        }
        runBlock(TaskerBlock.IslandAction, "action" to "expand", "key" to "item")
        runBlock(TaskerBlock.IslandAction, "action" to "peek", "key" to "item")
        runBlock(TaskerBlock.IslandAction, "action" to "collapse", "key" to "item")
        runBlock(TaskerBlock.IslandAction, "action" to "remove", "key" to "item")
        assertNull(runBlock(TaskerBlock.ActiveState, "key" to "item"))
        runBlock(TaskerBlock.IslandAction, "action" to "clear")
        assertTrue(runBlock(TaskerBlock.IslandQuery, "query_type" to "Items")!!.isEmpty)
        runBlock(TaskerBlock.IslandAction, "action" to "batch", "entries" to """[{"key":"a"},{"key":"b"}]""")
        runBlock(TaskerBlock.Json, "json" to """json:{"key":"c","text":"ok"}""")
        assertEquals(3, runBlock(TaskerBlock.IslandQuery, "query_type" to "Items")!!.size())
    }

    @Test fun legacyBundleWithoutVersionKeepsRawJsonAndBlankClearScope() {
        val intent = config(TaskerBlock.Json, "json" to """{"kind":"brief","key":"old","tap":"callback"}""")
        intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!.remove(TaskerFields.VERSION)
        PluginProtocol.execute(application, intent)
        assertEquals("callback", IslandStore.load(application, "brief").single().briefTap())
        runBlock(TaskerBlock.IslandAction, "key" to "a")
        runBlock(TaskerBlock.IslandAction, "action" to "clear", "kind" to "")
        assertTrue(runBlock(TaskerBlock.IslandQuery, "query_type" to "Items")!!.isEmpty)
    }

    @Test fun savedProfilesStillRenderTheFirst64ShorthandRows() {
        val rows = (1..65).joinToString(";") { "L$it=V" }
        for (versioned in listOf(false, true)) {
            val intent = config(TaskerBlock.IslandAction, "key" to "legacy", "exp_rows" to rows)
            if (!versioned) intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!.remove(TaskerFields.VERSION)
            PluginProtocol.execute(application, intent)
            val saved = IslandStore.load(application, "item").single().getValue("exp_rows")
            assertEquals(rows, saved)
            assertEquals("L64" to "V", pairs(saved, "label", "value").last())
        }
    }

    @Test fun taskerShapeAndPageExamplesResolveWithoutChangingTheCardId() {
        val intent = config(TaskerBlock.IslandAction, "kind" to "brief", "key" to "plan",
            "shape" to "%ksztalt", "page" to "%page")
        val fields = intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!
        val replacements = TaskerPlugin.Host.getSettingVariableReplaceKeys(fields).associateBy { fields.getString(it) }
        for ((shape, page) in listOf("square" to "false", "wide" to "true")) {
            fields.putString(replacements.getValue("%ksztalt"), shape)
            fields.putString(replacements.getValue("%page"), page)
            PluginProtocol.execute(application, intent)
            val card = IslandStore.load(application, "brief").single()
            assertEquals("plan", card["key"])
            assertEquals(shape, card["shape"])
            assertEquals(page.toBoolean(), card.hasBriefPage())
        }
    }

    @Test fun invalidBatchAfterSubstitutionDoesNotPartiallyUpdateEntries() {
        val intent = config(TaskerBlock.IslandAction, "action" to "batch", "entries" to """[{"key":"first"},{"key":"%name","exp_progress":"%progress"}]""")
        val fields = intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!
        fun replace(variable: String, value: String) {
            val part = TaskerPlugin.Host.getSettingVariableReplaceKeys(fields).single { fields.getString(it) == variable }
            fields.putString(part, value)
        }
        replace("%name", "second")
        replace("%progress", "101")
        assertThrows(IllegalArgumentException::class.java) { PluginProtocol.execute(application, intent) }
        assertTrue(runBlock(TaskerBlock.IslandQuery, "query_type" to "Items")!!.isEmpty)
    }

    @Test fun unifiedActionsReuseCreationAndCommandBehavior() {
        for (kind in IslandEntries.kinds) {
            runBlock(TaskerBlock.IslandAction, "kind" to kind, "key" to "unified", "text" to "test")
            assertEquals("true", runBlock(TaskerBlock.IslandQuery, "query_type" to "Active", "kind" to kind, "key" to "unified")?.getString("%ti_active"))
            runBlock(TaskerBlock.IslandAction, "action" to "remove", "kind" to kind, "key" to "unified")
            assertEquals("false", runBlock(TaskerBlock.IslandQuery, "query_type" to "Active", "kind" to kind, "key" to "unified")?.getString("%ti_active"))
        }
        runBlock(TaskerBlock.IslandAction, "key" to "legacy", "text" to "old")
        runBlock(TaskerBlock.IslandAction, "key" to "legacy", "text" to "new")
        assertEquals("new", IslandStore.load(application, "item").single()["text"])
        runBlock(TaskerBlock.IslandAction, "action" to "clear")
        assertTrue(runBlock(TaskerBlock.IslandQuery, "query_type" to "Items")!!.isEmpty)
    }

    @Test fun unifiedQueriesKeepExistingResultVariables() {
        runBlock(TaskerBlock.IslandAction, "key" to "battery")
        for ((query, output) in mapOf("Installed" to "installed", "Connected" to "connected",
            "Version" to "version", "Fork" to "isfork", "Active" to "active", "Items" to "items1")) {
            val actual = runBlock(TaskerBlock.IslandQuery, "query_type" to query, "kind" to "item", "key" to "battery")!!
            assertEquals(setOf("%ti_$output"), actual.keySet())
        }
        assertTrue(runCatching { runBlock(TaskerBlock.IslandQuery, IslandQueryType.FIELD to "Clear") }.isFailure)
        assertTrue(runCatching { runBlock(TaskerBlock.IslandAction, "action" to "unknown") }.isFailure)
    }

    @Test fun eachHostCanQueryTheSameEventButNeedsItsOwnAuthorizedBundle() {
        val before = shadowOf(application).broadcastIntents.size
        PluginProtocol.emit(application, "item", "a", "tap", "ok", "1", "private")
        val requests = shadowOf(application).broadcastIntents.drop(before)
        assertEquals(AutomationHosts.packages, requests.map { it.getPackage() })
        requests.forEach { request ->
            assertFalse(request.hasExtra("data"))
            assertFalse(request.hasExtra("token"))
            assertThrows(IllegalArgumentException::class.java) {
                PluginProtocol.execute(application, Intent(request).setAction(TaskerPluginConstants.ACTION_QUERY_CONDITION))
            }
            val result = PluginProtocol.execute(application, config(TaskerBlock.AnyEvent).putExtras(request))
            assertEquals("private", result?.getString("%ti_data"))
        }
        val count = shadowOf(application).broadcastIntents.size
        PluginProtocol.refreshStates(application)
        assertEquals(AutomationHosts.packages, shadowOf(application).broadcastIntents.drop(count).map { it.getPackage() })
    }

    @Test fun filteredEventsAreCorrelatedAcrossProfiles() {
        val block = TaskerBlock.AnyEvent
        for (gesture in IslandEventFilter.entries.map { it.gesture }.filter { it.isNotBlank() }) {
            PluginProtocol.emit(application, "item", "a", gesture, "ok", "1", "payload")
            val request = shadowOf(application).broadcastIntents.last { it.getStringExtra(TaskerPluginConstants.EXTRA_ACTIVITY) == block.activity }
            assertTrue(AutomationHosts.accepts(request.`package`))
            fun query(key: String, identifier: String) = PluginProtocol.execute(application,
                config(block, "key" to key, "id" to identifier).putExtras(request))
            assertNull(query("other", "ok"))
            assertNull(query("a", "wrong"))
            assertEquals("payload", query("a", "ok")?.getString("%ti_data"))
            assertEquals(gesture, query("", "")?.getString("%ti_gesture"))
            assertNull(runBlock(block))
        }
    }

    @Test fun unifiedEventFiltersPreserveUnfilteredProfilesAndOutputs() {
        for (filter in IslandEventFilter.entries.filter { it != IslandEventFilter.Any }) {
            PluginProtocol.emit(application, "brief", "a", filter.gesture, "ok", "1", "payload")
            val request = shadowOf(application).broadcastIntents.last {
                it.getStringExtra(TaskerPluginConstants.EXTRA_ACTIVITY) == TaskerBlock.AnyEvent.activity
            }
            fun query(block: TaskerBlock, vararg fields: Pair<String, String>) =
                PluginProtocol.execute(application, config(block, *fields).putExtras(request))
            val old = query(TaskerBlock.AnyEvent)
            assertNotNull(old)
            val selected = query(TaskerBlock.AnyEvent, IslandEventFilter.FIELD to filter.gesture,
                "kind" to "brief", "key" to "a", "id" to "ok")
            assertEquals(old!!.keySet(), selected?.keySet())
            assertEquals(filter.gesture, selected?.getString("%ti_gesture"))
            assertEquals("payload", selected?.getString("%ti_data"))
            assertNull(query(TaskerBlock.AnyEvent, IslandEventFilter.FIELD to "unknown"))
            assertNull(query(TaskerBlock.AnyEvent, IslandEventFilter.FIELD to filter.gesture, "kind" to "item"))
            assertNull(query(TaskerBlock.AnyEvent, IslandEventFilter.FIELD to filter.gesture, "key" to "other"))
            assertNull(query(TaskerBlock.AnyEvent, IslandEventFilter.FIELD to filter.gesture, "id" to "other"))
        }
    }

    @Test fun removedBlocksCannotExecuteAsCurrentActions() {
        for (name in listOf("Pill", "Clear", "Items", "Tap")) {
            val intent = config(TaskerBlock.IslandAction)
            intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!.putString("ti_block", name)
            assertNull(PluginProtocol.read(intent))
            assertThrows(IllegalArgumentException::class.java) { PluginProtocol.execute(application, intent) }
        }
    }

    @Test fun pendingEventsAreBoundedAndFreedWithoutAnotherBroadcast() {
        val pending = PendingEvents()
        val first = pending.add(mapOf("data" to "first"))
        repeat(128) { pending.add(mapOf("data" to "next")) }
        assertNull(pending[first])
        assertEquals(128, pending.size)
        val main = shadowOf(Looper.getMainLooper())
        main.idleFor(Duration.ofSeconds(30))
        val last = pending.add(mapOf("data" to "last"))
        main.idleFor(Duration.ofSeconds(31))
        assertEquals(1, pending.size)
        repeat(2) { assertEquals("last", pending[last]?.get("data")) }
        main.idleFor(Duration.ofSeconds(30))
        assertEquals(0, pending.size)
    }

    @Test fun expiredRequestsAndInvalidConfigurationAreRejected() {
        PluginProtocol.emit(application, "item", "a", "tap", "", "", "")
        val request = shadowOf(application).broadcastIntents.last()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(61))
        assertNull(PluginProtocol.execute(application, config(TaskerBlock.AnyEvent).putExtras(request)))
        assertTrue(runCatching { runBlock(TaskerBlock.Json, "json" to "{") }.isFailure)
        IslandStore.setToken(application, "test-secret")
        try {
            assertTrue(runCatching { runBlock(TaskerBlock.IslandAction, "token" to "wrong-secret") }.isFailure)
            runBlock(TaskerBlock.IslandAction, "token" to "test-secret")
            assertFalse(IslandStore.load(application, "item").single().containsKey("token"))
        } finally { IslandStore.rotateToken(application) }
    }

    @Test fun tokenIsGeneratedAndOpenAccessRequiresAnExplicitOptIn() {
        val generated = IslandStore.rotateToken(application)
        assertTrue(generated.length >= 40)
        assertTrue(IslandStore.isAuthorized(application, generated))
        assertFalse(IslandStore.isAuthorized(application, null))
        assertFalse(IslandStore.isAuthorized(application, "wrong-token"))

        IslandStore.setAllowUnauthenticatedAccess(application, true)
        assertTrue(IslandStore.isAuthorized(application, null))
        assertFalse(IslandStore.isAuthorized(application, "wrong-token"))
        IslandStore.setAllowUnauthenticatedAccess(application, false)
    }

    @Test fun unauthenticatedPluginCommandsAndQueriesAreRejected() {
        IslandStore.setToken(application, "test-secret")
        val command = config(TaskerBlock.IslandAction, "key" to "spoofed", "token" to "wrong-secret")
        val query = config(TaskerBlock.IslandQuery, "query_type" to "Items", "token" to "wrong-secret")
        assertTrue(runCatching { PluginProtocol.execute(application, command) }.isFailure)
        assertTrue(runCatching { PluginProtocol.execute(application, query) }.isFailure)
    }

    @Test fun orderedBroadcastReturnsTaskerVariables() {
        runBlock(TaskerBlock.IslandAction, "key" to "alarm")
        var result: Bundle? = null
        var code = 0
        val listener = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                code = resultCode
                result = TaskerPlugin.Host.getVariablesBundle(getResultExtras(true))
            }
        }
        application.sendOrderedBroadcast(config(TaskerBlock.IslandQuery, "query_type" to "Active", "key" to "alarm").setClass(application, PluginReceiver::class.java),
            null, listener, null, 0, null, null)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Activity.RESULT_OK, code)
        assertEquals("true", result?.getString("%ti_active"))
    }
}
