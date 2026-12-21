package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import org.json.JSONObject
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperation
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperationFeedback
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.configuration.SurfaceRow
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.builderLegacyAlias
import pl.nes0x.taskerislandintegration.configuration.flagValue
import pl.nes0x.taskerislandintegration.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.host.extendedFields
import pl.nes0x.taskerislandintegration.island.CommandResult
import pl.nes0x.taskerislandintegration.island.IslandCommand

internal class BuilderViewModel : ViewModel() {
    var recovery: java.io.File? = null
    override fun onCleared() { recovery?.delete() }
    var initialized = false
    val state = BuilderState()
}

class BuilderState {
    var mode by mutableStateOf("item")
    var step by mutableIntStateOf(0)
    val values = mutableStateMapOf<String, String>()
    val buttons = mutableStateListOf<SurfaceButton>()
    val rows = mutableStateListOf<SurfaceRow>()

    fun setField(fieldName: String, fieldValue: String) {
        if (fieldValue.isEmpty()) values.remove(fieldName) else values[fieldName] = fieldValue
        if (mode == "item" && fieldValue.flagValue() == true) {
            val other = when (fieldName) {
                "peek" -> "expand"
                "expand" -> "peek"
                else -> return
            }
            // Only replace an explicit choice, never a Tasker variable.
            if (values.booleanValue(other)) values[other] = "false"
        }
    }

    internal fun setVisibleField(key: String, value: String) {
        setField(key, value)
        builderLegacyAlias(mode, key)?.let(values::remove)
    }

    internal val operationFeedback = mutableStateMapOf<BuilderOperation, BuilderOperationFeedback>()
    private var feedbackSequence = 0L

    internal fun report(
        operation: BuilderOperation,
        messages: List<String>,
        attention: Boolean = false,
    ) {
        operationFeedback[operation] = BuilderOperationFeedback(++feedbackSequence, messages, attention)
    }

    internal fun clearFeedback(operation: BuilderOperation) {
        operationFeedback.remove(operation)
    }

    internal var testCommand by mutableStateOf<IslandCommand?>(null)
        private set
    internal var testResult by mutableStateOf<CommandResult?>(null)
    internal var testSequence by mutableStateOf(0L)
        private set

    internal fun reportTest(context: Context, command: IslandCommand, result: CommandResult?) {
        testCommand = command.takeIf { result != null }
        testResult = result
        testSequence = ++feedbackSequence
        if (result == null) report(BuilderOperation.TEST, listOf(context.getString(R.string.review_failed)), attention = true)
        else clearFeedback(BuilderOperation.TEST)
    }

    var dialog by mutableStateOf("")
    var rejectedSource by mutableStateOf<String?>(null)
        private set
    var editingJson by mutableStateOf<String?>(null)
    var pendingFile by mutableStateOf("")
    var graphicalJson by mutableStateOf(false)
    var projectIdentifier by mutableStateOf<String?>(null)
    var portable by mutableStateOf(false)
    private var original by mutableStateOf(JSONObject())
    var unsupported by mutableStateOf<List<String>>(emptyList())
        private set

    internal fun restoreValues(jsonObject: JSONObject, unknown: List<String>, rejected: String?) {
        rejectedSource = rejected
        original = jsonObject
        values.putAll(parseConfiguration(jsonObject))
        unsupported = unknown
    }

    internal fun acknowledgeUnknown() { unsupported = emptyList() }

    internal fun openExisting(context: Context, previous: IslandConfiguration) {
        val source = ConfigurationJson.raw(previous - "token")
        runCatching { importJson(context, source) }.onFailure {
            reset("item")
            rejectedSource = source
            editingJson = source
            dialog = "import"
            unsupported = listOf(it.message.orEmpty())
        }
        previous["token"]?.let { values["token"] = it }
    }

    fun reset(newMode: String) {
        mode = newMode
        values.clear()
        buttons.clear()
        rows.clear()
        rejectedSource = null
        projectIdentifier = null
        portable = false
        original = JSONObject()
        unsupported = emptyList()
    }

    internal fun draft() = draftFields(values, buttons, rows)

    // Snapshot reads invalidate this only on a field, list or mode change.
    private val currentRules by derivedStateOf { BuilderRules(mode, draft()) }
    internal fun rules() = currentRules
    fun buildConfiguration(): IslandConfiguration = rules().payload()
    internal fun errors(context: Context, rules: BuilderRules = rules()): List<String> = buildList {
        addAll(rules.errors(context))
        if (rules.surface && buttons.any { it.label.isBlank() }) add(context.getString(R.string.inline_enter_button_labels_94db1118))
        if (rules.surface && rows.any { it.label.isBlank() }) add(context.getString(R.string.inline_enter_row_labels_f4c628a6))
    }
    internal fun json(configuration: IslandConfiguration = buildConfiguration()) = ConfigurationJson.encode(configuration, original)

    internal fun importJson(context: Context, text: String, acceptUnknown: Boolean = false) =
        applyImport(DraftImport.parse(context, text, acceptUnknown))

    internal fun applyImport(draft: DraftImport) {
        reset(draft.mode)
        portable = draft.values.keys.any { it in extendedFields }
        original = draft.original
        unsupported = draft.unknown
        values.putAll(draft.values)
        buttons.addAll(draft.buttons)
        rows.addAll(draft.rows)
    }

    fun load(context: Context, text: String): String = try {
        importJson(context, text, acceptUnknown = true)
        if (unsupported.isEmpty()) context.getString(R.string.inline_loaded_b73f304a) else
            context.getString(R.string.inline_skipped_fields_5f56df1f) + " · " + unsupported.joinToString()
    } catch (exception: Exception) {
        context.getString(R.string.inline_invalid_json_1_s_af89acca, exception.message)
    }

}
