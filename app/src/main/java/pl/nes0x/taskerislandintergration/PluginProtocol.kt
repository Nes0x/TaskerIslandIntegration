package pl.nes0x.taskerislandintergration

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants as LocaleApi
import net.dinglisch.android.tasker.TaskerPlugin
import java.util.UUID

internal object PluginProtocol {
    private const val BLOCK = "ti_block"
    private const val TASKER = "net.dinglisch.android.taskerm"
    private val eventKeys = listOf("kind", "key", "gesture", "id", "value", "data")
    private val variableDescriptions = mapOf(
        "kind" to R.string.variable_kind_description,
        "key" to R.string.variable_key_description,
        "gesture" to R.string.variable_gesture_description,
        "id" to R.string.variable_id_description,
        "value" to R.string.variable_value_description,
        "data" to R.string.variable_data_description,
        "installed" to R.string.variable_installed_description,
        "connected" to R.string.variable_connected_description,
        "version" to R.string.variable_version_description,
        "isfork" to R.string.variable_fork_description,
        "active" to R.string.variable_active_description,
        "items()" to R.string.variable_items_description,
    )

    fun configuration(ctx: Context, block: Block, spec: Spec): Intent {
        val configuredSpec = if (spec["token"].isNullOrBlank()) spec + ("token" to Store.token(ctx)) else spec
        val fields = Bundle().apply {
            putString(BLOCK, block.name)
            TaskerPlugin.Setting.setVariableReplaceKeys(this, TaskerFields.write(this, configuredSpec))
        }
        val outputs = when (block.type) {
            BlockType.EVENT -> eventKeys
            BlockType.QUERY, BlockType.STATE -> listOf(if (block == Block.Items) "items()" else block.operation)
            else -> emptyList()
        }
        val title = ctx.getString(block.label)
        val summary = listOf(title, spec.s("kind"), spec.s("key"), spec.s("id")).filter { it.isNotBlank() }
        return Intent().apply {
            putExtra(LocaleApi.EXTRA_BUNDLE, fields)
            putExtra(LocaleApi.EXTRA_STRING_BLURB, summary.joinToString(" · ").take(120))
            TaskerPlugin.addRelevantVariableList(this, relevantVariables(ctx, outputs))
            if (block.type !in setOf(BlockType.EVENT, BlockType.STATE)) {
                TaskerPlugin.Setting.requestTimeoutMS(this, 5000)
            }
        }
    }

    internal fun relevantVariables(ctx: Context, outputs: List<String>): Array<String> =
        outputs.map { output ->
            val description = ctx.getString(requireNotNull(variableDescriptions[output]) { "Unknown Tasker variable: $output" })
            "%ti_$output\n$output\n$description"
        }.toTypedArray()

    fun read(intent: Intent): Pair<Block, Spec>? {
        val bundle = intent.getBundleExtra(LocaleApi.EXTRA_BUNDLE) ?: return null
        val block = Block.entries.find { it.name == bundle.getString(BLOCK) } ?: return null
        return block to TaskerFields.read(bundle)
    }

    private fun request(ctx: Context, block: Block, nonce: String? = null) {
        val request = Intent(LocaleApi.ACTION_REQUEST_QUERY).setPackage(TASKER)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra(LocaleApi.EXTRA_ACTIVITY, block.activity)
        if (nonce != null) {
            TaskerPlugin.Event.addPassThroughMessageID(request)
            TaskerPlugin.Event.addPassThroughData(request, Bundle().apply { putString("ti_nonce", nonce) })
        }
        ctx.sendBroadcast(request)
    }

    // One request can be queried by multiple Tasker profiles. Never accept event data from the caller.
    private data class Pending(val time: Long, val fields: Spec)
    private val pending = linkedMapOf<String, Pending>()

    private fun matches(block: Block, event: Spec): Boolean =
        block.type == BlockType.EVENT && (block == Block.AnyEvent || block.operation == event["gesture"]) &&
            (block !in setOf(Block.Tap, Block.LongPress) || event["kind"] == "item")

    fun emit(ctx: Context, kind: String, key: String, gesture: String, id: String, value: String, data: String) {
        val event = mapOf("kind" to kind, "key" to key, "gesture" to gesture, "id" to id, "value" to value, "data" to data)
        val nonce = UUID.randomUUID().toString()
        val now = SystemClock.elapsedRealtime()
        pending.entries.removeAll { now - it.value.time > 60_000 }
        if (pending.size >= 128) pending.remove(pending.keys.first())
        pending[nonce] = Pending(now, event)
        Block.entries.filter { matches(it, event) }.forEach { request(ctx, it, nonce) }
    }

    fun refreshStates(ctx: Context, hostChanged: Boolean = false) {
        request(ctx, Block.ActiveState)
        if (hostChanged) {
            request(ctx, Block.ConnectedState)
            request(ctx, Block.InstalledState)
            request(ctx, Block.ForkState)
        }
    }

