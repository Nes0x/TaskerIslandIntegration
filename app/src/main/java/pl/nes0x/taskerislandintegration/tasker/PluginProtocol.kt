package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Parcel
import android.os.SystemClock
import android.widget.Toast
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import net.dinglisch.android.tasker.TaskerPlugin
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.events.PendingEvents
import pl.nes0x.taskerislandintegration.events.IslandEventFilter
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.CardEventData
import pl.nes0x.islandkit.cards.configuration.CheckedImages
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.MAX_TASKER_RESULT_BYTES
import pl.nes0x.islandkit.cards.configuration.checkEmbeddedImages
import pl.nes0x.islandkit.cards.configuration.normalizeBriefTap
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.islandkit.cards.configuration.validation.actionLabelResource
import pl.nes0x.islandkit.cards.configuration.validation.configurationMode
import pl.nes0x.islandkit.cards.configuration.validation.modeLabelResource
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.IslandCommand
import pl.nes0x.taskerislandintegration.storage.IslandStore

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
    private val eventKeys = CardEventData.names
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
            TaskerBlock.IslandAction -> configuration.stringValue(CardCommand.FIELD).takeIf { it.isNotBlank() }?.let { action ->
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
            val description = context.getString(requireNotNull(variableDescriptions[output]) { context.getString(R.string.unknown_tasker_variable, output) })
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

    fun emit(context: Context, kind: String, key: String, gesture: String, identifier: String, value: String, data: String) =
        emit(context, CardEventData(kind, key, gesture, identifier, value, data))

    fun emit(context: Context, event: CardEventData) {
        request(context, TaskerBlock.AnyEvent, pending.add(event.fields()))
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
        if (!configuration.matchesEvent(entry, IslandEventFilter.FIELD)) return null
        return Bundle().apply { entry.forEach { (variableName, variableValue) -> putString("%ti_$variableName", variableValue) } }
    }

    fun execute(context: Context, intent: Intent): Bundle? {
        val bundle = requireNotNull(intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)) { context.getString(R.string.invalid_configuration) }
        require(IslandStore.isAuthorized(context, TaskerFields.token(bundle)?.takeIf(String::isNotBlank))) {
            context.getString(R.string.invalid_tasker_token)
        }
        val (block, configuration) = requireNotNull(read(bundle)) { context.getString(R.string.invalid_configuration) }
        val condition = block.type == TaskerBlockType.EVENT || block.type == TaskerBlockType.STATE
        require(intent.action == if (condition) TaskerPluginConstants.ACTION_QUERY_CONDITION else TaskerPluginConstants.ACTION_FIRE_SETTING) { context.getString(R.string.invalid_configuration) }
        return when (block.type) {
            TaskerBlockType.EVENT -> eventResult(configuration, intent)
            TaskerBlockType.QUERY, TaskerBlockType.STATE -> queryResult(context, block, configuration)
            TaskerBlockType.COMMAND -> executeCommand(context, block, configuration)
        }
    }

    private fun executeCommand(context: Context, block: TaskerBlock, configuration: IslandConfiguration): Bundle {
        // Re-evaluate visibility after variable substitution. Custom JSON uses the raw command validator.
        val checked = if (block == TaskerBlock.Json) {
            val json = checkTaskerEditorImages(block, configuration)
            CheckedImages(parseConfiguration(context, json.configuration.stringValue("json")) - "token", json.omitted)
        } else checkEmbeddedImages(configuration - "token")
        val effective = if (block == TaskerBlock.Json) checked.configuration else {
            val mode = configurationMode(context, checked.configuration)
            val fields = if (mode == "brief" && "tap" in checked.configuration) {
                checked.configuration.toMutableMap().apply { normalizeBriefTap() }
            } else checked.configuration
            BuilderRules(mode, fields).payload()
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
