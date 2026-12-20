package pl.nes0x.taskerislandintegration

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Parcel
import android.os.SystemClock
import android.widget.Toast
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import net.dinglisch.android.tasker.TaskerPlugin

internal object PluginProtocol {
    private const val BLOCK = "ti_block"
    private const val IMAGE_NOTICE_INTERVAL_MS = 60_000L
    private var nextImageNoticeAt = 0L // The broadcast receiver runs on the main thread.

    private fun reportOmittedImage(context: Context, notice: String) {
        val now = SystemClock.elapsedRealtime()
        if (now < nextImageNoticeAt) return
        nextImageNoticeAt = now + IMAGE_NOTICE_INTERVAL_MS
        IslandBridge.note(notice)
        Toast.makeText(context.applicationContext, notice, Toast.LENGTH_SHORT).show()
    }
    private val eventKeys = listOf("kind", "key", "gesture", "id", "value", "data")
    private val variableDescriptions = mapOf(
        "delivery" to R.string.variable_delivery_description,
        "feedback" to R.string.variable_feedback_description,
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

    fun eventVariableHelp(context: Context) = eventKeys.joinToString("\n") { name ->
        "%ti_$name · ${context.getString(variableDescriptions.getValue(name))}"
    }

    internal fun configurationBundle(block: TaskerBlock, configuration: IslandConfiguration) = Bundle().apply {
        putString(BLOCK, block.name)
        TaskerPlugin.Setting.setVariableReplaceKeys(this, TaskerFields.write(this, configuration))
    }

    fun createConfigurationIntent(context: Context, block: TaskerBlock, configuration: IslandConfiguration): Intent {
        val configuredValues = if (configuration["token"].isNullOrBlank()) configuration + ("token" to IslandStore.token(context)) else configuration
        val fields = configurationBundle(block, configuredValues)
        val query = IslandQueryType.from(configuration).takeIf { block == TaskerBlock.IslandQuery }
        val outputs = when {
            block == TaskerBlock.IslandQuery -> listOfNotNull(query?.output)
            block.type == TaskerBlockType.EVENT -> eventKeys
            block.type == TaskerBlockType.STATE -> listOf(block.operation)
            else -> listOf("delivery", "feedback")
        }
        val title = context.getString(block.label)
        val eventFilter = if (block == TaskerBlock.AnyEvent) {
            configuration.stringValue(IslandEventFilter.FIELD).takeIf { it.isNotBlank() }?.let { gesture ->
                IslandEventFilter.fromGesture(gesture)?.let { context.getString(it.label) } ?: gesture
            }.orEmpty()
        } else ""
        val operation = when (block) {
            TaskerBlock.IslandAction -> configuration.stringValue("action").takeIf { it.isNotBlank() }?.let { action ->
                actionLabelResource(action)?.let(context::getString) ?: action
            }
                ?: modeLabelResource(configurationMode(context, configuration))?.let(context::getString)
                    ?: configurationMode(context, configuration)
            TaskerBlock.IslandQuery -> query?.let { context.getString(it.label) }.orEmpty()
            else -> eventFilter
        }
        val kind = configuration.stringValue("kind")
        val type = modeLabelResource(kind)?.let(context::getString) ?: kind
        val summary = listOf(title, operation, type.takeUnless { it == operation }.orEmpty(),
            configuration.stringValue("key"), configuration.stringValue("id")).filter { it.isNotBlank() }
        return Intent().apply {
            putExtra(TaskerPluginConstants.EXTRA_BUNDLE, fields)
            putExtra(TaskerPluginConstants.EXTRA_STRING_BLURB, summary.joinToString(" · ").take(120))
            TaskerPlugin.addRelevantVariableList(this, relevantVariables(context, outputs))
            if (block.type !in setOf(TaskerBlockType.EVENT, TaskerBlockType.STATE)) {
                TaskerPlugin.Setting.requestTimeoutMS(this, 5000)
            }
        }
    }

    internal fun Intent.fitsTaskerResultBudget(): Boolean {
        val parcel = Parcel.obtain()
        return try {
            writeToParcel(parcel, 0)
            parcel.dataSize() <= MAX_TASKER_RESULT_BYTES
        } finally {
            parcel.recycle()
        }
    }

    internal fun relevantVariables(context: Context, outputs: List<String>): Array<String> =
        outputs.map { output ->
            val description = context.getString(requireNotNull(variableDescriptions[output]) { "Unknown Tasker variable: $output" })
            "%ti_$output\n$output\n$description"
        }.toTypedArray()

    fun read(intent: Intent): Pair<TaskerBlock, IslandConfiguration>? {
        val bundle = intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE) ?: return null
        return read(bundle)
    }

    private fun read(bundle: Bundle): Pair<TaskerBlock, IslandConfiguration>? {
        val block = TaskerBlock.entries.find { it.name == bundle.getString(BLOCK) } ?: return null
        return block to TaskerFields.read(bundle)
    }

    private fun request(context: Context, block: TaskerBlock, nonce: String? = null) {
        val request = Intent(TaskerPluginConstants.ACTION_REQUEST_QUERY).setPackage(TASKER_PACKAGE)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra(TaskerPluginConstants.EXTRA_ACTIVITY, block.activity)
        if (nonce != null) {
            TaskerPlugin.Event.addPassThroughMessageID(request)
            TaskerPlugin.Event.addPassThroughData(request, Bundle().apply { putString("ti_nonce", nonce) })
        }
        context.sendBroadcast(request)
    }

    private val pending = PendingEvents()

    fun emit(context: Context, kind: String, key: String, gesture: String, identifier: String, value: String, data: String) {
        val event = mapOf("kind" to kind, "key" to key, "gesture" to gesture, "id" to identifier, "value" to value, "data" to data)
        val nonce = pending.add(event)
        request(context, TaskerBlock.AnyEvent, nonce)
    }

