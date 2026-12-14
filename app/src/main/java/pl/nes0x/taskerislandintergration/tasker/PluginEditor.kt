package pl.nes0x.taskerislandintergration

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

abstract class PluginEditor internal constructor(private val block: TaskerBlock) : ComponentActivity() {
    private val command = block.operation.takeIf { block.type == TaskerBlockType.COMMAND && block !in setOf(TaskerBlock.Json, TaskerBlock.IslandAction) }
    private val draft by viewModels<BuilderViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandBridge.refreshHost(this)
        val state = draft.state
        if (!draft.initialized) {
            val previous = if (callingPackage == "net.dinglisch.android.taskerm") {
                runCatching { PluginProtocol.read(intent) }.getOrNull()?.takeIf { it.first == block }?.second.orEmpty()
            } else emptyMap()
            if (!draft.restore(this, savedInstanceState)) {
                when {
                    block == TaskerBlock.IslandAction -> {
                        if (previous.isNotEmpty()) {
                            val source = org.json.JSONObject(previous - "token").toString()
                            runCatching { state.importJson(source) }.onFailure {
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
                    block.type == TaskerBlockType.CREATE -> state.openExisting(block.operation, previous)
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
            val dark = when (IslandStore.theme(this)) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            val colors = islandColors(dark)
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = colors) {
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
        if (callingPackage != "net.dinglisch.android.taskerm") {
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
    val event = block.type == TaskerBlockType.EVENT
    val values = state.values
    val selectedQuery = IslandQueryType.from(values)
    val effectiveBlock = if (block == TaskerBlock.IslandQuery) selectedQuery?.block else block
    val rawKey = "json".takeIf { block == TaskerBlock.Json }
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
            if (block == TaskerBlock.AnyEvent) {
                Text(localizedText("Wybierz, kiedy Tasker ma uruchomić zadanie. Możesz odbierać wszystkie zdarzenia albo tylko wybrany rodzaj.",
                    "Choose when Tasker should run the task. Listen to all events or just one event type."))
            } else {
                Text(localizedText("Starszy blok — działa nadal w istniejących profilach. Do nowych profili wybierz Zdarzenie wyspy.",
                    "Legacy block — existing profiles still work. Use Island event for new profiles."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(localizedText("Zdarzenia zależą od ustawień elementu i obsługi w Essentials. Aby przekazać zdarzenie, wybierz odpowiednią akcję w kreatorze.",
                "Events depend on the item's configuration and Essentials support. Choose the appropriate callback action in the builder."),
                style = MaterialTheme.typography.bodySmall)
        } else if (block.type == TaskerBlockType.QUERY || block.type == TaskerBlockType.STATE) {
            if (block.legacyAction) Text(stringResource(R.string.legacy_query_notice), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (block == TaskerBlock.IslandQuery) QueryTypePicker(state)
            effectiveBlock?.let { target ->
                Text(localizedText("Zmienna wyniku", "Result variable"), style = MaterialTheme.typography.labelLarge)
                Text(if (target == TaskerBlock.Items) "%ti_items()" else "%ti_${target.operation}")
            }
        }
        HorizontalDivider()
        Text(localizedText("Ustawienia", "Configuration"), style = MaterialTheme.typography.titleMedium)
        if (block == TaskerBlock.AnyEvent) EventFilterPicker(state)
        if (event) Text(localizedText("Opcjonalne filtry: pozostaw puste, aby dopasować dowolny element lub identyfikator.",
            "Optional filters: leave blank to match any entry or ID."), style = MaterialTheme.typography.bodySmall)
        if (event || effectiveBlock in setOf(TaskerBlock.Active, TaskerBlock.ActiveState, TaskerBlock.Items)) {
            Text(localizedText("Rodzaj", "Kind"))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (listOf("") + IslandEntries.kinds).forEach { kind ->
                    FilterChip(selected = values["kind"].orEmpty() == kind,
                        onClick = { state.setField("kind", kind) },
                        leadingIcon = { PluginIcon(kind.ifBlank { "items" }, Modifier.size(18.dp)) },
                        label = { Text(if (kind.isBlank()) localizedText("Wszystkie", "All") else modeLabel(kind)) })
                }
            }
        }
        if (block == TaskerBlock.Dismiss || block == TaskerBlock.Timeout ||
            (block == TaskerBlock.AnyEvent && values[IslandEventFilter.FIELD] in setOf("dismiss", "timeout"))) {
            Text(IslandBridge.essentials.description())
        }
        val fields = buildList {
            if (event || effectiveBlock in setOf(TaskerBlock.Active, TaskerBlock.ActiveState))
                add("key" to localizedText("Klucz", "Key"))
            if (event) add("id" to localizedText("Identyfikator", "ID"))
            if (rawKey != null) add(rawKey to "JSON")
        }
        fields.forEach { (key, label) ->
            OutlinedTextField(values[key].orEmpty(), { state.setField(key, it) }, label = { Text(label) },
                leadingIcon = { PluginIcon(if (key == rawKey) "json" else "key") },
                minLines = if (key == rawKey) 5 else 1, singleLine = key != rawKey, modifier = Modifier.fillMaxWidth())
        }
        if (rawKey != null) {
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = {
                val authorizationToken = values["token"]
                runCatching {
                    state.importJson(values[rawKey].orEmpty().ifBlank { "{}" })
                    if (authorizationToken != null) state.setField("token", authorizationToken)
                    graphical = true
                }.onFailure { error = it.message.orEmpty() }
            }) { Text(localizedText("Otwórz kreator", "Open builder")) }
        }
        if (event) {
            HorizontalDivider()
            Text(localizedText("Zmienne dostępne w zadaniu", "Variables available in the task"), style = MaterialTheme.typography.titleMedium)
            Text("%ti_kind · %ti_key · %ti_gesture · %ti_id · %ti_value · %ti_data", style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = { save(values.toMap()) }, enabled = (rawKey == null || !values[rawKey].isNullOrBlank()) && (block != TaskerBlock.IslandQuery || selectedQuery != null), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            PluginIcon("save", tint = LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(localizedText("Zapisz w Taskerze", "Save in Tasker"))
        }
    }
}

@Composable
private fun EventFilterPicker(state: BuilderState) {
    var expanded by remember { mutableStateOf(false) }
    val gesture = state.values[IslandEventFilter.FIELD].orEmpty()
    val selected = IslandEventFilter.fromGesture(gesture)
    Text(localizedText("Rodzaj zdarzenia", "Event type"), style = MaterialTheme.typography.titleMedium)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            PluginIcon(eventIcon(gesture))
            Spacer(Modifier.width(8.dp))
            Text(if (selected != null) stringResource(selected.label) else gesture, Modifier.weight(1f))
            Text("⌄")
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
        IslandEventFilter.Open -> localizedText("Essentials przekazało akcję otwarcia. To nie to samo co pojawienie się widoku.", "Essentials delegated an open action. This differs from a view appearing.")
        IslandEventFilter.Shown, IslandEventFilter.Hidden -> localizedText("Dotyczy pojawienia się lub zniknięcia widoku, nie zapisania lub usunięcia elementu. Może się powtórzyć przy odtworzeniu widoku.", "Tracks view creation or disposal, not saving or removing an entry. Can repeat on recreation.")
        IslandEventFilter.Dismiss -> localizedText("Widok zamknięto gestem. Element może pozostać zapisany.", "A gesture dismissed the view. The entry may remain saved.")
        IslandEventFilter.Timeout -> localizedText("Upłynął czas wyświetlania widoku. Element może pozostać zapisany.", "The view timer elapsed. The entry may remain saved.")
        IslandEventFilter.Expire -> localizedText("Upłynął czas ważności zapisanego elementu i został on usunięty.", "The saved entry reached its expiry and was removed.")
        IslandEventFilter.Any -> localizedText("Uruchamia zadanie dla każdego przekazanego zdarzenia pasującego do filtrów.", "Runs the task for every forwarded event matching the filters.")
        else -> ""
    }
    if (explanation.isNotBlank()) Text(explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun QueryTypePicker(state: BuilderState) {
    var expanded by remember { mutableStateOf(false) }
    val selected = IslandQueryType.from(state.values)
    Text(localizedText("Co chcesz sprawdzić?", "What would you like to check?"), style = MaterialTheme.typography.titleMedium)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            PluginIcon(selected?.let { blockIcon(it.block) } ?: "query")
            Spacer(Modifier.width(8.dp))
            Text(if (selected != null) stringResource(selected.label) else localizedText("Wybierz zapytanie", "Choose a query"), Modifier.weight(1f))
            Text("⌄")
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
        Text(localizedText("Aktywny element jest zapisany i nie wygasł. Nie musi być aktualnie widoczny.",
            "An active entry is saved and has not expired. It does not have to be visible."),
            style = MaterialTheme.typography.bodySmall)
    }
}
