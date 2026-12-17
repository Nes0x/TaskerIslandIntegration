package pl.nes0x.taskerislandintergration

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
    private val command = block.operation.takeIf { block.type == TaskerBlockType.COMMAND && block !in setOf(TaskerBlock.Json, TaskerBlock.IslandAction) }
    private val draft by viewModels<BuilderViewModel>()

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
                        if (previous.isNotEmpty()) {
                            val source = org.json.JSONObject(previous - "token").toString()
                            runCatching { state.importJson(this, source) }.onFailure {
                                state.reset("item")
                                state.restoreValues(org.json.JSONObject(), listOf(it.message.orEmpty()), source)
                                state.editingJson = source
                                state.dialog = "import"
                            }
                            previous["token"]?.let { state.setField("token", it) }
                        }
                    }
                    block == TaskerBlock.IslandQuery -> {
                        state.values.putAll(previous)
                        if (previous.isEmpty()) state.setField(IslandQueryType.FIELD, IslandQueryType.Installed.name)
                    }
                    block.type == TaskerBlockType.CREATE -> state.openExisting(this, block.operation, previous)
                    command != null -> {
                        state.reset("action")
                        state.values.putAll(previous + ("action" to command))
                    }
                    else -> state.values.putAll(previous)
                }
            } else previous["token"]?.let { state.setField("token", it) }
            draft.initialized = true
        }
        setContent {
            IslandTheme(IslandStore.theme(this)) {
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                    if (block == TaskerBlock.IslandAction) {
                        BuilderScreen(state, freeMode = true, onSave = ::save)
                    } else if (block.type == TaskerBlockType.CREATE || command != null) {
                        Column(Modifier.fillMaxSize()) {
                            Text(stringResource(R.string.legacy_action_notice), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Box(Modifier.weight(1f)) {
                                BuilderScreen(state, command, onSave = { save(it - "action") })
                            }
                        }
                    } else {
                        PluginForm(block, state, ::save)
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
        setResult(RESULT_OK, PluginProtocol.createConfigurationIntent(this, block, configuration + ("token" to IslandStore.token(this))))
        finish()
    }
}

@Composable
private fun PluginForm(block: TaskerBlock, state: BuilderState, save: (IslandConfiguration) -> Unit) {
    val context = LocalContext.current
    val event = block.type == TaskerBlockType.EVENT
    val values = state.values
    val selectedQuery = IslandQueryType.from(values)
    val effectiveBlock = if (block == TaskerBlock.IslandQuery) selectedQuery?.block else block
    val customJson = block == TaskerBlock.Json
    val needsKey = event || effectiveBlock in setOf(TaskerBlock.Active, TaskerBlock.ActiveState)
    val key = values["key"].orEmpty()
    val keyTooLong = needsKey && key.length > ITEM_KEY_LIMIT && !key.dynamic()
    var graphical by state::graphicalJson
    var error by remember { mutableStateOf("") }
    if (graphical) {
        BuilderScreen(state, freeMode = true, onSave = { configuration ->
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
            if (block == TaskerBlock.AnyEvent) EventFilterPicker(state)
            else Text(stringResource(R.string.plugin_legacy_event_notice), color = MaterialTheme.colorScheme.onSurfaceVariant)
            val gesture = if (block == TaskerBlock.AnyEvent) values[IslandEventFilter.FIELD].orEmpty() else block.operation
            if (gesture in setOf("dismiss", "timeout") && !IslandBridge.essentials.extended) {
                Text(stringResource(R.string.essentials_extended_unsupported), color = MaterialTheme.colorScheme.error)
            }
            EventFilters(block, gesture, state, keyTooLong)
            FieldTitle(stringResource(R.string.plugin_task_variables),
                stringResource(R.string.plugin_event_support) + "\n\n" + PluginProtocol.eventVariableHelp(context))
        } else if (block.type == TaskerBlockType.QUERY || block.type == TaskerBlockType.STATE) {
            if (block.legacyAction) Text(stringResource(R.string.legacy_query_notice), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (block == TaskerBlock.IslandQuery) QueryTypePicker(state)
            if (needsKey || effectiveBlock == TaskerBlock.Items) KindFilter(state, IslandEntries.kinds)
            if (needsKey) KeyField(state, keyTooLong, event = false)
            effectiveBlock?.let { target ->
                val variable = if (target == TaskerBlock.Items) "%ti_items()" else "%ti_${target.operation}"
                Text(stringResource(R.string.query_result, variable), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (customJson) {
            OutlinedTextField(values["json"].orEmpty(), { state.setField("json", it); error = "" },
                label = { Text(stringResource(R.string.builder_json_dialog_title)) },
                minLines = 5, modifier = Modifier.fillMaxWidth())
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
private fun EventFilters(block: TaskerBlock, gesture: String, state: BuilderState, keyTooLong: Boolean) {
    val kinds = when (gesture) {
        "tap" -> if (block == TaskerBlock.Tap) setOf("item") else setOf("item", "brief")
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
                singleLine = true, modifier = Modifier.fillMaxWidth())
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
            else -> null
        })
}

@Composable
private fun EventFilterPicker(state: BuilderState) {
    var expanded by remember { mutableStateOf(false) }
    val gesture = state.values[IslandEventFilter.FIELD].orEmpty()
    val selected = IslandEventFilter.fromGesture(gesture)
    Text(stringResource(R.string.plugin_event_type), style = MaterialTheme.typography.titleMedium)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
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
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            PluginIcon(selected?.let { blockIcon(it.block) } ?: "query")
            Spacer(Modifier.width(8.dp))
            Text(if (selected != null) stringResource(selected.label) else stringResource(R.string.plugin_choose_query), Modifier.weight(1f))
            Text("⌄", Modifier.clearAndSetSemantics {})
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            IslandQueryType.entries.forEach { option ->
                DropdownMenuItem(text = { Text(stringResource(option.label)) },
                    leadingIcon = { PluginIcon(blockIcon(option.block)) }, onClick = {
                    state.setField(IslandQueryType.FIELD, option.name)
                    if (option.block !in setOf(TaskerBlock.Active, TaskerBlock.Items)) state.setField("kind", "")
                    if (option.block != TaskerBlock.Active) state.setField("key", "")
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