    fun refreshStates(context: Context, hostChanged: Boolean = false) {
        request(context, TaskerBlock.ActiveState)
        if (hostChanged) {
            request(context, TaskerBlock.ConnectedState)
            request(context, TaskerBlock.InstalledState)
            request(context, TaskerBlock.ForkState)
        }
    }

    private fun eventResult(configuration: IslandConfiguration, intent: Intent): Bundle? {
        val nonce = TaskerPlugin.Event.retrievePassThroughData(intent)?.getString("ti_nonce") ?: return null
        val entry = pending[nonce] ?: return null
        val filter = configuration.stringValue(IslandEventFilter.FIELD)
        if (filter.isNotBlank() && filter != entry["gesture"]) return null
        if (listOf("kind", "key", "id").any { configuration.stringValue(it).isNotBlank() && configuration[it] != entry[it] }) return null
        return Bundle().apply { entry.forEach { (variableName, variableValue) -> putString("%ti_$variableName", variableValue) } }
    }

    private fun status(context: Context, operation: String, configuration: IslandConfiguration): Bundle {
        val host by lazy { EssentialsHost.detect(context) }
        val now = System.currentTimeMillis()
        val kindFilter = configuration.stringValue("kind")
        fun activeKeys() = IslandEntries.kinds.asSequence()
            .filter { kindFilter.isBlank() || it == kindFilter }
            .flatMap { IslandStore.load(context, it) }
            .filter { IslandEntries.isLive(it, now) }
            .map { it.stringValue("key") }
        return Bundle().apply {
            if (operation == "items") {
                activeKeys().forEachIndexed { index, key -> putString("%ti_items${index + 1}", key) }
            } else {
                val value = when (operation) {
                    "installed" -> (host.publisher != Publisher.ABSENT).toString()
                    "connected" -> IslandBridge.connected.toString()
                    "version" -> host.version
                    "isfork" -> (host.publisher == Publisher.NES0X).toString()
                    "active" -> (IslandEntries.targetKey(configuration) in activeKeys()).toString()
                    else -> error("Invalid query")
                }
                putString("%ti_${operation}", value)
            }
        }
    }

    fun execute(context: Context, intent: Intent): Bundle? {
        val bundle = requireNotNull(intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE))
        require(IslandStore.isAuthorized(context, TaskerFields.token(bundle)?.takeIf(String::isNotBlank))) {
            context.getString(R.string.invalid_tasker_token)
        }
        val (block, configuration) = requireNotNull(read(bundle))
        val condition = block.type == TaskerBlockType.EVENT || block.type == TaskerBlockType.STATE
        require(intent.action == if (condition) TaskerPluginConstants.ACTION_QUERY_CONDITION else TaskerPluginConstants.ACTION_FIRE_SETTING)
        if (block.type == TaskerBlockType.EVENT) return eventResult(configuration, intent)
        if (block.type == TaskerBlockType.QUERY || condition) {
            val target = if (block == TaskerBlock.IslandQuery) {
                requireNotNull(IslandQueryType.from(configuration)) {
                    context.getString(R.string.plugin_query_prompt)
                }.operation
            } else block.operation
            val result = status(context, target, configuration)
            return result.takeIf { !condition || it.getString("%ti_$target") == "true" }
        }
        // Re-evaluate visibility after variable substitution. Custom JSON uses the raw command validator.
        val checked = if (block == TaskerBlock.Json) {
            val json = checkTaskerEditorImages(block, configuration)
            CheckedImages(parseConfiguration(context, json.configuration.stringValue("json")) - "token", json.omitted)
        } else checkEmbeddedImages(configuration - "token")
        val effective = if (block == TaskerBlock.Json) checked.configuration else {
            BuilderRules(configurationMode(context, checked.configuration), checked.configuration).payload()
        }
        // Preserve the acceptance code for existing profiles. These outputs are a snapshot at dispatch.
        val result = IslandBridge.submit(context, IslandCommand.parse(context, effective))
        val imageNotice = if (checked.omitted) context.getString(R.string.image_size_omitted) else ""
        if (checked.omitted) reportOmittedImage(context, imageNotice)
        return Bundle().apply {
            val delivery = result.deliveryCode()
            putString("%ti_delivery", if (checked.omitted && delivery == "sent") "partial" else delivery)
            putString("%ti_feedback", listOf(result.message(context), imageNotice).filter { it.isNotBlank() }.joinToString(" "))
        }
    }
}

abstract class PluginReceiverBase : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TaskerPluginConstants.ACTION_FIRE_SETTING && intent.action != TaskerPluginConstants.ACTION_QUERY_CONDITION) return
        val condition = intent.action == TaskerPluginConstants.ACTION_QUERY_CONDITION
        val output = Bundle()
        val code = try {
            val variables = PluginProtocol.execute(context, intent)
            if (variables != null) TaskerPlugin.addVariableBundle(output, variables)
            when {
                !condition -> TaskerPlugin.Setting.RESULT_CODE_OK
                variables != null -> TaskerPluginConstants.RESULT_CONDITION_SATISFIED
                else -> TaskerPluginConstants.RESULT_CONDITION_UNSATISFIED
            }
        } catch (exception: Exception) {
            TaskerPlugin.addVariableBundle(output, Bundle().apply {
                putString("%err", "1")
                putString("%errmsg", exception.message ?: context.getString(R.string.invalid_configuration))
            })
            if (condition) TaskerPluginConstants.RESULT_CONDITION_UNSATISFIED else TaskerPlugin.Setting.RESULT_CODE_FAILED
        }
        if (isOrderedBroadcast) setResult(code, null, output)
    }
}
