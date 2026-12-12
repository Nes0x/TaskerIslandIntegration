package pl.nes0x.taskerislandintergration

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private fun tokensOf(v: String): List<String> = v.split("+", ",").map { it.trim() }.filter { it.isNotEmpty() }

private fun toggleToken(cur: String, t: String): String {
    val l = tokensOf(cur).toMutableList()
    if (t in l) l.remove(t) else l.add(t)
    return l.joinToString("+")
}

/** Co przyjdzie do Taskera (intent ...TAPPED) przy tej konfiguracji. */
private val builderSteps get() = listOf(tr("Podstawy", "Basics"), tr("Opcje", "Options"), tr("Eksport", "Export"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(st: BuilderState, command: String? = null, freeMode: Boolean = false, onSave: ((Spec) -> Unit)? = null) {
    val locked = onSave != null && !freeMode
    val ctx = LocalContext.current
    val clip = LocalClipboard.current
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dialog by st::dialog
    val draft = st.spec()
    val host = IslandBridge.essentials
    val spec = if (st.mode == "item" && !st.portable) host.compatible(draft) else draft
    val errors = st.errors()
    val canTest = errors.isEmpty() && st.unsupported.isEmpty() && spec.values.none { it.dynamic() } &&
        (st.mode != "attach" || IslandBridge.previewHostInfo?.supportsAttachments == true)
    val configuration = st.json(spec)
    val compact = configuration.toString().replace("\\/", "/")
    val canExport = errors.isEmpty() && st.unsupported.isEmpty()
    val steps = if (st.mode == "action") listOf(0, 2) else listOf(0, 1, 2)
    val nextStep = steps.getOrNull(steps.indexOf(st.step) + 1)
    val nextLabel = when (nextStep) {
        1 -> tr("Dalej: opcje", "Next: options")
        2 -> tr("Dalej: eksport", "Next: export")
        else -> if (onSave != null) tr("Zapisz w Taskerze", "Save in Tasker") else tr("Kopiuj do Taskera", "Copy for Tasker")
    }
    val scroll = rememberScrollState()

    fun notify(message: String) {
        snackbars.currentSnackbarData?.dismiss()
        scope.launch { snackbars.showSnackbar(message) }
    }

    fun goTo(step: Int) {
        st.step = step
        scope.launch { scroll.scrollTo(0) }
    }

    fun copy(extra: Boolean) {
        val text = if (extra) "json:$compact" else configuration.toString(2).replace("\\/", "/")
        scope.launch {
            clip.setClipEntry(ClipEntry(ClipData.newPlainText("Tasker Island Integration", text)))
            notify(if (extra) tr("Skopiowano Extra do Taskera.", "Tasker Extra copied.") else tr("Skopiowano JSON.", "JSON copied."))
        }
    }

    fun sendTest() {
        notify(runCatching {
            IslandBridge.handle(ctx, spec)
            if (IslandBridge.connected) tr("Przekazano do Essentials.", "Sent to Essentials.")
            else if (st.mode != "action") tr("Zapisano. Element pojawi się po połączeniu z Essentials.", "Saved. The item will appear when Essentials connects.")
            else tr("Essentials jest rozłączone.", "Essentials is disconnected.")
        }.getOrElse { tr("Błąd: ${it.message}", "Error: ${it.message}") })
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (st.step > 0) TextButton(onClick = { goTo(if (st.mode == "action") 0 else st.step - 1) }) { Text(tr("Wstecz", "Back")) }
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = st.step != 2 || canExport,
                        onClick = {
                            when {
                                nextStep != null -> goTo(nextStep)
                                onSave != null -> onSave(spec)
                                else -> copy(extra = true)
                            }
                        },
                    ) { Text(nextLabel) }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Button(
                enabled = canTest,
                onClick = { dialog = "confirm" },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(tr("Wyślij aktualny element na wyspę", "Send current item to the island"))
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                steps.forEachIndexed { position, index ->
                    val label = builderSteps[index]
                    SegmentedButton(
                        selected = st.step == index,
                        onClick = { goTo(index) },
                        shape = SegmentedButtonDefaults.itemShape(position, steps.size),
                        icon = {},
                    ) { Text(label, maxLines = 1) }
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (st.mode == "attach" && IslandBridge.previewHostInfo?.supportsAttachments != true) {
                    Text(tr("Brak potwierdzenia obsługi dodatków audio.", "Audio attachment support is unconfirmed."))
                }
                if (!st.portable && !host.extended && st.mode == "item" && draft.keys.any { it in extendedFields }) {
                    Text(tr("Eksport i test pominą pola niedostępne w tym hoście. Oryginał pozostaje w formularzu.",
                        "Export and test skip unsupported fields. The original values remain in the form."))
                }
                if (spec.values.any { it.dynamic() }) {
                    Text(tr("Test ze zmiennymi uruchom w Taskerze.", "Run tests with variables in Tasker."))
                }
                if (st.unsupported.isNotEmpty()) {
                    Text(tr("Nieobsługiwane pola", "Unsupported fields") + " · " + st.unsupported.joinToString())
                    if (st.rejectedSource != null) {
                        TextButton(onClick = { dialog = "import" }) { Text(tr("Popraw JSON", "Correct JSON")) }
                    } else {
                        TextButton(onClick = st::acknowledgeUnknown) { Text(tr("Pomiń te pola", "Skip these fields")) }
                    }
                }
                errors.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                if (st.step != 2) {
                    ExpandablePanel(tr("Podgląd na żywo · przybliżony", "Live preview · approximate")) {
                        ComponentPreview(st.mode, spec, true)
                    }
                    val notes = st.warnings(Store.allowOpen(ctx))
                    if (notes.isNotEmpty()) ExpandablePanel(tr("Uwagi", "Warnings") + " (${notes.size})") {
                        notes.forEach { Text(it) }
                    }
                }
                when (st.step) {
                    0 -> BuilderBasics(st, command, locked = locked, onSelect = { dialog = it })
                    1 -> BuilderOptions(st)
                    2 -> BuilderExport(st, spec, configuration.toString(2), canExport, canTest, onSave != null, onJsonCopy = { copy(extra = false) }) {
                        dialog = "confirm"
                    }
                }
            }
        }
    }

    if (dialog.startsWith("mode/")) AlertDialog(
        onDismissRequest = { dialog = "" },
        title = { Text(tr("Zmienić rodzaj?", "Change type?")) },
        text = { Text(tr("Niezapisane zmiany zostaną utracone.", "Unsaved changes will be lost.")) },
        confirmButton = { Button(onClick = { st.reset(dialog.substringAfter("/")); dialog = "" }) {
            Text(tr("Zmień", "Change"))
        } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text(tr("Anuluj", "Cancel")) } },
    )
    when (dialog) {
        "library" -> LibraryDialog(st, locked, command) { dialog = "" }
        "import" -> JsonDialog(st, locked, command) { st.editingJson = null; dialog = "" }
        "templates" -> TemplateDialog(onDismiss = { dialog = "" }) {
            st.load(it).also { result ->
                if (!result.startsWith(tr("Błędny JSON", "Invalid JSON"))) {
                    dialog = ""
                    goTo(0)
                    notify(result)
                }
            }
        }
        "reset", "confirm" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(if (dialog == "reset") tr("Wyczyścić formularz?", "Clear the form?") else tr("Wykonać w Essentials?", "Run in Essentials?")) },
            text = { Text(if (dialog == "reset") tr("Wpisane dane w kreatorze zostaną usunięte.", "This will discard the values entered in the builder.") else tr("To rzeczywisty test. Może zastąpić lub usunąć zapisane wpisy i wywołać akcje. clear bez rodzaju usuwa wszystko.", "This live test can replace or delete saved entries and trigger actions. clear without a type deletes everything.") + "\n" + compact.take(350)) },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text(tr("Anuluj", "Cancel")) } },
            confirmButton = {
                Button(onClick = {
                    if (dialog == "reset") st.reset(st.mode) else sendTest()
                    dialog = ""
                }) { Text(if (dialog == "reset") tr("Wyczyść", "Clear") else tr("Wyślij polecenie", "Send command")) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuilderBasics(st: BuilderState, command: String?, locked: Boolean, onSelect: (String) -> Unit) {
    if (!locked) {
        Text(tr("Co chcesz utworzyć?", "What would you like to create?"), style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MODES.forEach { (id, name) ->
                FilterChip(selected = st.mode == id, onClick = {
                    if (id != st.mode) {
                        if (st.draft().isEmpty()) st.reset(id) else onSelect("mode/$id")
                    }
                }, label = { Text(name) })
            }
        }
    } else {
        Text(tr("Pola przyjmują zmienne Taskera, np. %BATT.", "Fields accept Tasker variables such as %BATT."))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!locked) OutlinedButton(onClick = { onSelect("templates") }) { Text(tr("Wybierz szablon", "Choose a template")) }
        OutlinedButton(onClick = { onSelect("library") }) { Text(tr("Biblioteka", "Library")) }
        OutlinedButton(onClick = { onSelect("import") }) { Text(tr("Importuj JSON", "Import JSON")) }
    }
    if (command != null) Text(command, style = MaterialTheme.typography.titleMedium)
    OutlinedCard(Modifier.fillMaxWidth()) {
        val rules = st.rules()
        val fields = builderFields(st.mode, advanced = false)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(modeLabel(st.mode), style = MaterialTheme.typography.titleMedium)
            GROUPS.filter { st.mode in it.kinds }.flatMap { it.fields }.filter { it.key in fields && (command == null || it.key != "action") && rules.active(it.key) }.forEach { field ->
                key(st.mode, field.key) { FieldEditor(field, st, quick = true) }
            }
        }
    }
    if (command == null && st.spec().keys.any { it != "kind" }) {
        TextButton(onClick = { onSelect("reset") }) { Text(tr("Wyczyść formularz", "Clear form")) }
    }
}

