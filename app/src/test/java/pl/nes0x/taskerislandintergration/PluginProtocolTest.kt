package pl.nes0x.taskerislandintergration

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants as Api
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
    private val app get() = RuntimeEnvironment.getApplication()
    private fun config(block: Block, vararg fields: Pair<String, String>) =
        PluginProtocol.configuration(app, block, mapOf(*fields)).setAction(
            if (block.type in setOf(BlockType.STATE, BlockType.EVENT)) Api.ACTION_QUERY_CONDITION
            else Api.ACTION_FIRE_SETTING
        )

    private fun runBlock(block: Block, vararg fields: Pair<String, String>) =
        PluginProtocol.execute(app, config(block, *fields))

    @Before fun clear() {
        Store.rotateToken(app)
        Store.setAllowUnauthenticatedAccess(app, false)
        runBlock(Block.Clear)
    }

    @Test fun allBlocksRoundTripAndHaveAnEditor() {
        for (block in Block.entries) {
            assertTrue(PluginEditor::class.java.isAssignableFrom(Class.forName(block.activity)))
            val intent = config(block, "key" to "%example", "token" to "private")
            assertEquals(block to mapOf("key" to "%example", "token" to "private"), PluginProtocol.read(intent))
            assertFalse(intent.getStringExtra(Api.EXTRA_STRING_BLURB)!!.contains("private"))
        }
    }

    @Test fun newlySavedPluginConfigurationsCaptureTheCurrentApiToken() {
        val configured = PluginProtocol.configuration(app, Block.Pill, mapOf("key" to "battery"))
        assertEquals(Store.token(app), PluginProtocol.read(configured)?.second?.get("token"))
    }

    @Test fun taskerVariablesHaveSpecificDescriptions() {
        val descriptions = PluginProtocol.relevantVariables(
            app, listOf("kind", "key", "gesture", "id", "value", "data", "installed", "connected", "version", "isfork", "active", "items()")
        ).map { it.substringAfterLast('\n') }
        assertEquals(12, descriptions.distinct().size)
        assertTrue(descriptions.all { it.isNotBlank() })
        assertFalse(descriptions.any { it == app.getString(Block.Button.label) })
    }

    @Test fun substitutionDoesNotBreakPlainTextOrJsonQuotes() {
        val intent = config(Block.Pill, "key" to "battery", "text" to "%BATT%")
        val bundle = intent.getBundleExtra(Api.EXTRA_BUNDLE)!!
        val replacements = TaskerPlugin.Host.getSettingVariableReplaceKeys(bundle)
        assertTrue("ti_field_text" in replacements)
        assertFalse("ti_field_token" in replacements)
        assertFalse("ti_block" in replacements)
        bundle.putString("ti_field_text", "85% \"ready\"")
        PluginProtocol.execute(app, intent)
        assertEquals("85% \"ready\"", Store.load(app, "item").single()["text"])
    }

    @Test fun creationQueriesAndCommands() {
        for (block in Block.entries.filter { it.type == BlockType.CREATE }) {
            runBlock(block, "key" to block.operation, "text" to "x")
            assertEquals("true", runBlock(Block.Active, "key" to block.operation)?.getString("%ti_active"))
            assertNotNull(runBlock(Block.ActiveState, "key" to block.operation))
            assertEquals(block.operation, runBlock(Block.Items, "kind" to block.operation)?.getString("%ti_items1"))
        }
        runBlock(Block.Expand, "key" to "item")
        runBlock(Block.Peek, "key" to "item")
        runBlock(Block.Collapse, "key" to "item")
        runBlock(Block.Remove, "key" to "item")
        assertNull(runBlock(Block.ActiveState, "key" to "item"))
        runBlock(Block.Clear)
        assertTrue(runBlock(Block.Items)!!.isEmpty)
        runBlock(Block.Batch, "entries" to """[{"key":"a"},{"key":"b"}]""")
        runBlock(Block.Json, "json" to """json:{"key":"c","text":"ok"}""")
        assertEquals(3, runBlock(Block.Items)!!.size())
        for (b in listOf(Block.Version, Block.Installed, Block.Connected, Block.Fork)) {
            assertTrue(runBlock(b)!!.containsKey("%ti_${b.operation}"))
        }
    }

    @Test fun filteredEventsAreCorrelatedAcrossProfiles() {
        for (block in Block.entries.filter { it.type == BlockType.EVENT }) {
            val gesture = if (block == Block.AnyEvent) "open" else block.operation
            PluginProtocol.emit(app, "item", "a", gesture, "ok", "1", "payload")
            val request = shadowOf(app).broadcastIntents.last { it.getStringExtra(Api.EXTRA_ACTIVITY) == block.activity }
            assertEquals("net.dinglisch.android.taskerm", request.`package`)
            fun query(key: String, id: String) = PluginProtocol.execute(app,
                config(block, "key" to key, "id" to id).putExtras(request))
            assertNull(query("other", "ok"))
            assertNull(query("a", "wrong"))
            assertEquals("payload", query("a", "ok")?.getString("%ti_data"))
            assertEquals(gesture, query("", "")?.getString("%ti_gesture"))
            assertNull(runBlock(block))
        }
    }

    @Test fun expiredRequestsAndInvalidConfigurationAreRejected() {
        PluginProtocol.emit(app, "item", "a", "tap", "", "", "")
        val request = shadowOf(app).broadcastIntents.last()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(61))
        assertNull(PluginProtocol.execute(app, config(Block.AnyEvent).putExtras(request)))
        assertTrue(runCatching { runBlock(Block.Json, "json" to "{") }.isFailure)
        Store.setToken(app, "test-secret")
        try {
            assertTrue(runCatching { runBlock(Block.Pill, "token" to "wrong-secret") }.isFailure)
            runBlock(Block.Pill, "token" to "test-secret")
            assertFalse(Store.load(app, "item").single().containsKey("token"))
        } finally { Store.rotateToken(app) }
    }

    @Test fun tokenIsGeneratedAndOpenAccessRequiresAnExplicitOptIn() {
        val generated = Store.rotateToken(app)
        assertTrue(generated.length >= 40)
        assertTrue(Store.isAuthorized(app, generated))
        assertFalse(Store.isAuthorized(app, null))
        assertFalse(Store.isAuthorized(app, "wrong-token"))

        Store.setAllowUnauthenticatedAccess(app, true)
        assertTrue(Store.isAuthorized(app, null))
        assertFalse(Store.isAuthorized(app, "wrong-token"))
        Store.setAllowUnauthenticatedAccess(app, false)
    }

    @Test fun unauthenticatedPluginCommandsAndQueriesAreRejected() {
        Store.setToken(app, "test-secret")
        val command = config(Block.Pill, "key" to "spoofed", "token" to "wrong-secret")
        val query = config(Block.Items, "token" to "wrong-secret")
        assertTrue(runCatching { PluginProtocol.execute(app, command) }.isFailure)
        assertTrue(runCatching { PluginProtocol.execute(app, query) }.isFailure)
    }

    @Test fun orderedBroadcastReturnsTaskerVariables() {
        runBlock(Block.Pill, "key" to "alarm")
        var result: Bundle? = null
        var code = 0
        val listener = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                code = resultCode
                result = TaskerPlugin.Host.getVariablesBundle(getResultExtras(true))
            }
        }
        app.sendOrderedBroadcast(config(Block.Active, "key" to "alarm").setClass(app, PluginReceiver::class.java),
            null, listener, null, 0, null, null)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Activity.RESULT_OK, code)
        assertEquals("true", result?.getString("%ti_active"))
    }
}
