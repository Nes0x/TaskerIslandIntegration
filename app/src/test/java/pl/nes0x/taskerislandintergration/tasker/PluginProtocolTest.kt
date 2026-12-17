package pl.nes0x.taskerislandintergration

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import net.dinglisch.android.tasker.TaskerPlugin
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PluginProtocolTest {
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
        runBlock(TaskerBlock.Clear)
    }

    @Test fun offlineActionReportsLocalAcceptanceSeparatelyFromDelivery() {
        val result = runBlock(TaskerBlock.Pill, "key" to "offline", "text" to "private")!!
        assertEquals("offline", result.getString("%ti_delivery"))
        assertTrue(result.getString("%ti_feedback")!!.contains(Delivery.OFFLINE.message(application)))
        assertFalse(result.getString("%ti_feedback")!!.contains("private"))
        assertEquals("true", runBlock(TaskerBlock.Active, "key" to "offline")!!.getString("%ti_active"))
        assertEquals("no_view", runBlock(TaskerBlock.Expand, "key" to "offline")!!.getString("%ti_delivery"))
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
        val configured = PluginProtocol.createConfigurationIntent(application, TaskerBlock.Pill, mapOf("key" to "battery"))
        assertEquals(IslandStore.token(application), PluginProtocol.read(configured)?.second?.get("token"))
    }

    @Test fun taskerVariablesHaveSpecificDescriptions() {
        val descriptions = PluginProtocol.relevantVariables(
            application, listOf("kind", "key", "gesture", "id", "value", "data", "installed", "connected", "version", "isfork", "active", "items()")
        ).map { it.substringAfterLast('\n') }
        assertEquals(12, descriptions.distinct().size)
        assertTrue(descriptions.all { it.isNotBlank() })
        assertFalse(descriptions.any { it == application.getString(TaskerBlock.Button.label) })
    }

    @Test fun substitutionDoesNotBreakPlainTextOrJsonQuotes() {
        val intent = config(TaskerBlock.Pill, "key" to "battery", "text" to "%BATT%")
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
        for (block in TaskerBlock.entries.filter { it.type == TaskerBlockType.CREATE }) {
            runBlock(block, "key" to block.operation, "text" to "x")
            assertEquals("true", runBlock(TaskerBlock.Active, "key" to block.operation)?.getString("%ti_active"))
            assertNotNull(runBlock(TaskerBlock.ActiveState, "key" to block.operation))
            assertEquals(block.operation, runBlock(TaskerBlock.Items, "kind" to block.operation)?.getString("%ti_items1"))
        }
        runBlock(TaskerBlock.Expand, "key" to "item")
        runBlock(TaskerBlock.Peek, "key" to "item")
        runBlock(TaskerBlock.Collapse, "key" to "item")
        runBlock(TaskerBlock.Remove, "key" to "item")
        assertNull(runBlock(TaskerBlock.ActiveState, "key" to "item"))
        runBlock(TaskerBlock.Clear)
        assertTrue(runBlock(TaskerBlock.Items)!!.isEmpty)
        runBlock(TaskerBlock.Batch, "entries" to """[{"key":"a"},{"key":"b"}]""")
        runBlock(TaskerBlock.Json, "json" to """json:{"key":"c","text":"ok"}""")
        assertEquals(3, runBlock(TaskerBlock.Items)!!.size())
        for (queryBlock in listOf(TaskerBlock.Version, TaskerBlock.Installed, TaskerBlock.Connected, TaskerBlock.Fork)) {
            assertTrue(runBlock(queryBlock)!!.containsKey("%ti_${queryBlock.operation}"))
        }
    }

    @Test fun legacyBundleWithoutVersionKeepsRawJsonAndBlankClearScope() {
        val intent = config(TaskerBlock.Json, "json" to """{"kind":"brief","key":"old","tap":"callback"}""")
        intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!.remove(TaskerFields.VERSION)
        PluginProtocol.execute(application, intent)
        assertEquals("callback", IslandStore.load(application, "brief").single().briefTap())
        runBlock(TaskerBlock.Pill, "key" to "a")
        runBlock(TaskerBlock.Clear, "kind" to "")
        assertTrue(runBlock(TaskerBlock.Items)!!.isEmpty)
    }

    @Test fun savedProfilesStillRenderTheFirst64ShorthandRows() {
        val rows = (1..65).joinToString(";") { "L$it=V" }
        for (versioned in listOf(false, true)) {
            val intent = config(TaskerBlock.Pill, "key" to "legacy", "exp_rows" to rows)
            if (!versioned) intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!.remove(TaskerFields.VERSION)
            PluginProtocol.execute(application, intent)
            val saved = IslandStore.load(application, "item").single().getValue("exp_rows")
            assertEquals(rows, saved)
            assertEquals("L64" to "V", pairs(saved, "label", "value").last())
        }
    }

    @Test fun invalidBatchAfterSubstitutionDoesNotPartiallyUpdateEntries() {
        val intent = config(TaskerBlock.Batch, "entries" to """[{"key":"first"},{"key":"%name","exp_progress":"%progress"}]""")
        val fields = intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!
        fun replace(variable: String, value: String) {
            val part = TaskerPlugin.Host.getSettingVariableReplaceKeys(fields).single { fields.getString(it) == variable }
            fields.putString(part, value)
        }
        replace("%name", "second")
        replace("%progress", "101")
        assertThrows(IllegalArgumentException::class.java) { PluginProtocol.execute(application, intent) }
        assertTrue(runBlock(TaskerBlock.Items)!!.isEmpty)
    }

    @Test fun unifiedActionsReuseCreationAndCommandBehavior() {
        for (kind in IslandEntries.kinds) {
            runBlock(TaskerBlock.IslandAction, "kind" to kind, "key" to "unified", "text" to "test")
            assertEquals("true", runBlock(TaskerBlock.Active, "kind" to kind, "key" to "unified")?.getString("%ti_active"))
            runBlock(TaskerBlock.IslandAction, "action" to "remove", "kind" to kind, "key" to "unified")
            assertEquals("false", runBlock(TaskerBlock.Active, "kind" to kind, "key" to "unified")?.getString("%ti_active"))
        }
        runBlock(TaskerBlock.Pill, "key" to "legacy", "text" to "old")
        runBlock(TaskerBlock.IslandAction, "key" to "legacy", "text" to "new")
        assertEquals("new", IslandStore.load(application, "item").single()["text"])
        runBlock(TaskerBlock.IslandAction, "action" to "clear")
        assertTrue(runBlock(TaskerBlock.Items)!!.isEmpty)
    }

    @Test fun unifiedQueriesKeepExistingResultVariables() {
        runBlock(TaskerBlock.Pill, "key" to "battery")
        for (query in IslandQueryType.entries) {
            val fields = arrayOf("kind" to "item", "key" to "battery")
            val old = runBlock(query.block, *fields)!!
            val actual = runBlock(TaskerBlock.IslandQuery, IslandQueryType.FIELD to query.name, *fields)!!
            assertEquals(old.keySet(), actual.keySet())
            old.keySet().forEach { assertEquals(old.getString(it), actual.getString(it)) }
        }
        assertTrue(runCatching { runBlock(TaskerBlock.IslandQuery, IslandQueryType.FIELD to "Clear") }.isFailure)
        assertTrue(runCatching { runBlock(TaskerBlock.IslandAction, "action" to "unknown") }.isFailure)
    }

    @Test fun filteredEventsAreCorrelatedAcrossProfiles() {
        for (block in TaskerBlock.entries.filter { it.type == TaskerBlockType.EVENT }) {
            val gesture = if (block == TaskerBlock.AnyEvent) "open" else block.operation
            PluginProtocol.emit(application, "item", "a", gesture, "ok", "1", "payload")
            val request = shadowOf(application).broadcastIntents.last { it.getStringExtra(TaskerPluginConstants.EXTRA_ACTIVITY) == block.activity }
            assertEquals("net.dinglisch.android.taskerm", request.`package`)
            fun query(key: String, identifier: String) = PluginProtocol.execute(application,
                config(block, "key" to key, "id" to identifier).putExtras(request))
            assertNull(query("other", "ok"))
            assertNull(query("a", "wrong"))
            assertEquals("payload", query("a", "ok")?.getString("%ti_data"))
            assertEquals(gesture, query("", "")?.getString("%ti_gesture"))
            assertNull(runBlock(block))
        }
    }

    @Test fun unifiedEventFiltersPreserveLegacyProfilesAndOutputs() {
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
            if (filter == IslandEventFilter.Tap) assertNull(query(TaskerBlock.Tap))
        }
        PluginProtocol.emit(application, "item", "a", "tap", "", "", "")
        val legacyRequest = shadowOf(application).broadcastIntents.last {
            it.getStringExtra(TaskerPluginConstants.EXTRA_ACTIVITY) == TaskerBlock.Tap.activity
        }
        assertEquals("tap", PluginProtocol.execute(application,
            config(TaskerBlock.Tap).putExtras(legacyRequest))?.getString("%ti_gesture"))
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
            assertTrue(runCatching { runBlock(TaskerBlock.Pill, "token" to "wrong-secret") }.isFailure)
            runBlock(TaskerBlock.Pill, "token" to "test-secret")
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
        val command = config(TaskerBlock.Pill, "key" to "spoofed", "token" to "wrong-secret")
        val query = config(TaskerBlock.Items, "token" to "wrong-secret")
        assertTrue(runCatching { PluginProtocol.execute(application, command) }.isFailure)
        assertTrue(runCatching { PluginProtocol.execute(application, query) }.isFailure)
    }

    @Test fun orderedBroadcastReturnsTaskerVariables() {
        runBlock(TaskerBlock.Pill, "key" to "alarm")
        var result: Bundle? = null
        var code = 0
        val listener = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                code = resultCode
                result = TaskerPlugin.Host.getVariablesBundle(getResultExtras(true))
            }
        }
        application.sendOrderedBroadcast(config(TaskerBlock.Active, "key" to "alarm").setClass(application, PluginReceiver::class.java),
            null, listener, null, 0, null, null)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Activity.RESULT_OK, code)
        assertEquals("true", result?.getString("%ti_active"))
    }
}