@Composable
private fun BuilderOptions(st: BuilderState) {
    Text(tr("Dostosuj konfigurację", "Customize"), style = MaterialTheme.typography.titleLarge)
    val advancedFields = builderFields(st.mode, advanced = true)
    Text(IslandBridge.essentials.description(), style = MaterialTheme.typography.bodySmall)
    if (st.mode == "item" && !IslandBridge.essentials.extended) {
        FilterChip(st.portable, { st.portable = !st.portable }, { Text(tr("Projekt dla Nes0x", "Target Nes0x fork")) })
    }
    val rules = st.rules()
    val switches = when (st.mode) {
        "item" -> listOf("expanded", "line_visible", "compact_visible")
        "brief" -> listOf("page")
        else -> emptyList()
    }
    switches.forEach { field -> key(field) { FieldEditor(rules.fields.getValue(field), st) } }
    GROUPS.filter { st.mode in it.kinds }.forEach { group ->
        val fields = group.fields.filter { it.key !in switches && it.key in advancedFields && rules.active(it.key) && (st.portable || IslandBridge.essentials.extended || it.key !in extendedFields) }
        if (fields.isNotEmpty()) {
            key(st.mode, group.title) {
                ExpandablePanel(
                    group.title,
                    initiallyExpanded = (group.title == tr("Przyciski", "Buttons") && st.mode == "brief") || (group.startOpen && st.mode == "action"),
                ) {
                    fields.forEach { field -> key(field.key) { FieldEditor(field, st) } }
                }
            }
        }
    }
    if (st.mode == "brief" && rules.surface) {
        ExpandablePanel(tr("Zaawansowane akcje kliknięcia karty", "Advanced card tap actions")) {
            ActionEditor(st.values["brief_tap"].orEmpty(), rules.actions("brief_tap")) { st.set("brief_tap", it) }
        }
    }
}

