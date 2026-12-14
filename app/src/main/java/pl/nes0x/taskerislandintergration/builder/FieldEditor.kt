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

private fun tokensOf(fieldValue: String): List<String> = fieldValue.split("+", ",").map { it.trim() }.filter { it.isNotEmpty() }

private fun toggleToken(currentActions: String, token: String): String {
    val selectedTokens = tokensOf(currentActions).toMutableList()
    if (token in selectedTokens) selectedTokens.remove(token) else selectedTokens.add(token)
    return selectedTokens.joinToString("+")
}

@Composable
internal fun ExpandablePanel(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(initiallyExpanded) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) localizedText("Zwiń", "Collapse") else localizedText("Rozwiń", "Expand")) { open = !open }
                .semantics { stateDescription = if (open) localizedText("Rozwinięte", "Expanded") else localizedText("Zwinięte", "Collapsed") }.heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(if (open) "−" else "+", Modifier.clearAndSetSemantics {}, color = MaterialTheme.colorScheme.primary)
        }
        if (open) Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        HorizontalDivider()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FieldEditor(field: BuilderField, builderState: BuilderState, rules: BuilderRules, quick: Boolean = false) {

    val fieldValue = builderState.values[field.key] ?: ""
    val label = when (field.label) {
        "key" -> localizedText("Identyfikator", "Identifier")
        "text" -> localizedText("Tekst pigułki", "Pill text")
        "text2" -> localizedText("Drugi tekst", "Second text")
        "emoji" -> localizedText("Ikona emoji", "Emoji icon")
        "match_title" -> localizedText("Tytuł utworu", "Track title")
        "title" -> localizedText("Nazwa przełącznika", "Switch label")
        "exp_title" -> localizedText("Tytuł widoku", "View title")
        "exp_body" -> localizedText("Opis widoku", "View description")
        "peek_ms" -> localizedText("Czas podglądu (ms)", "Preview duration (ms)")
        localizedText("Po kliknięciu karty (brief_tap)", "On card tap (brief_tap)") -> localizedText("Po dotknięciu karty", "On card tap")
        else -> field.label
    }
    if (field.key == "token") return
    if (field.key in setOf("entries", "compact_cells", "exp_pages")) {
        Text(field.help, style = MaterialTheme.typography.bodySmall)
        ObjectListEditor(field.key, fieldValue) { builderState.setField(field.key, it) }
        ExpandablePanel("$label · JSON / %") {
            OutlinedTextField(fieldValue, { builderState.setField(field.key, it) }, maxLines = 6, modifier = Modifier.fillMaxWidth())
        }
        return
    }
    if (field.type in setOf(BuilderFieldType.ROWS, BuilderFieldType.BUTTONS)) {
        ExpandablePanel("$label · %") {
            OutlinedTextField(fieldValue, { builderState.setField(field.key, it) }, label = { Text(localizedText("Zmienna Taskera", "Tasker variable")) },
                enabled = !(field.type == BuilderFieldType.BUTTONS && builderState.buttons.isNotEmpty() || field.type == BuilderFieldType.ROWS && builderState.rows.isNotEmpty()))
        }
    }
    when (field.type) {
        BuilderFieldType.TEXT, BuilderFieldType.MULTI, BuilderFieldType.INT, BuilderFieldType.DECIMAL, BuilderFieldType.COLOR -> OutlinedTextField(
            value = fieldValue,
            onValueChange = { builderState.setField(field.key, it) },
            label = { Text(label) },
            supportingText = if (field.help.isNotEmpty()) { { Text(field.help) } } else null,
            singleLine = field.type != BuilderFieldType.MULTI,
            minLines = if (field.type == BuilderFieldType.MULTI) 2 else 1,
            keyboardOptions = KeyboardOptions.Default,
            trailingIcon = if (field.type == BuilderFieldType.COLOR && colorOf(fieldValue) != null) {
                { Box(Modifier.size(20.dp).background(colorOf(fieldValue)!!)) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        BuilderFieldType.BOOL -> ChipsField(field, fieldValue, listOf("", "true", "false"), { when (it) { "" -> localizedText("domyślnie", "default"); "true" -> localizedText("tak", "yes"); else -> localizedText("nie", "no") } }) { builderState.setField(field.key, it) }
        BuilderFieldType.CHOICE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChipsField(field, fieldValue, listOf("") + field.options, { if (it.isEmpty()) localizedText("domyślnie", "default") else it }) { builderState.setField(field.key, it) }
            val detail = when {
                field.key == "action" -> when (fieldValue) {
                    "remove" -> localizedText("Usuwa wskazany klucz w wybranym rodzaju.", "Removes the specified key from the selected type.")
                    "clear" -> localizedText("Czyści cały wybrany rodzaj. Przy pustym rodzaju czyści wszystkie wpisy.", "Clears the selected type. Leave blank to clear all entries.")
                    "republish" -> localizedText("Publikuje ponownie zapisane wpisy i opcje.", "Republishes saved entries and options.")
                    "batch" -> localizedText("Zapisuje i publikuje razem konfiguracje z pola entries.", "Saves and publishes the configurations in entries together.")
                    "open_app" -> localizedText("Otwiera Tasker Island Integration po włączeniu zezwolenia w Ustawieniach.", "Opens Tasker Island Integration if allowed in Settings.")
                    else -> ACTION_HELP[fieldValue]
                }
                field.options == TONES -> when (fieldValue) {
                    "accent" -> localizedText("Używa akcentu kolorystycznego wyspy.", "Uses the island accent color.")
                    "alert" -> localizedText("Używa koloru ostrzeżenia Essentials.", "Uses the Essentials warning color.")
                    "none" -> localizedText("Zachowuje własne kolory ikony.", "Keeps the original icon colors.")
                    else -> null
                }
                else -> null
            }
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        BuilderFieldType.GESTURE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(field.help, style = MaterialTheme.typography.bodySmall)
            if (field.key == "brief_tap") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("default" to localizedText("Pokaż stronę", "Show page"), "callback" to localizedText("Wyślij i pokaż", "Send and show"), "callback+collapse" to localizedText("Wyślij i zwiń", "Send and collapse")).forEach { (actions, label) ->
                        FilterChip(selected = fieldValue.ifBlank { "default" } == actions, onClick = { builderState.setField(field.key, actions) }, label = { Text(label) })
                    }
                }
            }
            if (!quick || field.key != "brief_tap") ActionEditor(fieldValue, rules.actions(field.key)) { builderState.setField(field.key, it) }
            else if (fieldValue.isNotBlank() && fieldValue !in listOf("default", "callback", "callback+collapse")) {
                Text(localizedText("Własna akcja: $fieldValue", "Custom action: $fieldValue"), style = MaterialTheme.typography.bodySmall)
            }
        }
        BuilderFieldType.BUTTONS -> if (!fieldValue.dynamic()) ButtonsEditor(builderState, rules)
        BuilderFieldType.ROWS -> if (!fieldValue.dynamic()) RowsEditor(builderState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipsField(field: BuilderField, value: String, options: List<String>, label: (String) -> String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(field.label, style = MaterialTheme.typography.labelLarge)
        if (field.help.isNotEmpty()) Text(field.help, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                FilterChip(selected = value == option, onClick = { onPick(option) }, label = { Text(label(option)) })
            }
            if (field.key != "action") FilterChip(value.dynamic(), { onPick("%") }, { Text("%") })
        }
        if (value.isNotEmpty() && value !in options) {
            OutlinedTextField(value, onPick, label = { Text(localizedText("Zmienna Taskera", "Tasker variable")) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionEditor(actions: String, allowed: List<String>, onChange: (String) -> Unit) {
    var advanced by remember { mutableStateOf(false) }
    val tokens = tokensOf(actions)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("callback" to localizedText("Wyślij zdarzenie", "Send event"), "collapse" to localizedText("Zwiń", "Collapse"), "ignore" to localizedText("Pomiń", "Ignore")).filter { it.first in allowed }.forEach { (token, label) ->
            FilterChip(selected = token in tokens, onClick = { onChange(toggleToken(actions, token)) }, label = { Text(label) })
        }
    }
    TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) localizedText("Ukryj opcje akcji", "Hide action options") else localizedText("Wszystkie akcje i kolejność", "All actions and order")) }
    if (advanced) {
        OutlinedTextField(
            value = actions,
            onValueChange = onChange,
            label = { Text(localizedText("Lista akcji w kolejności wykonania", "Actions in execution order")) },
            supportingText = { Text(localizedText("Połącz akcje znakiem +. Przykład  callback+expand:timer", "Join actions with +. Example  callback+expand:timer")) },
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
private fun ButtonsEditor(builderState: BuilderState, rules: BuilderRules) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(localizedText("Przyciski (maks. 4)", "Buttons (up to 4)"), style = MaterialTheme.typography.labelLarge)
        Text(localizedText("Na stronie Brief przyciski pojawiają się po otwarciu karty. Jeśli wybierzesz callback, Tasker otrzyma %gesture=button, %id i opcjonalnie %value.", "Brief buttons appear when the card opens. With callback, Tasker receives %gesture=button, %id and optionally %value."), style = MaterialTheme.typography.bodySmall)
        builderState.buttons.forEachIndexed { index, button ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(button.label, { builderState.buttons[index] = button.copy(label = it) }, label = { Text(localizedText("Napis na przycisku", "Button label")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.identifier, { builderState.buttons[index] = button.copy(identifier = it) }, label = { Text(localizedText("Identyfikator (%id)", "Identifier (%id)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.value, { builderState.buttons[index] = button.copy(value = it) }, label = { Text(localizedText("Wartość (%value, opcjonalna)", "Value (%value, optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ActionEditor(button.actions, rules.actions("button")) { builderState.buttons[index] = button.copy(actions = it) }
                    MoveControls(index, builderState.buttons.size) { builderState.buttons.add(it, builderState.buttons.removeAt(index)) }
                    TextButton(onClick = { builderState.buttons.removeAt(index) }) { Text(localizedText("Usuń przycisk", "Remove button")) }
                }
            }
        }
        OutlinedButton(
            onClick = { builderState.buttons.add(SurfaceButton(actions = "callback")) },
            enabled = builderState.buttons.size < SurfaceButton.LIMIT,
        ) { Text(localizedText("Dodaj przycisk", "Add button")) }
    }
}

@Composable
private fun RowsEditor(builderState: BuilderState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("exp_rows", style = MaterialTheme.typography.labelLarge)
        Text(localizedText("Wiersze etykieta/wartość. Znaki ; i = kreator obsłuży sam (przełączy na zapis JSON).", "Label and value rows. The builder switches to JSON for labels or values containing ; or =."), style = MaterialTheme.typography.bodySmall)
        builderState.rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(row.label, { builderState.rows[index] = row.copy(label = it) }, label = { Text(localizedText("Etykieta", "Label")) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(row.value, { builderState.rows[index] = row.copy(value = it) }, label = { Text(localizedText("Wartość", "Value")) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            MoveControls(index, builderState.rows.size) { builderState.rows.add(it, builderState.rows.removeAt(index)) }
            TextButton(onClick = { builderState.rows.removeAt(index) }) { Text(localizedText("Usuń wiersz", "Remove row")) }
        }
        OutlinedButton(onClick = { builderState.rows.add(BuilderRow()) }) { Text(localizedText("+ Dodaj wiersz", "+ Add row")) }
    }
}
