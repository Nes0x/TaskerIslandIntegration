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
import androidx.compose.ui.platform.LocalContext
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
    icon: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(initiallyExpanded) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) context.getString(R.string.inline_collapse_46838b30) else context.getString(R.string.inline_expand_a5bc43ba)) { open = !open }
                .semantics { stateDescription = if (open) context.getString(R.string.inline_expanded_aeea3495) else context.getString(R.string.inline_collapsed_3f545724) }.heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                BuilderIcon(icon)
                Spacer(Modifier.width(10.dp))
            }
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
    val context = LocalContext.current
    val fieldValue = builderState.values[field.key] ?: ""
    val label = context.getString(field.label)
    val help = field.help.takeIf { it != 0 }?.let(context::getString).orEmpty()
    val characterLimitError = rules.characterLimit(field.key)
        ?.takeIf { fieldValue.length > it && !fieldValue.dynamic() }
        ?.let { context.getString(R.string.inline_field_too_long, it) }
    if (field.key == "token") return
    if (field.key in setOf("entries", "compact_cells", "exp_pages")) {
        Text(help, style = MaterialTheme.typography.bodySmall)
        ObjectListEditor(field.key, fieldValue) { builderState.setField(field.key, it) }
        ExpandablePanel("$label · JSON / %") {
            OutlinedTextField(fieldValue, { builderState.setField(field.key, it) }, maxLines = 6, modifier = Modifier.fillMaxWidth())
        }
        return
    }
    if (field.type in setOf(BuilderFieldType.ROWS, BuilderFieldType.BUTTONS)) {
        ExpandablePanel("$label · %") {
            OutlinedTextField(fieldValue, { builderState.setField(field.key, it) }, label = { Text(context.getString(R.string.inline_tasker_variable_69a258e5)) },
                enabled = !(field.type == BuilderFieldType.BUTTONS && builderState.buttons.isNotEmpty() || field.type == BuilderFieldType.ROWS && builderState.rows.isNotEmpty()))
        }
    }
    when (field.type) {
        BuilderFieldType.TEXT, BuilderFieldType.MULTI, BuilderFieldType.INT, BuilderFieldType.DECIMAL, BuilderFieldType.COLOR -> OutlinedTextField(
            value = fieldValue,
            onValueChange = { builderState.setField(field.key, it) },
            label = { Text(label) },
            isError = characterLimitError != null,
            supportingText = when {
                characterLimitError != null -> { { Text(characterLimitError, color = MaterialTheme.colorScheme.error) } }
                help.isNotEmpty() -> { { Text(help) } }
                else -> null
            },
            singleLine = field.type != BuilderFieldType.MULTI,
            minLines = if (field.type == BuilderFieldType.MULTI) 2 else 1,
            keyboardOptions = KeyboardOptions.Default,
            trailingIcon = if (field.type == BuilderFieldType.COLOR && colorOf(fieldValue) != null) {
                { Box(Modifier.size(20.dp).background(colorOf(fieldValue)!!)) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        BuilderFieldType.BOOL -> ChipsField(field, fieldValue, listOf("", "true", "false"), { choiceLabel(field, it) }) { builderState.setField(field.key, it) }
        BuilderFieldType.CHOICE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChipsField(field, fieldValue, listOf("") + field.options, { choiceLabel(field, it) }) { builderState.setField(field.key, it) }
            val detail = when {
                field.key == "action" -> when (fieldValue) {
                    "remove" -> context.getString(R.string.inline_removes_the_specified_key_fr_ecf1a0b6)
                    "clear" -> context.getString(R.string.inline_clears_the_selected_type_lea_16e29374)
                    "republish" -> context.getString(R.string.inline_republishes_saved_entries_an_bc97789e)
                    "batch" -> context.getString(R.string.inline_saves_and_publishes_the_conf_739999be)
                    "open_app" -> context.getString(R.string.inline_opens_tasker_island_integrat_75b91046)
                    else -> ACTION_HELP[fieldValue]?.let(context::getString)
                }
                field.options == TONES -> when (fieldValue) {
                    "accent" -> context.getString(R.string.inline_uses_the_island_accent_color_55bde464)
                    "alert" -> context.getString(R.string.inline_uses_the_essentials_warning_bf001eab)
                    "none" -> context.getString(R.string.inline_keeps_the_original_icon_colo_50030151)
                    else -> null
                }
                else -> null
            }
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        BuilderFieldType.GESTURE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (field.key == "brief_tap") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("default" to context.getString(R.string.inline_show_page_e4d3a604), "callback" to context.getString(R.string.inline_send_and_show_7e8613c6), "callback+collapse" to context.getString(R.string.inline_send_and_collapse_b69d0e0d)).forEach { (actions, label) ->
                        FilterChip(selected = fieldValue.ifBlank { "default" } == actions, onClick = { builderState.setField(field.key, actions) }, label = { Text(label) })
                    }
                }
            }
            if (!quick || field.key != "brief_tap") ActionEditor(fieldValue, rules.actions(field.key)) { builderState.setField(field.key, it) }
            else if (fieldValue.isNotBlank() && fieldValue !in listOf("default", "callback", "callback+collapse")) {
                Text(context.getString(R.string.inline_custom_action_c1beb7c4) + actionSummary(fieldValue), style = MaterialTheme.typography.bodySmall)
            }
        }
        BuilderFieldType.BUTTONS -> if (!fieldValue.dynamic()) ButtonsEditor(builderState, rules)
        BuilderFieldType.ROWS -> if (!fieldValue.dynamic()) RowsEditor(builderState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipsField(field: BuilderField, value: String, options: List<String>, label: @Composable (String) -> String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(context.getString(field.label), style = MaterialTheme.typography.labelLarge)
        if (field.help != 0) Text(context.getString(field.help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val icon = when {
                    field.key == "action" && option.isNotBlank() -> commandIcon(option)
                    field.key == "kind" && option.isNotBlank() -> option
                    else -> null
                }
                FilterChip(selected = value == option, onClick = { onPick(option) },
                    leadingIcon = if (icon != null) { { PluginIcon(icon, Modifier.size(18.dp)) } } else null,
                    label = { Text(label(option)) })
            }
            if (field.key != "action") FilterChip(value.dynamic(), { onPick("%") }, { Text("%") })
        }
        if (value.isNotEmpty() && value !in options) {
            OutlinedTextField(value, onPick, label = { Text(context.getString(R.string.inline_tasker_variable_69a258e5)) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionEditor(actions: String, allowed: List<String>, onChange: (String) -> Unit) {
    val context = LocalContext.current
    var advanced by remember { mutableStateOf(false) }
    val tokens = tokensOf(actions)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("callback" to context.getString(R.string.inline_send_event_967dab18), "collapse" to context.getString(R.string.inline_collapse_46838b30), "ignore" to context.getString(R.string.inline_ignore_6968b73c)).filter { it.first in allowed }.forEach { (token, label) ->
            FilterChip(selected = token in tokens, onClick = { onChange(toggleToken(actions, token)) },
                leadingIcon = { PluginIcon(commandIcon(token), Modifier.size(18.dp)) }, label = { Text(label) })
        }
    }
    TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) context.getString(R.string.inline_hide_action_options_190deb30) else context.getString(R.string.inline_all_actions_and_order_8fe4c8b6)) }
    if (advanced) {
        OutlinedTextField(
            value = actions,
            onValueChange = onChange,
            label = { Text(context.getString(R.string.inline_actions_in_execution_order_ebbdeaae)) },
            supportingText = { Text(context.getString(R.string.inline_join_actions_with_example_ca_00da97d2)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        ACTION_HELP.filterKeys { it in allowed }.forEach { (token, help) ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = token in tokens, onClick = { onChange(toggleToken(actions, token)) },
                    leadingIcon = { PluginIcon(commandIcon(token), Modifier.size(18.dp)) }, label = { Text(actionLabel(token)) })
                Text(context.getString(help), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            }
        }
    } else if (actions.isNotBlank()) {
        Text(actionSummary(actions), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ButtonsEditor(builderState: BuilderState, rules: BuilderRules) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(context.getString(R.string.inline_buttons_up_to_4_05d1d25c), style = MaterialTheme.typography.labelLarge)
        Text(context.getString(R.string.inline_add_buttons_to_the_view_each_15ca830d), style = MaterialTheme.typography.bodySmall)
        builderState.buttons.forEachIndexed { index, button ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(button.label, { builderState.buttons[index] = button.copy(label = it) }, label = { Text(context.getString(R.string.inline_button_label_e19d60a5)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.identifier, { builderState.buttons[index] = button.copy(identifier = it) }, label = { Text(context.getString(R.string.inline_identifier_id_6787905b)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.value, { builderState.buttons[index] = button.copy(value = it) }, label = { Text(context.getString(R.string.inline_value_value_optional_eb60c812)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ActionEditor(button.actions, rules.actions("button")) { builderState.buttons[index] = button.copy(actions = it) }
                    MoveControls(index, builderState.buttons.size) { builderState.buttons.add(it, builderState.buttons.removeAt(index)) }
                    TextButton(onClick = { builderState.buttons.removeAt(index) }) { Text(context.getString(R.string.inline_remove_button_c6cfa41e)) }
                }
            }
        }
        OutlinedButton(
            onClick = { builderState.buttons.add(SurfaceButton(actions = "callback")) },
            enabled = builderState.buttons.size < SurfaceButton.LIMIT,
        ) { Text(context.getString(R.string.inline_add_button_b49ead73)) }
    }
}

@Composable
private fun RowsEditor(builderState: BuilderState) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(context.getString(R.string.inline_information_rows_4ab5aef4), style = MaterialTheme.typography.labelLarge)
        Text(context.getString(R.string.inline_label_and_value_rows_the_bui_0b06aaea), style = MaterialTheme.typography.bodySmall)
        builderState.rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(row.label, { builderState.rows[index] = row.copy(label = it) }, label = { Text(context.getString(R.string.inline_label_39d86997)) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(row.value, { builderState.rows[index] = row.copy(value = it) }, label = { Text(context.getString(R.string.inline_value_c0a60e09)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            MoveControls(index, builderState.rows.size) { builderState.rows.add(it, builderState.rows.removeAt(index)) }
            TextButton(onClick = { builderState.rows.removeAt(index) }) { Text(context.getString(R.string.inline_remove_row_9ed817e8)) }
        }
        OutlinedButton(onClick = { builderState.rows.add(BuilderRow()) }) { Text(context.getString(R.string.inline_add_row_8184648e)) }
    }
}