@Composable
private fun BuilderExport(st: BuilderState, spec: Spec, pretty: String, canExport: Boolean, canTest: Boolean, plugin: Boolean, onJsonCopy: () -> Unit, onTest: () -> Unit) {
    val allowOpen = Store.allowOpen(LocalContext.current)
    val warnings = st.warnings(allowOpen)
    val extended = st.portable || IslandBridge.essentials.extended
    val events = st.events(allowOpen).filter { extended || it !in setOf("timeout", "dismiss") }
    val pluginEvents = st.rules().pluginEvents(allowOpen, extended)
    var previewEvent by remember(st.mode) { mutableStateOf("") }
    Text(tr("Sprawdź i wyślij", "Review and send"), style = MaterialTheme.typography.titleLarge)
    Text("${modeLabel(st.mode)} · ${spec.s("key").ifBlank { "default" }}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(IslandBridge.essentials.description())
    Text(tr("Aktywne pola", "Active fields") + " · " + (spec.keys - "token").joinToString())
    ComponentPreview(st.mode, spec, false)
    if (st.mode in VIEW && st.rules().surface) {
        ExpandablePanel(tr("Podgląd widoku", "View preview"), initiallyExpanded = true) {
            SurfaceBody(spec.surfaceKey(st.mode), st.mode, spec, info = IslandBridge.previewHostInfo) { gesture, actions, id, value ->
                previewEvent = listOfNotNull(
                    gesture, actions.takeIf { it.isNotBlank() },
                    id.takeIf { it.isNotBlank() }?.let { "%id = $it" },
                    value.takeIf { it.isNotBlank() }?.let { "%value = $it" },
                ).joinToString(" · ")
            }
            if (previewEvent.isNotBlank()) Text(previewEvent, style = MaterialTheme.typography.bodySmall)
        }
    }
    OutlinedButton(onClick = onTest, enabled = canTest, modifier = Modifier.fillMaxWidth()) { Text(tr("Wyślij test na wyspę", "Send test to island")) }
    if (warnings.isNotEmpty()) {
        ExpandablePanel(tr("Uwagi (${warnings.size})", "Warnings (${warnings.size})"), initiallyExpanded = true) {
            warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
    if (pluginEvents.isNotEmpty() || events.isNotEmpty()) {
        ExpandablePanel(tr("Zdarzenia do Taskera", "Events sent to Tasker")) {
            if (pluginEvents.isNotEmpty()) {
                Text(tr("Wtyczka Taskera", "Tasker plugin"), style = MaterialTheme.typography.titleSmall)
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
    ExpandablePanel(tr("Pokaż JSON", "Show JSON")) {
        SelectionContainer { Text(pretty, style = MaterialTheme.typography.bodySmall) }
        TextButton(onClick = onJsonCopy, enabled = canExport) { Text(tr("Kopiuj sam JSON", "Copy JSON only")) }
    }
    if (!plugin) ExpandablePanel(tr("Konfiguracja Taskera", "Set up Tasker")) {
        Text(tr("Dodaj akcję System → Send Intent i wklej skopiowaną linię do pola Extra.", "Add System → Send Intent and paste the copied line into Extra."))
        SelectionContainer {
            Text("Action  pl.nes0x.taskerislandintergration.SEND\nPackage  pl.nes0x.taskerislandintergration\nClass  pl.nes0x.taskerislandintergration.SendReceiver\nTarget  Broadcast Receiver", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TemplateDialog(onDismiss: () -> Unit, onLoad: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Szablony", "Templates")) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                PRESETS.forEach { (label, json) ->
                    TextButton(onClick = { onLoad(json) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Zamknij", "Close")) } },
    )
}

@Composable
internal fun ExpandablePanel(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(initiallyExpanded) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) tr("Zwiń", "Collapse") else tr("Rozwiń", "Expand")) { open = !open }
                .semantics { stateDescription = if (open) tr("Rozwinięte", "Expanded") else tr("Zwinięte", "Collapsed") }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(if (open) "−" else "+", Modifier.clearAndSetSemantics {}, color = MaterialTheme.colorScheme.primary)
        }
        if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldEditor(f: BuilderField, st: BuilderState, quick: Boolean = false) {

    val v = st.values[f.key] ?: ""
    val label = when (f.label) {
        "key" -> tr("Identyfikator", "Identifier")
        "text" -> tr("Tekst pigułki", "Pill text")
        "text2" -> tr("Drugi tekst", "Second text")
        "emoji" -> tr("Ikona emoji", "Emoji icon")
        "match_title" -> tr("Tytuł utworu", "Track title")
        "title" -> tr("Nazwa przełącznika", "Switch label")
        "exp_title" -> tr("Tytuł widoku", "View title")
        "exp_body" -> tr("Opis widoku", "View description")
        "peek_ms" -> tr("Czas podglądu (ms)", "Preview duration (ms)")
        tr("Po kliknięciu karty (brief_tap)", "On card tap (brief_tap)") -> tr("Po dotknięciu karty", "On card tap")
        else -> f.label
    }
    if (f.key == "token") return
    if (f.key in setOf("entries", "compact_cells", "exp_pages")) {
        Text(f.help, style = MaterialTheme.typography.bodySmall)
        ObjectListEditor(f.key, v) { st.set(f.key, it) }
        ExpandablePanel("$label · JSON / %") {
            OutlinedTextField(v, { st.set(f.key, it) }, maxLines = 6, modifier = Modifier.fillMaxWidth())
        }
        return
    }
    if (f.type in setOf(BuilderFieldType.ROWS, BuilderFieldType.BUTTONS)) {
        ExpandablePanel("$label · %") {
            OutlinedTextField(v, { st.set(f.key, it) }, label = { Text(tr("Zmienna Taskera", "Tasker variable")) },
                enabled = !(f.type == BuilderFieldType.BUTTONS && st.buttons.isNotEmpty() || f.type == BuilderFieldType.ROWS && st.rows.isNotEmpty()))
        }
    }
    when (f.type) {
        BuilderFieldType.TEXT, BuilderFieldType.MULTI, BuilderFieldType.INT, BuilderFieldType.DECIMAL, BuilderFieldType.COLOR -> OutlinedTextField(
            value = v,
            onValueChange = { st.set(f.key, it) },
            label = { Text(label) },
            supportingText = if (f.help.isNotEmpty()) { { Text(f.help) } } else null,
            singleLine = f.type != BuilderFieldType.MULTI,
            minLines = if (f.type == BuilderFieldType.MULTI) 2 else 1,
            keyboardOptions = KeyboardOptions.Default,
            trailingIcon = if (f.type == BuilderFieldType.COLOR && colorOf(v) != null) {
                { Box(Modifier.size(20.dp).background(colorOf(v)!!)) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        BuilderFieldType.BOOL -> ChipsField(f, v, listOf("", "true", "false"), { when (it) { "" -> tr("domyślnie", "default"); "true" -> tr("tak", "yes"); else -> tr("nie", "no") } }) { st.set(f.key, it) }
        BuilderFieldType.CHOICE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChipsField(f, v, listOf("") + f.options, { if (it.isEmpty()) tr("domyślnie", "default") else it }) { st.set(f.key, it) }
            val detail = when {
                f.key == "action" -> when (v) {
                    "remove" -> tr("Usuwa wskazany klucz w wybranym rodzaju.", "Removes the specified key from the selected type.")
                    "clear" -> tr("Czyści cały wybrany rodzaj. Przy pustym rodzaju czyści wszystkie wpisy.", "Clears the selected type. Leave blank to clear all entries.")
                    "republish" -> tr("Publikuje ponownie zapisane wpisy i opcje.", "Republishes saved entries and options.")
                    "batch" -> tr("Zapisuje i publikuje razem konfiguracje z pola entries.", "Saves and publishes the configurations in entries together.")
                    "open_app" -> tr("Otwiera Tasker Island Integration po włączeniu zezwolenia w Ustawieniach.", "Opens Tasker Island Integration if allowed in Settings.")
                    else -> ACTION_HELP[v]
                }
                f.options == TONES -> when (v) {
                    "accent" -> tr("Używa akcentu kolorystycznego wyspy.", "Uses the island accent color.")
                    "alert" -> tr("Używa koloru ostrzeżenia Essentials.", "Uses the Essentials warning color.")
                    "none" -> tr("Zachowuje własne kolory ikony.", "Keeps the original icon colors.")
                    else -> null
                }
                else -> null
            }
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        BuilderFieldType.GESTURE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(f.help, style = MaterialTheme.typography.bodySmall)
            if (f.key == "brief_tap") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("default" to tr("Pokaż stronę", "Show page"), "callback" to tr("Wyślij i pokaż", "Send and show"), "callback+collapse" to tr("Wyślij i zwiń", "Send and collapse")).forEach { (actions, label) ->
                        FilterChip(selected = v.ifBlank { "default" } == actions, onClick = { st.set(f.key, actions) }, label = { Text(label) })
                    }
                }
            }
            if (!quick || f.key != "brief_tap") ActionEditor(v, st.rules().actions(f.key)) { st.set(f.key, it) }
            else if (v.isNotBlank() && v !in listOf("default", "callback", "callback+collapse")) {
                Text(tr("Własna akcja: $v", "Custom action: $v"), style = MaterialTheme.typography.bodySmall)
            }
        }
        BuilderFieldType.BUTTONS -> if (!v.dynamic()) ButtonsEditor(st)
        BuilderFieldType.ROWS -> if (!v.dynamic()) RowsEditor(st)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipsField(f: BuilderField, value: String, options: List<String>, label: (String) -> String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(f.label, style = MaterialTheme.typography.labelLarge)
        if (f.help.isNotEmpty()) Text(f.help, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o ->
                FilterChip(selected = value == o, onClick = { onPick(o) }, label = { Text(label(o)) })
            }
            if (f.key != "action") FilterChip(value.dynamic(), { onPick("%") }, { Text("%") })
        }
        if (value.isNotEmpty() && value !in options) {
            OutlinedTextField(value, onPick, label = { Text(tr("Zmienna Taskera", "Tasker variable")) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionEditor(actions: String, allowed: List<String>, onChange: (String) -> Unit) {
    var advanced by remember { mutableStateOf(false) }
    val tokens = tokensOf(actions)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("callback" to tr("Wyślij zdarzenie", "Send event"), "collapse" to tr("Zwiń", "Collapse"), "ignore" to tr("Pomiń", "Ignore")).filter { it.first in allowed }.forEach { (token, label) ->
            FilterChip(selected = token in tokens, onClick = { onChange(toggleToken(actions, token)) }, label = { Text(label) })
        }
    }
    TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) tr("Ukryj opcje akcji", "Hide action options") else tr("Wszystkie akcje i kolejność", "All actions and order")) }
    if (advanced) {
        OutlinedTextField(
            value = actions,
            onValueChange = onChange,
            label = { Text(tr("Lista akcji w kolejności wykonania", "Actions in execution order")) },
            supportingText = { Text(tr("Połącz akcje znakiem +. Przykład  callback+expand:timer", "Join actions with +. Example  callback+expand:timer")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        ACTION_HELP.filterKeys { it in allowed }.forEach { (token, help) ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = token in tokens, onClick = { onChange(toggleToken(actions, token)) }, label = { Text(token) })
                Text(help, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            }
        }
    } else if (actions.isNotBlank()) {
        Text(actions, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ButtonsEditor(st: BuilderState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Przyciski (maks. 4)", "Buttons (up to 4)"), style = MaterialTheme.typography.labelLarge)
        Text(tr("Na stronie Brief przyciski pojawiają się po otwarciu karty. Jeśli wybierzesz callback, Tasker otrzyma %gesture=button, %id i opcjonalnie %value.", "Brief buttons appear when the card opens. With callback, Tasker receives %gesture=button, %id and optionally %value."), style = MaterialTheme.typography.bodySmall)
        st.buttons.forEachIndexed { index, button ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(button.label, { st.buttons[index] = button.copy(label = it) }, label = { Text(tr("Napis na przycisku", "Button label")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.id, { st.buttons[index] = button.copy(id = it) }, label = { Text(tr("Identyfikator (%id)", "Identifier (%id)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.value, { st.buttons[index] = button.copy(value = it) }, label = { Text(tr("Wartość (%value, opcjonalna)", "Value (%value, optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ActionEditor(button.actions, st.rules().actions("button")) { st.buttons[index] = button.copy(actions = it) }
                    MoveControls(index, st.buttons.size) { st.buttons.add(it, st.buttons.removeAt(index)) }
                    TextButton(onClick = { st.buttons.removeAt(index) }) { Text(tr("Usuń przycisk", "Remove button")) }
                }
            }
        }
        OutlinedButton(
            onClick = { st.buttons.add(SurfaceButton(actions = "callback")) },
            enabled = st.buttons.size < SurfaceButton.LIMIT,
        ) { Text(tr("Dodaj przycisk", "Add button")) }
    }
}

@Composable
private fun RowsEditor(st: BuilderState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("exp_rows", style = MaterialTheme.typography.labelLarge)
        Text(tr("Wiersze etykieta/wartość. Znaki ; i = kreator obsłuży sam (przełączy na zapis JSON).", "Label and value rows. The builder switches to JSON for labels or values containing ; or =."), style = MaterialTheme.typography.bodySmall)
        st.rows.forEachIndexed { i, r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(r.label, { st.rows[i] = r.copy(label = it) }, label = { Text(tr("Etykieta", "Label")) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(r.value, { st.rows[i] = r.copy(value = it) }, label = { Text(tr("Wartość", "Value")) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            MoveControls(i, st.rows.size) { st.rows.add(it, st.rows.removeAt(i)) }
            TextButton(onClick = { st.rows.removeAt(i) }) { Text(tr("Usuń wiersz", "Remove row")) }
        }
        OutlinedButton(onClick = { st.rows.add(Kv()) }) { Text(tr("+ Dodaj wiersz", "+ Add row")) }
    }
}