    private fun eventResult(block: Block, spec: Spec, intent: Intent): Bundle? {
        val nonce = TaskerPlugin.Event.retrievePassThroughData(intent)?.getString("ti_nonce") ?: return null
        val entry = pending[nonce] ?: return null
        if (SystemClock.elapsedRealtime() - entry.time > 60_000 || !matches(block, entry.fields)) return null
        if (listOf("kind", "key", "id").any { spec.s(it).isNotBlank() && spec[it] != entry.fields[it] }) return null
        return Bundle().apply { entry.fields.forEach { (k, v) -> putString("%ti_$k", v) } }
    }

    private fun status(ctx: Context, block: Block, spec: Spec): Bundle {
        val host by lazy { EssentialsHost.detect(ctx) }
        val now = System.currentTimeMillis()
        val items by lazy {
            IslandEntries.kinds.filter { spec.s("kind").isBlank() || it == spec["kind"] }.flatMap { kind ->
                Store.load(ctx, kind).filter { IslandEntries.isLive(it, now) }.map { it.s("key") }
            }
        }
        return Bundle().apply {
            if (block == Block.Items) {
                items.forEachIndexed { index, key -> putString("%ti_items${index + 1}", key) }
            } else {
                val value = when (block.operation) {
                    "installed" -> (host.publisher != Publisher.ABSENT).toString()
                    "connected" -> IslandBridge.connected.toString()
                    "version" -> host.version
                    "isfork" -> (host.publisher == Publisher.NES0X).toString()
                    "active" -> (IslandEntries.targetKey(spec) in items).toString()
                    else -> error("Invalid query")
                }
                putString("%ti_${block.operation}", value)
            }
        }
    }

    fun execute(ctx: Context, intent: Intent): Bundle? {
        val bundle = requireNotNull(intent.getBundleExtra(LocaleApi.EXTRA_BUNDLE))
        require(Store.isAuthorized(ctx, TaskerFields.token(bundle)?.takeIf(String::isNotBlank))) {
            tr("Nieprawidłowy token Taskera.", "Invalid Tasker token.")
        }
        val (block, spec) = requireNotNull(read(intent))
        val condition = block.type == BlockType.EVENT || block.type == BlockType.STATE
        require(intent.action == if (condition) LocaleApi.ACTION_QUERY_CONDITION else LocaleApi.ACTION_FIRE_SETTING)
        val input = when {
            block == Block.Json -> jsonToSpec(spec.s("json").trim().removePrefix("json:"))
            block.type == BlockType.CREATE -> (spec - "action") + ("kind" to block.operation)
            block.type == BlockType.COMMAND -> spec + ("action" to block.operation)
            else -> spec
        }
        if (block.type == BlockType.EVENT) return eventResult(block, spec, intent)
        if (block.type == BlockType.QUERY || condition) {
            val result = status(ctx, block, spec)
            return result.takeIf { !condition || it.getString("%ti_${block.operation}") == "true" }
        }
        val current = intent.getBundleExtra(LocaleApi.EXTRA_BUNDLE)?.getInt(TaskerFields.VERSION) == 1
        val effective = if (current && block.type in setOf(BlockType.CREATE, BlockType.COMMAND)) {
            val rules = BuilderRules(BuilderJson.mode(input), input)
            val errors = rules.errors(runtime = true)
            require(errors.isEmpty()) { errors.joinToString() }
            if (block == Block.Json) input else rules.payload()
        } else input
        IslandBridge.handle(ctx, effective - "token")
        return Bundle()
    }
}

class PluginReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LocaleApi.ACTION_FIRE_SETTING && intent.action != LocaleApi.ACTION_QUERY_CONDITION) return
        val condition = intent.action == LocaleApi.ACTION_QUERY_CONDITION
        val output = Bundle()
        val code = try {
            val vars = PluginProtocol.execute(context, intent)
            if (vars != null) TaskerPlugin.addVariableBundle(output, vars)
            when {
                !condition -> TaskerPlugin.Setting.RESULT_CODE_OK
                vars != null -> LocaleApi.RESULT_CONDITION_SATISFIED
                else -> LocaleApi.RESULT_CONDITION_UNSATISFIED
            }
        } catch (e: Exception) {
            TaskerPlugin.addVariableBundle(output, Bundle().apply {
                putString("%err", "1")
                putString("%errmsg", e.message ?: tr("Błąd konfiguracji", "Invalid configuration"))
            })
            if (condition) LocaleApi.RESULT_CONDITION_UNSATISFIED else TaskerPlugin.Setting.RESULT_CODE_FAILED
        }
        if (isOrderedBroadcast) setResult(code, null, output)
    }
}
