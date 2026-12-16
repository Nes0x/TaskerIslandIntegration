package pl.nes0x.taskerislandintergration

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val builderSteps get() = listOf(localizedText("Podstawy", "Basics"), localizedText("Opcje", "Options"), localizedText("Eksport", "Export"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(builderState: BuilderState, command: String? = null, freeMode: Boolean = false, onSave: ((IslandConfiguration) -> Unit)? = null) {
    val locked = onSave != null && !freeMode
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dialog by builderState::dialog
    val rules = builderState.rules()
    val draft = rules.payload()
    val host = IslandBridge.essentials
    val configuration = if (builderState.mode == "item" && !builderState.portable) host.compatible(draft) else draft
    val errors = builderState.errors(rules)
    val canTest = errors.isEmpty() && builderState.unsupported.isEmpty() && configuration.values.none { it.dynamic() } &&
        (builderState.mode != "attach" || IslandBridge.previewHostInfo?.supportsAttachments == true)
    val configurationJson by lazy(LazyThreadSafetyMode.NONE) { builderState.json(configuration) }
    val compact by lazy(LazyThreadSafetyMode.NONE) { configurationJson.toString().replace("\\/", "/") }
    val canExport = errors.isEmpty() && builderState.unsupported.isEmpty()
    val steps = if (builderState.mode == "action") listOf(0, 2) else listOf(0, 1, 2)
    val previousStep = steps.getOrNull(steps.indexOf(builderState.step) - 1)
    val nextStep = steps.getOrNull(steps.indexOf(builderState.step) + 1)
    val stepPosition = steps.indexOf(builderState.step).coerceAtLeast(0)
    val nextLabel = when (nextStep) {
        1 -> localizedText("Dalej: opcje", "Next: options")
        2 -> localizedText("Dalej: eksport", "Next: export")
        else -> if (onSave != null) localizedText("Zapisz w Taskerze", "Save in Tasker") else localizedText("Kopiuj do Taskera", "Copy for Tasker")
    }
    val scroll = rememberScrollState()

    fun notify(message: String) {
        snackbars.currentSnackbarData?.dismiss()
        scope.launch { snackbars.showSnackbar(message) }
    }

    fun goTo(step: Int) {
        builderState.step = step
        scope.launch { scroll.scrollTo(0) }
    }

    // The same step history applies to the standalone builder and Tasker plugin.
    // On the first step, leave Back to the surrounding activity/screen.
    BackHandler(enabled = previousStep != null && dialog.isEmpty()) {
        previousStep?.let(::goTo)
    }

    fun copy(extra: Boolean) {
        val text = if (extra) "json:$compact" else configurationJson.toString(2).replace("\\/", "/")
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Tasker Island Integration", text)))
            notify(if (extra) localizedText("Skopiowano Extra do Taskera.", "Tasker Extra copied.") else localizedText("Skopiowano JSON.", "JSON copied."))
        }
    }

    fun sendTest() {
        notify(runCatching {
            IslandBridge.handle(context, configuration)
            if (IslandBridge.connected) localizedText("Przekazano do Essentials.", "Sent to Essentials.")
            else if (builderState.mode != "action") localizedText("Zapisano. Element pojawi się po połączeniu z Essentials.", "Saved. The item will appear when Essentials connects.")
            else localizedText("Essentials jest rozłączone.", "Essentials is disconnected.")
        }.getOrElse { localizedText("Błąd: ${it.message}", "Error: ${it.message}") })
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (previousStep != null) TextButton(onClick = { goTo(previousStep) }) { Text(localizedText("Wstecz", "Back")) }
                    Button(
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        enabled = builderState.step != 2 || canExport,
                        onClick = {
                            when {
                                nextStep != null -> goTo(nextStep)
                                onSave != null -> onSave(configuration)
                                else -> copy(extra = true)
                            }
                        },
                    ) { Text(nextLabel) }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    localizedText("Krok ${stepPosition + 1} z ${steps.size} · ${builderSteps[builderState.step]}", "Step ${stepPosition + 1} of ${steps.size} · ${builderSteps[builderState.step]}"),
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    steps.forEach { step ->
                        val selected = builderState.step == step
                        if (selected) FilledTonalButton(
                            onClick = { goTo(step) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { Text(builderSteps[step], style = MaterialTheme.typography.labelMedium) }
                        else TextButton(
                            onClick = { goTo(step) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { Text(builderSteps[step], style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(if (builderState.step == 2) 12.dp else 20.dp),
            ) {
                if (builderState.mode == "attach" && IslandBridge.previewHostInfo?.supportsAttachments != true) {
                    Text(localizedText("Nie udało się potwierdzić, czy Twoja wersja Essentials obsługuje dodatki audio.", "Audio attachment support is unconfirmed."))
                }
                if (!builderState.portable && !host.extended && builderState.mode == "item" && draft.keys.any { it in extendedFields }) {
                    Text(localizedText("Twoja wersja Essentials nie obsługuje części ustawień. Pominiemy je podczas testu i eksportu, ale zachowamy w kreatorze.",
                        "Export and test skip unsupported fields. The original values remain in the form."))
                }
                if (builderState.unsupported.isNotEmpty()) {
                    Text(localizedText("Nieobsługiwane pola", "Unsupported fields") + " · " + builderState.unsupported.joinToString())
                    if (builderState.rejectedSource != null) {
                        TextButton(onClick = { dialog = "import" }) { Text(localizedText("Popraw JSON", "Correct JSON")) }
                    } else {
                        TextButton(onClick = builderState::acknowledgeUnknown) { Text(localizedText("Pomiń te pola", "Skip these fields")) }
                    }
                }
                errors.forEach { error ->
                    val prefix = localizedText("Sprawdź pole ", "Check field ")
                    val label = if (error.startsWith(prefix)) rules.fields[error.removePrefix(prefix)]?.label else null
                    Text(if (label != null) prefix + label else error, color = MaterialTheme.colorScheme.error)
                }
                when (builderState.step) {
                    0 -> BuilderBasics(builderState, rules, command, locked = locked, onSelect = { dialog = it })
                    1 -> BuilderOptions(builderState, rules)
                    2 -> BuilderExport(builderState, rules, configuration, configurationJson.toString(2), canExport, canTest, onSave != null, onJsonCopy = { copy(extra = false) }) {
                        dialog = "confirm"
                    }
                }
                if (builderState.step != 2) {
                    ExpandablePanel(localizedText("Podgląd elementu", "Live preview · approximate")) {
                        ComponentPreview(builderState.mode, configuration, true)
                    }
                }
            }
        }
    }

    if (dialog.startsWith("mode/")) AlertDialog(
        onDismissRequest = { dialog = "" },
        title = { Text(localizedText("Zmienić rodzaj elementu?", "Change type?")) },
        text = { Text(localizedText("Niezapisane zmiany zostaną utracone.", "Unsaved changes will be lost.")) },
        confirmButton = { Button(onClick = { builderState.reset(dialog.substringAfter("/")); dialog = "" }) {
            Text(localizedText("Zmień", "Change"))
        } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text(localizedText("Anuluj", "Cancel")) } },
    )
    when (dialog) {
        "library" -> LibraryDialog(builderState, locked, command) { dialog = "" }
        "import" -> JsonDialog(builderState, locked, command) { builderState.editingJson = null; dialog = "" }
        "templates" -> TemplateDialog(onDismiss = { dialog = "" }) {
            builderState.load(it).also { result ->
                if (!result.startsWith(localizedText("Błędny JSON", "Invalid JSON"))) {
                    dialog = ""
                    goTo(0)
                    notify(result)
                }
            }
        }
        "reset", "confirm" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(if (dialog == "reset") localizedText("Wyczyścić formularz?", "Clear the form?") else localizedText("Wykonać w Essentials?", "Run in Essentials?")) },
            text = { Text(if (dialog == "reset") localizedText("Wpisane dane w kreatorze zostaną usunięte.", "This will discard the values entered in the builder.") else localizedText("Test wykona konfigurację w Essentials. Może zmienić lub usunąć zapisane elementy i wywołać akcje. Polecenie usunięcia wszystkich elementów bez wybranego rodzaju obejmuje całą wyspę.", "This live test can replace or delete saved entries and trigger actions. clear without a type deletes everything.") + "\n" + compact.take(350)) },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text(localizedText("Anuluj", "Cancel")) } },
            confirmButton = {
                Button(onClick = {
                    if (dialog == "reset") builderState.reset(builderState.mode) else sendTest()
                    dialog = ""
                }) { Text(if (dialog == "reset") localizedText("Wyczyść", "Clear") else localizedText("Wyślij polecenie", "Send command")) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuilderBasics(builderState: BuilderState, rules: BuilderRules, command: String?, locked: Boolean, onSelect: (String) -> Unit) {
    if (!locked) {
        Text(localizedText("Co chcesz utworzyć?", "What would you like to create?"), style = MaterialTheme.typography.titleLarge)
        var showModes by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { showModes = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                BuilderIcon(builderState.mode)
                Spacer(Modifier.width(12.dp))
                Text(modeLabel(builderState.mode), Modifier.weight(1f))
                Text("⌄")
            }
            DropdownMenu(expanded = showModes, onDismissRequest = { showModes = false }) {
                MODES.forEach { (identifier, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        leadingIcon = { BuilderIcon(identifier) },
                        onClick = {
                            showModes = false
                            if (identifier != builderState.mode) {
                                if (builderState.draft().isEmpty()) builderState.reset(identifier) else onSelect("mode/$identifier")
                            }
                        },
                    )
                }
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BuilderIcon(builderState.mode)
            Text(modeLabel(builderState.mode), style = MaterialTheme.typography.titleMedium)
        }
    }
    Text(modeDescription(builderState.mode), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (locked) Text(localizedText("Możesz używać zmiennych Taskera, np. %BATT, aby pokazywać aktualny poziom baterii.", "Fields accept Tasker variables such as %BATT."), style = MaterialTheme.typography.bodySmall)
    if (!locked) {
        OutlinedButton(onClick = { onSelect("templates") }, modifier = Modifier.fillMaxWidth()) {
            Text(localizedText("Zacznij od szablonu", "Start with a template"))
        }
    }
    ExpandablePanel(localizedText("Więcej sposobów rozpoczęcia", "More ways to start")) {
        OutlinedButton(onClick = { onSelect("library") }, modifier = Modifier.fillMaxWidth()) {
            Text(localizedText("Biblioteka", "Library"))
        }
        OutlinedButton(onClick = { onSelect("import") }, modifier = Modifier.fillMaxWidth()) {
            Text(localizedText("Importuj JSON", "Import JSON"))
        }
    }
    if (command != null) Text(actionLabel(command), style = MaterialTheme.typography.titleMedium)
    HorizontalDivider()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(localizedText("Treść i identyfikator", "Content and identifier"), style = MaterialTheme.typography.titleMedium)
        rules.schema.basic.filter { (command == null || it.key != "action") && rules.active(it.key) }.forEach { field ->
            key(builderState.mode, field.key) { FieldEditor(field, builderState, rules, quick = true) }
        }
    }
    if (command == null && rules.payload().keys.any { it != "kind" }) {
        TextButton(onClick = { onSelect("reset") }) { Text(localizedText("Wyczyść formularz", "Clear form")) }
    }
}

@Composable
private fun BuilderOptions(builderState: BuilderState, rules: BuilderRules) {
    Text(localizedText("Dostosuj konfigurację", "Customize"), style = MaterialTheme.typography.titleLarge)
    Text(localizedText("Wybierz ustawienia wyglądu i zachowania elementu. Pozostałe możesz zostawić domyślne.", "Open only the sections you need."), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (builderState.mode == "item" && !IslandBridge.essentials.extended) {
        FilterChip(builderState.portable, { builderState.portable = !builderState.portable }, { Text(localizedText("Projekt dla Nes0x", "Target Nes0x fork")) })
    }
    val switches = when (builderState.mode) {
        "item" -> listOf("expanded", "line_visible", "compact_visible")
        "brief" -> listOf("page")
        else -> emptyList()
    }
    switches.forEach { field -> key(field) { FieldEditor(rules.fields.getValue(field), builderState, rules) } }
    rules.schema.groups.forEach { group ->
        val fields = group.fields.filter { it.key !in switches && it.key in rules.schema.advanced && rules.active(it.key) && (builderState.portable || IslandBridge.essentials.extended || it.key !in extendedFields) }
        if (fields.isNotEmpty()) {
            key(builderState.mode, group.title) {
                ExpandablePanel(
                    group.title,
                    initiallyExpanded = group.startOpen && builderState.mode == "action",
                    icon = groupIcon(group),
                ) {
                    fields.forEach { field -> key(field.key) { FieldEditor(field, builderState, rules) } }
                }
            }
        }
    }
    if (builderState.mode == "brief" && rules.surface) {
        ExpandablePanel(localizedText("Dodatkowe akcje po dotknięciu karty", "Advanced card tap actions"), icon = "gesture") {
            ActionEditor(builderState.values["brief_tap"].orEmpty(), rules.actions("brief_tap")) { builderState.setField("brief_tap", it) }
        }
    }
}

@Composable
private fun BuilderExport(builderState: BuilderState, rules: BuilderRules, configuration: IslandConfiguration, pretty: String, canExport: Boolean, canTest: Boolean, plugin: Boolean, onJsonCopy: () -> Unit, onTest: () -> Unit) {
    val context = LocalContext.current
    val allowOpen = IslandStore.allowOpen(LocalContext.current)
    val warnings = builderState.warnings(allowOpen, rules)
    val extended = builderState.portable || IslandBridge.essentials.extended
    val events = builderState.events(allowOpen, rules).filter { extended || it !in setOf("timeout", "dismiss") }
    val pluginEvents = rules.pluginEvents(allowOpen, extended)
    var previewEvent by remember(builderState.mode) { mutableStateOf("") }
    Text(localizedText("Sprawdź i wyślij", "Review and send"), style = MaterialTheme.typography.titleLarge)
    Text("${modeLabel(builderState.mode)} · ${configuration.stringValue("key").ifBlank { "default" }}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (builderState.mode in VIEW && rules.surface) {
        ExpandablePanel(localizedText("Podgląd widoku", "View preview"), initiallyExpanded = true) {
            SurfaceBody(configuration.surfaceKey(builderState.mode), builderState.mode, configuration, info = IslandBridge.previewHostInfo) { gesture, actions, identifier, value ->
                previewEvent = listOfNotNull(
                    gesture, actions.takeIf { it.isNotBlank() },
                    identifier.takeIf { it.isNotBlank() }?.let { "%id = $it" },
                    value.takeIf { it.isNotBlank() }?.let { "%value = $it" },
                ).joinToString(" · ")
            }
            if (previewEvent.isNotBlank()) Text(previewEvent, style = MaterialTheme.typography.bodySmall)
        }
    }
    ComponentPreview(builderState.mode, configuration, false)
    OutlinedButton(onClick = onTest, enabled = canTest, modifier = Modifier.fillMaxWidth()) { Text(localizedText("Wyślij test na wyspę", "Send test to island")) }
    if (warnings.isNotEmpty()) {
        ExpandablePanel(localizedText("Uwagi (${warnings.size})", "Warnings (${warnings.size})"), initiallyExpanded = true) {
            warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
    if (pluginEvents.isNotEmpty() || events.isNotEmpty()) {
        ExpandablePanel(localizedText("Zdarzenia do Taskera", "Events sent to Tasker")) {
            if (pluginEvents.isNotEmpty()) {
                Text(localizedText("Wtyczka Taskera", "Tasker plugin"), style = MaterialTheme.typography.titleSmall)
                Text("%ti_kind · %ti_key · %ti_gesture · %ti_id · %ti_value · %ti_data", style = MaterialTheme.typography.bodySmall)
                pluginEvents.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (events.isNotEmpty()) {
                Text("pl.nes0x.taskerislandintergration.TAPPED", style = MaterialTheme.typography.titleSmall)
                Text("%kind · %key · %gesture · %id · %value · %data", style = MaterialTheme.typography.bodySmall)
                events.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
    ExpandablePanel(localizedText("Szczegóły konfiguracji", "Configuration details")) {
        Text(IslandBridge.essentials.description(context), style = MaterialTheme.typography.bodySmall)
        Text(localizedText("Aktywne pola", "Active fields") + " · " + (configuration.keys - "token").joinToString(), style = MaterialTheme.typography.bodySmall)
    }
    ExpandablePanel(localizedText("Pokaż JSON", "Show JSON")) {
        SelectionContainer { Text(pretty, style = MaterialTheme.typography.bodySmall) }
        TextButton(onClick = onJsonCopy, enabled = canExport) { Text(localizedText("Kopiuj sam JSON", "Copy JSON only")) }
    }
    if (!plugin) ExpandablePanel(localizedText("Konfiguracja Taskera", "Set up Tasker")) {
        Text(localizedText("Dodaj akcję System → Send Intent i wklej skopiowaną linię do pola Extra.", "Add System → Send Intent and paste the copied line into Extra."))
        SelectionContainer {
            Text("Action  pl.nes0x.taskerislandintergration.SEND\nPackage  pl.nes0x.taskerislandintergration\nClass  pl.nes0x.taskerislandintergration.SendReceiver\nTarget  Broadcast Receiver", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TemplateDialog(onDismiss: () -> Unit, onLoad: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("Szablony", "Templates")) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                PRESETS.forEach { (label, json) ->
                    TextButton(onClick = { onLoad(json) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(localizedText("Zamknij", "Close")) } },
    )
}
