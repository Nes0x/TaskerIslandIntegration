package pl.nes0x.taskerislandintergration

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

private fun tokensOf(v: String): List<String> = v.split("+", ",").map { it.trim() }.filter { it.isNotEmpty() }

private fun toggleToken(cur: String, t: String): String {
    val l = tokensOf(cur).toMutableList()
    if (t in l) l.remove(t) else l.add(t)
    return l.joinToString("+")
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
internal fun FieldEditor(f: BuilderField, st: BuilderState, rules: BuilderRules, quick: Boolean = false) {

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
            if (!quick || f.key != "brief_tap") ActionEditor(v, rules.actions(f.key)) { st.set(f.key, it) }
            else if (v.isNotBlank() && v !in listOf("default", "callback", "callback+collapse")) {
                Text(tr("Własna akcja: $v", "Custom action: $v"), style = MaterialTheme.typography.bodySmall)
            }
        }
        BuilderFieldType.BUTTONS -> if (!v.dynamic()) ButtonsEditor(st, rules)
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
private fun ButtonsEditor(st: BuilderState, rules: BuilderRules) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Przyciski (maks. 4)", "Buttons (up to 4)"), style = MaterialTheme.typography.labelLarge)
        Text(tr("Na stronie Brief przyciski pojawiają się po otwarciu karty. Jeśli wybierzesz callback, Tasker otrzyma %gesture=button, %id i opcjonalnie %value.", "Brief buttons appear when the card opens. With callback, Tasker receives %gesture=button, %id and optionally %value."), style = MaterialTheme.typography.bodySmall)
        st.buttons.forEachIndexed { index, button ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(button.label, { st.buttons[index] = button.copy(label = it) }, label = { Text(tr("Napis na przycisku", "Button label")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.id, { st.buttons[index] = button.copy(id = it) }, label = { Text(tr("Identyfikator (%id)", "Identifier (%id)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.value, { st.buttons[index] = button.copy(value = it) }, label = { Text(tr("Wartość (%value, opcjonalna)", "Value (%value, optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ActionEditor(button.actions, rules.actions("button")) { st.buttons[index] = button.copy(actions = it) }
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
