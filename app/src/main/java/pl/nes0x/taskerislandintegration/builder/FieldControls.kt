package pl.nes0x.taskerislandintegration.builder

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.configuration.SurfaceRow
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.flagValue
import pl.nes0x.taskerislandintegration.configuration.validation.ACTION_HELP
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderField
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.configuration.validation.TONES
import pl.nes0x.taskerislandintegration.tasker.PluginIcon
import pl.nes0x.taskerislandintegration.tasker.commandIcon
import pl.nes0x.taskerislandintegration.ui.FieldTitle
import pl.nes0x.taskerislandintegration.ui.HelpButton
import pl.nes0x.taskerislandintegration.ui.IslandInputShape
import pl.nes0x.taskerislandintegration.ui.SwitchRow

private fun tokensOf(fieldValue: String): List<String> = fieldValue.split("+", ",").map { it.trim() }.filter { it.isNotEmpty() }

private fun toggleToken(currentActions: String, token: String): String {
    val selectedTokens = tokensOf(currentActions).toMutableList()
    if (token in selectedTokens) selectedTokens.remove(token) else selectedTokens.add(token)
    return selectedTokens.joinToString("+")
}

@Composable
internal fun BooleanField(
    field: BuilderField, rawValue: String, rules: BuilderRules,
    showFieldIcon: Boolean = false, onPick: (String) -> Unit,
) {
    val label = stringResource(field.label)
    val value = rawValue.flagValue()?.toString() ?: rawValue
    val options = listOf("", "true", "false")
    // In a partial update an omitted flag leaves the previous value alone.
    if (value !in options || (rules.partialUpdate && field.key != "merge")) {
        ChipsField(field, value, options, {
            if (it.isEmpty() && rules.partialUpdate && field.key != "merge") stringResource(R.string.keep_current)
            else choiceLabel(field, it)
        }, showFieldIcon = showFieldIcon, onPick = onPick)
        return
    }
    val checked = when (field.key) {
        "expanded" -> rules.surface
        "compact_visible", "line_visible", "page", "page_header", "input_clear", "moving_lights" -> value != "false"
        else -> value == "true"
    }
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SwitchRow(label, checked) { onPick(it.toString()) } }
        if (field.help != 0) HelpButton(label, stringResource(field.help))
        Box {
            val more = stringResource(R.string.more_for, label)
            IconButton(onClick = { menu = true }) {
                Text("⋮", Modifier.clearAndSetSemantics { contentDescription = more }, style = MaterialTheme.typography.titleLarge)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                (options + "%").forEach { option ->
                    DropdownMenuItem(
                        text = {
                            val name = if (option == "%") stringResource(R.string.inline_tasker_variable_69a258e5)
                                else choiceLabel(field, option)
                            Text(if (option == value) "✓ $name" else name)
                        },
                        onClick = { menu = false; onPick(option) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipsField(
    field: BuilderField, value: String, options: List<String>, label: @Composable (String) -> String,
    showFieldIcon: Boolean = false, onPick: (String) -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val description = field.help.takeIf { it != 0 }?.let(context::getString).orEmpty()
        val help = if (field.options == TONES) listOf(
            description,
            stringResource(R.string.inline_uses_the_island_accent_color_55bde464),
            stringResource(R.string.inline_uses_the_essentials_warning_bf001eab),
            stringResource(R.string.inline_keeps_the_original_icon_colo_50030151),
        ).joinToString("\n\n") else description
        FieldTitle(
            if (field.key == "action") stringResource(R.string.choose_command) else stringResource(field.label),
            help,
            leadingIcon = if (showFieldIcon) ({ FormFieldIcon(field) }) else null,
        )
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
            if (field.key != "action") {
                val variable = stringResource(R.string.inline_tasker_variable_69a258e5)
                FilterChip(value == "%" || value.dynamic(), { if (!value.dynamic()) onPick("%") }, {
                    Text("%", Modifier.clearAndSetSemantics { contentDescription = variable })
                })
            }
        }
        if (value.isNotEmpty() && value !in options) {
            if (field.key != "kind" || value !in field.options) {
                OutlinedTextField(
                    value, onPick, label = { Text(stringResource(R.string.inline_tasker_variable_69a258e5)) },
                    supportingText = { Text(choiceVariableHint(field, options)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = IslandInputShape,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionEditor(actions: String, allowed: List<String>, onChange: (String) -> Unit) {
    val context = LocalContext.current
    var advanced by rememberSaveable { mutableStateOf(false) }
    val tokens = tokensOf(actions)
    if (!advanced) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("callback" to context.getString(R.string.inline_send_event_967dab18), "collapse" to context.getString(R.string.inline_collapse_46838b30), "ignore" to context.getString(R.string.inline_ignore_6968b73c)).filter { it.first in allowed }.forEach { (token, label) ->
            FilterChip(selected = token in tokens, onClick = { onChange(toggleToken(actions, token)) },
                leadingIcon = { PluginIcon(commandIcon(token), Modifier.size(18.dp)) }, label = { Text(label) })
        }
    }
    if ("clear" in tokens) Text(stringResource(R.string.inline_remove_all_saved_items_cards_88e2a0cf), color = MaterialTheme.colorScheme.error)
    TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) context.getString(R.string.inline_hide_action_options_190deb30) else context.getString(R.string.inline_all_actions_and_order_8fe4c8b6)) }
    if (advanced) {
        OutlinedTextField(
            value = actions,
            onValueChange = onChange,
            label = { Text(context.getString(R.string.inline_actions_in_execution_order_ebbdeaae)) },
            supportingText = {
                Column {
                    Text(stringResource(R.string.inline_join_actions_with_example_ca_00da97d2))
                    if (actions == "%" || actions.dynamic()) Text(allowed.joinToString(", "))
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = IslandInputShape,
        )
        ACTION_HELP.filterKeys { it in allowed }.forEach { (token, help) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = token in tokens, onClick = { onChange(toggleToken(actions, token)) },
                    modifier = Modifier.weight(1f, fill = false), leadingIcon = { PluginIcon(commandIcon(token), Modifier.size(18.dp)) }, label = { Text(actionLabel(token)) })
                HelpButton(actionLabel(token), context.getString(help), adjacent = true)
            }
        }
    } else if (tokens.size > 1 || tokens.any { it !in setOf("callback", "collapse", "ignore") }) {
        Text(actionSummary(actions), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun ButtonsEditor(builderState: BuilderState, rules: BuilderRules) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldTitle(stringResource(R.string.inline_buttons_up_to_4_05d1d25c), stringResource(R.string.inline_add_buttons_to_the_view_each_15ca830d)) {
            PluginIcon("button", Modifier.size(20.dp))
        }
        builderState.buttons.forEachIndexed { index, button ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(button.label, { builderState.buttons[index] = button.copy(label = it) }, label = { Text(context.getString(R.string.inline_button_label_e19d60a5)) },
                        supportingText = variableSupport("label", button.label), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = IslandInputShape)
                    OutlinedTextField(button.identifier, { builderState.buttons[index] = button.copy(identifier = it) }, label = { Text(context.getString(R.string.inline_identifier_id_6787905b)) },
                        supportingText = variableSupport("id", button.identifier), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = IslandInputShape)
                    OutlinedTextField(button.value, { builderState.buttons[index] = button.copy(value = it) }, label = { Text(context.getString(R.string.inline_value_value_optional_eb60c812)) },
                        supportingText = variableSupport("value", button.value), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = IslandInputShape)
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
internal fun RowsEditor(builderState: BuilderState) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldTitle(stringResource(R.string.inline_information_rows_4ab5aef4), stringResource(R.string.inline_label_and_value_rows_the_bui_0b06aaea)) {
            PluginIcon("items", Modifier.size(20.dp))
        }
        builderState.rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(row.label, { builderState.rows[index] = row.copy(label = it) }, label = { Text(context.getString(R.string.inline_label_39d86997)) },
                    supportingText = variableSupport("label", row.label), singleLine = true, modifier = Modifier.weight(1f), shape = IslandInputShape)
                OutlinedTextField(row.value, { builderState.rows[index] = row.copy(value = it) }, label = { Text(context.getString(R.string.inline_value_c0a60e09)) },
                    supportingText = variableSupport("value", row.value), singleLine = true, modifier = Modifier.weight(1f), shape = IslandInputShape)
            }
            MoveControls(index, builderState.rows.size) { builderState.rows.add(it, builderState.rows.removeAt(index)) }
            TextButton(onClick = { builderState.rows.removeAt(index) }) { Text(context.getString(R.string.inline_remove_row_9ed817e8)) }
        }
        OutlinedButton(enabled = builderState.rows.size < ConfigurationJson.ROWS_LIMIT, onClick = { builderState.rows.add(SurfaceRow()) }) { Text(context.getString(R.string.inline_add_row_8184648e)) }
    }
}
