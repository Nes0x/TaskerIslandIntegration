package pl.nes0x.taskerislandintegration

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

abstract class PluginEditor internal constructor(private val block: TaskerBlock) : ComponentActivity() {
    private val draft by viewModels<BuilderViewModel>()
    private var saveNotice by mutableStateOf<Int?>(null)
    private var saveWithoutImages by mutableStateOf<IslandConfiguration?>(null)

    override fun onResume() {
        super.onResume()
        IslandBridge.refreshHost(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = draft.state
        if (!draft.initialized) {
            val previous = if (callingPackage == TASKER_PACKAGE) {
                runCatching { PluginProtocol.read(intent) }.getOrNull()?.takeIf { it.first == block }?.second.orEmpty()
            } else emptyMap()
            if (!draft.restore(this, savedInstanceState)) {
                when {
                    block == TaskerBlock.IslandAction -> {
                        if (previous.isNotEmpty()) state.openExisting(this, previous)
                    }
                    block == TaskerBlock.IslandQuery -> {
                        state.values.putAll(previous)
                        if (previous.isEmpty()) state.setField(IslandQueryType.FIELD, IslandQueryType.Installed.name)
                    }
                    else -> state.values.putAll(previous)
                }
            } else previous["token"]?.let { state.setField("token", it) }
            draft.initialized = true
        }
        // Match the standalone builder: deliver keyboard insets instead of letting the window pan.
        if (block == TaskerBlock.IslandAction || block == TaskerBlock.Json) enableEdgeToEdge()
        setContent {
            IslandTheme(IslandStore.theme(this)) {
                val builderOwnsBottomInset = block == TaskerBlock.IslandAction ||
                    (block == TaskerBlock.Json && state.graphicalJson)
                val safeInsets = if (builderOwnsBottomInset) {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                } else WindowInsets.safeDrawing
                Surface(Modifier.fillMaxSize().windowInsetsPadding(safeInsets)) {
                    if (block == TaskerBlock.IslandAction) {
                        BuilderScreen(state, onSave = ::save)
                    } else {
                        PluginForm(block, state, ::save)
                    }
                    val notice = saveNotice
                    if (notice != null) {
                        val cleaned = saveWithoutImages
                        AlertDialog(
                            onDismissRequest = ::dismissSaveNotice,
                            title = { Text(stringResource(if (cleaned == null) R.string.tasker_size_title else R.string.image_size_title)) },
                            text = { Text(stringResource(notice)) },
                            confirmButton = {
                                if (cleaned != null) Button(onClick = { dismissSaveNotice(); finishSave(cleaned) }) {
                                    Text(stringResource(R.string.image_size_save_without))
                                } else TextButton(onClick = ::dismissSaveNotice) {
                                    Text(stringResource(R.string.inline_close_573daf18))
                                }
                            },
                            dismissButton = {
                                if (cleaned != null) TextButton(onClick = ::dismissSaveNotice) {
                                    Text(stringResource(R.string.main_cancel))
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        draft.snapshot(this, outState)
        super.onSaveInstanceState(outState)
    }

    private fun save(configuration: IslandConfiguration) {
        // Only the OS-reported Tasker activity caller may receive the API token.
        if (callingPackage != TASKER_PACKAGE) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        val checked = checkTaskerEditorImages(block, configuration)
        if (checked.omitted) {
            saveWithoutImages = checked.configuration
            saveNotice = R.string.image_size_confirm
        } else finishSave(configuration)
    }

    private fun dismissSaveNotice() {
        saveNotice = null
        saveWithoutImages = null
    }

    private fun reportSaveSize() {
        if (block == TaskerBlock.IslandAction || draft.state.graphicalJson) {
            draft.state.report(BuilderOperation.SAVE, listOf(getString(R.string.tasker_size_reduce)), attention = true)
        } else {
            saveNotice = R.string.tasker_size_reduce
        }
    }

    private fun finishSave(configuration: IslandConfiguration) {
        // Check the whole result, including structured Tasker variable metadata, before finish().
        if (configuration.values.sumOf { it.length.toLong() } > MAX_TASKER_RESULT_BYTES / 2) {
            reportSaveSize()
            return
        }
        val intent = PluginProtocol.createConfigurationIntent(this, block, configuration + ("token" to IslandStore.token(this)))
        if (!with(PluginProtocol) { intent.fitsTaskerResultBudget() }) {
            reportSaveSize()
            return
        }
        setResult(RESULT_OK, intent)
        finish()
    }
}

@Composable
private fun PluginForm(block: TaskerBlock, state: BuilderState, save: (IslandConfiguration) -> Unit) {
    val context = LocalContext.current
    val event = block.type == TaskerBlockType.EVENT
    val values = state.values
    val selectedQuery = IslandQueryType.from(values)
    val operation = if (block == TaskerBlock.IslandQuery) selectedQuery?.operation else block.operation
    val customJson = block == TaskerBlock.Json
    val needsKey = event || operation == "active"
    val key = values["key"].orEmpty()
    val keyTooLong = needsKey && key.length > ITEM_KEY_LIMIT && !key.dynamic()
    var graphical by state::graphicalJson
    var error by remember { mutableStateOf("") }
    if (graphical) {
        BuilderScreen(state, onSave = { configuration ->
            val result = mutableMapOf("json" to state.json(configuration).toString())
            configuration["token"]?.let { result["token"] = it }
            save(result)
        })
        return
    }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PluginIcon(blockIcon(block))
            Text(stringResource(block.label), style = MaterialTheme.typography.headlineSmall)
        }
        if (event) {
            EventFilterPicker(state)
            val gesture = values[IslandEventFilter.FIELD].orEmpty()
            if (gesture in setOf("dismiss", "timeout") && !IslandBridge.essentials.extended) {
                Text(stringResource(R.string.essentials_extended_unsupported), color = MaterialTheme.colorScheme.error)
            }
            EventFilters(gesture, state, keyTooLong)
            FieldTitle(stringResource(R.string.plugin_task_variables),
                stringResource(R.string.plugin_event_support) + "\n\n" + PluginProtocol.eventVariableHelp(context))
        } else if (block.type == TaskerBlockType.QUERY || block.type == TaskerBlockType.STATE) {
            if (block == TaskerBlock.IslandQuery) QueryTypePicker(state)
            if (needsKey || operation == "items") KindFilter(state, IslandEntries.kinds)
            if (needsKey) KeyField(state, keyTooLong, event = false)
            operation?.let {
                val variable = "%ti_${selectedQuery?.output ?: it}"
                Text(stringResource(R.string.query_result, variable), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (customJson) {
            OutlinedTextField(values["json"].orEmpty(), { state.setField("json", it); error = "" },
                label = { Text(stringResource(R.string.builder_json_dialog_title)) },
                minLines = 5, modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    Text(stringResource(R.string.variable_json_hint) + "\n" + stringResource(R.string.image_size_variable_help))
                }, shape = IslandInputShape)
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = {
                val authorizationToken = values["token"]
                runCatching {
                    state.importJson(context, values["json"].orEmpty().ifBlank { "{}" })
                    if (authorizationToken != null) state.setField("token", authorizationToken)
                    graphical = true
                }.onFailure { error = it.message.orEmpty() }
            }) { Text(stringResource(R.string.plugin_open_builder)) }
        }
        Button(
            onClick = { save(values.toMap()) },
            enabled = !keyTooLong && (!customJson || !values["json"].isNullOrBlank()) &&
                (block != TaskerBlock.IslandQuery || selectedQuery != null),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            PluginIcon("save", tint = LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.plugin_save))
        }
    }
}

@Composable
private fun EventFilters(gesture: String, state: BuilderState, keyTooLong: Boolean) {
    val kinds = when (gesture) {
        "tap" -> setOf("item", "brief")
        "card_tap" -> setOf("brief")
        "long", "open", "timeout", "dismiss" -> setOf("item")
        "option" -> setOf("option")
        "button", "input", "page", "shown", "hidden", "expanded_tap" -> VIEW
        else -> IslandEntries.kinds
    }
    val supportsId = gesture in setOf("", "button", "option")
    val kind = state.values["kind"].orEmpty()
    val id = state.values["id"].orEmpty()
    val hasFilters = kind.isNotBlank() || id.isNotBlank() || !state.values["key"].isNullOrBlank()
    // Never silently drop a saved filter or broaden a profile after changing event type.
    val conflict = (kind.isNotBlank() && kind !in kinds && !kind.dynamic()) ||
        (!supportsId && id.isNotBlank())
    if (keyTooLong) Text(stringResource(R.string.plugin_key) + " · " +
        stringResource(R.string.inline_field_too_long, ITEM_KEY_LIMIT), color = MaterialTheme.colorScheme.error)
    if (conflict) Text(stringResource(R.string.filter_conflict), color = MaterialTheme.colorScheme.error)
    ExpandablePanel(stringResource(R.string.filters), initiallyExpanded = hasFilters) {
        Text(stringResource(R.string.plugin_optional_filters), style = MaterialTheme.typography.bodySmall)
        if (kinds.size > 1 || kind.isNotBlank()) KindFilter(state, kinds)
        KeyField(state, keyTooLong, event = true)
        if (supportsId || id.isNotBlank()) {
            val label = when (gesture) {
                "button" -> R.string.inline_identifier_id_6787905b
                "option" -> R.string.switch_id
                else -> R.string.plugin_identifier
            }
            OutlinedTextField(id, { state.setField("id", it) }, label = { Text(stringResource(label)) },
                supportingText = variableSupport("id", id), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = IslandInputShape)
        }
    }
}

@Composable
private fun KindFilter(state: BuilderState, kinds: Set<String>) {
    val selected = state.values["kind"].orEmpty()
    Text(stringResource(R.string.plugin_kind), style = MaterialTheme.typography.labelLarge)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf("") + kinds + selected).distinct().forEach { kind ->
            FilterChip(selected = selected == kind, onClick = { state.setField("kind", kind) },
                leadingIcon = { PluginIcon(kind.ifBlank { "items" }, Modifier.size(18.dp)) },
                label = {
                    Text(if (kind.isBlank()) stringResource(R.string.plugin_all)
                        else modeLabelResource(kind)?.let { stringResource(it) } ?: kind)
                })
        }
    }
}

@Composable
private fun KeyField(state: BuilderState, keyTooLong: Boolean, event: Boolean) {
    val value = state.values["key"].orEmpty()
    OutlinedTextField(value, { state.setField("key", it) }, label = { Text(stringResource(R.string.plugin_key)) },
        singleLine = true, modifier = Modifier.fillMaxWidth(), isError = keyTooLong,
        supportingText = when {
            keyTooLong && !event -> { { Text(stringResource(R.string.inline_field_too_long, ITEM_KEY_LIMIT)) } }
            !event && value.isBlank() -> { { Text(stringResource(R.string.query_default_key)) } }
            else -> variableSupport("key", value)
        }, shape = IslandInputShape)
}

@Composable
private fun EventFilterPicker(state: BuilderState) {
    var expanded by remember { mutableStateOf(false) }
    val gesture = state.values[IslandEventFilter.FIELD].orEmpty()
    val selected = IslandEventFilter.fromGesture(gesture)
    Text(stringResource(R.string.plugin_event_type), style = MaterialTheme.typography.titleMedium)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, shape = IslandInputShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            PluginIcon(eventIcon(gesture))
            Spacer(Modifier.width(8.dp))
            Text(if (selected != null) stringResource(selected.label) else gesture, Modifier.weight(1f))
            Text("⌄", Modifier.clearAndSetSemantics {})
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            IslandEventFilter.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    leadingIcon = { PluginIcon(eventIcon(option.gesture)) },
                    onClick = {
                        state.setField(IslandEventFilter.FIELD, option.gesture)
                        expanded = false
                    }
                )
            }
        }
    }
    val explanation = when (selected) {
        IslandEventFilter.Open -> stringResource(R.string.plugin_event_open_description)
        IslandEventFilter.Shown, IslandEventFilter.Hidden -> stringResource(R.string.plugin_event_view_description)
        IslandEventFilter.Dismiss -> stringResource(R.string.plugin_event_dismiss_description)
        IslandEventFilter.Timeout -> stringResource(R.string.plugin_event_timeout_description)
        IslandEventFilter.Expire -> stringResource(R.string.plugin_event_expire_description)
        IslandEventFilter.Any -> stringResource(R.string.plugin_event_any_description)
        else -> ""
    }
    if (explanation.isNotBlank()) Text(explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun QueryTypePicker(state: BuilderState) {
    var expanded by remember { mutableStateOf(false) }
    val selected = IslandQueryType.from(state.values)
    Text(stringResource(R.string.plugin_query_prompt), style = MaterialTheme.typography.titleMedium)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, shape = IslandInputShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            PluginIcon(selected?.icon ?: "query")
            Spacer(Modifier.width(8.dp))
            Text(if (selected != null) stringResource(selected.label) else stringResource(R.string.plugin_choose_query), Modifier.weight(1f))
            Text("⌄", Modifier.clearAndSetSemantics {})
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            IslandQueryType.entries.forEach { option ->
                DropdownMenuItem(text = { Text(stringResource(option.label)) },
                    leadingIcon = { PluginIcon(option.icon) }, onClick = {
                    state.setField(IslandQueryType.FIELD, option.name)
                    if (option !in setOf(IslandQueryType.Active, IslandQueryType.Items)) state.setField("kind", "")
                    if (option != IslandQueryType.Active) state.setField("key", "")
                    expanded = false
                })
            }
        }
    }
    if (selected == IslandQueryType.Active || selected == IslandQueryType.Items) {
        Text(stringResource(R.string.plugin_active_entry_description),
            style = MaterialTheme.typography.bodySmall)
    }
}
