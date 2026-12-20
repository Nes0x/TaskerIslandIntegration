package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sameerasw.island.sdk.IslandCardShape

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
    card: Boolean = false,
    showDivider: Boolean = !card,
    nested: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val panelModifier = if (card) {
        Modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer)
    } else Modifier
    val inset = when {
        card -> 14.dp
        nested -> 8.dp
        else -> 4.dp
    }
    Column(Modifier.fillMaxWidth().then(panelModifier)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) context.getString(R.string.inline_collapse_46838b30) else context.getString(R.string.inline_expand_a5bc43ba)) { open = !open }
                .semantics { stateDescription = if (open) context.getString(R.string.inline_expanded_aeea3495) else context.getString(R.string.inline_collapsed_3f545724) }.heightIn(min = 58.dp).padding(horizontal = inset, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                val size = if (nested) 18.dp else 22.dp
                if (icon in setOf("peek", "query", "event", "json", "action", "items", "page", "input", "button", "tap", "refresh")) {
                    PluginIcon(icon, Modifier.size(size))
                } else if (nested) {
                    BuilderIcon(icon, Modifier.size(size))
                } else BuilderIcon(icon)
                Spacer(Modifier.width(if (nested) 10.dp else 12.dp))
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(if (open) "−" else "+", Modifier.clearAndSetSemantics {}, color = MaterialTheme.colorScheme.primary)
        }
        if (open) Column(
            Modifier.padding(start = inset, end = inset, top = if (nested) 6.dp else 0.dp, bottom = if (nested) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (card || nested) 18.dp else 12.dp),
            content = content,
        )
        if (showDivider) {
            if (nested) HorizontalDivider(Modifier.padding(horizontal = inset), color = MaterialTheme.colorScheme.outlineVariant)
            else HorizontalDivider()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FieldEditor(
    field: BuilderField,
    builderState: BuilderState,
    rules: BuilderRules,
    quick: Boolean = false,
    showFieldIcon: Boolean = true,
) {
    val context = LocalContext.current
    val fieldValue = builderState.values.builderFieldValue(builderState.mode, field.key)
    val label = context.getString(field.label)
    val leading: (@Composable () -> Unit)? = if (showFieldIcon) ({ FormFieldIcon(field) }) else null
    val help = field.help.takeIf { it != 0 }?.let(context::getString).orEmpty()
    val characterLimitError = rules.characterLimit(field.key)
        ?.takeIf { fieldValue.length > it && !fieldValue.dynamic() }
        ?.let { context.getString(R.string.inline_field_too_long, it) }
    if (field.key == "token") return
    if (field.key in symbolFields) {
        val imageKey = symbolFields[field.key]
        SymbolField(label, help, fieldValue, imageKey?.let { builderState.values[it].orEmpty() }) { emoji, image ->
            builderState.setField(field.key, emoji)
            imageKey?.let { builderState.setField(it, image) }
        }
        return
    }
    if (field.key in setOf("entries", "compact_cells", "exp_pages")) {
        FieldTitle(label, help, leadingIcon = leading)
        ObjectListEditor(field.key, fieldValue) { builderState.setField(field.key, it) }
        if (remember(field.key, fieldValue) { checkEmbeddedImages(mapOf(field.key to fieldValue)).omitted }) {
            Text(stringResource(R.string.image_size_field_warning), style = MaterialTheme.typography.bodySmall)
        }
        ListTextEditor(field.key, fieldValue) { builderState.setField(field.key, it) }
        return
    }
    if ((field.type == BuilderFieldType.BUTTONS && builderState.buttons.isEmpty()) ||
        (field.type == BuilderFieldType.ROWS && builderState.rows.isEmpty())) {
        ListTextEditor(field.key, fieldValue, stringResource(R.string.list_variable, label)) {
            builderState.setField(field.key, it)
        }
    }
    when (field.type) {
        BuilderFieldType.TEXT, BuilderFieldType.MULTI, BuilderFieldType.INT, BuilderFieldType.DECIMAL, BuilderFieldType.COLOR -> OutlinedTextField(
            value = fieldValue,
            onValueChange = { builderState.setVisibleField(field.key, it) },
            label = { Text(label) },
            leadingIcon = leading,
            isError = characterLimitError != null,
            supportingText = when {
                characterLimitError != null -> { { Text(characterLimitError, color = MaterialTheme.colorScheme.error) } }
                field.key in embeddedImageFields && fieldValue.exceedsEmbeddedImageLimit() ->
                    { { Text(stringResource(R.string.image_size_field_warning)) } }
                else -> variableSupport(field.key, fieldValue)
            },
            singleLine = field.type != BuilderFieldType.MULTI,
            minLines = if (field.type == BuilderFieldType.MULTI) 2 else 1,
            trailingIcon = if (help.isNotEmpty() || field.type == BuilderFieldType.COLOR) {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (field.type == BuilderFieldType.COLOR) {
                            FormColorButton(label, fieldValue, backgroundField = field.key == "exp_bg") {
                                builderState.setField(field.key, it)
                            }
                        }
                        HelpButton(label, help)
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        BuilderFieldType.BOOL -> BooleanField(field, fieldValue, rules, showFieldIcon) { builderState.setField(field.key, it) }
        BuilderFieldType.CHOICE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val action = builderState.values["action"]?.normalizedChoice()
            val options = when {
                field.key == "action" -> field.options
                field.key == "kind" && action in setOf("collapse", "dismiss", "keep_alive") -> listOf("", "item", "brief")
                else -> listOf("") + field.options
            }
            ChipsField(field, fieldValue, options, {
                if (field.key == "kind" && it.isEmpty()) {
                    if (action == "clear") stringResource(R.string.plugin_all) else stringResource(R.string.default_pill)
                } else choiceLabel(field, it)
            }, showFieldIcon = showFieldIcon) { selection ->
                builderState.setField(field.key, selection)
            }
            if (field.key == "shape") {
                val configuration = rules.payload()
                if (fieldValue.isNotBlank() && !fieldValue.dynamic() && fieldValue != "%") {
                    Text(stringResource(R.string.brief_shape_preview), style = MaterialTheme.typography.labelSmall)
                    BriefCardPreview(configuration)
                }
                if (briefCardShape(fieldValue) == IslandCardShape.SQUARE &&
                    IslandBridge.previewHostInfo?.supportsCardShapes != false
                ) {
                    Text(
                        stringResource(R.string.brief_shape_pair_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (IslandBridge.previewHostInfo?.supportsCardShapes == false) {
                    Text(
                        stringResource(R.string.brief_shape_unsupported),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (field.key == "action") commandDescription(fieldValue)?.let {
                Text(stringResource(it), style = MaterialTheme.typography.bodySmall)
            }
        }
        BuilderFieldType.GESTURE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldTitle(label, help, leadingIcon = leading)
            if (field.key == "brief_tap") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("default" to context.getString(R.string.inline_show_page_e4d3a604), "callback" to context.getString(R.string.inline_send_and_show_7e8613c6), "callback+collapse" to context.getString(R.string.inline_send_and_collapse_b69d0e0d)).forEach { (actions, label) ->
                        FilterChip(selected = fieldValue.ifBlank { "default" } == actions, onClick = { builderState.setField(field.key, actions) }, label = { Text(label) })
                    }
                }
            }
            if (quick && field.key == "brief_tap") {
                val custom = fieldValue.isNotBlank() && fieldValue !in listOf("default", "callback", "callback+collapse")
                ExpandablePanel(
                    stringResource(R.string.inline_advanced_card_tap_actions_3978858d),
                    initiallyExpanded = custom,
                    icon = "action",
                    nested = true,
                    showDivider = false,
                ) {
                    ActionEditor(fieldValue, rules.actions(field.key)) { builderState.setField(field.key, it) }
                }
            } else ActionEditor(fieldValue, rules.actions(field.key)) { builderState.setField(field.key, it) }
        }
        BuilderFieldType.BUTTONS -> if (!fieldValue.dynamic()) ButtonsEditor(builderState, rules)
        BuilderFieldType.ROWS -> if (!fieldValue.dynamic()) RowsEditor(builderState)
    }
}

internal fun commandDescription(action: String): Int? = when (action) {
    "remove" -> R.string.inline_removes_the_specified_key_fr_ecf1a0b6
    "clear" -> R.string.inline_clears_the_selected_type_lea_16e29374
    "republish" -> R.string.inline_republishes_saved_entries_an_bc97789e
    "batch" -> R.string.inline_saves_and_publishes_the_conf_739999be
    "open_app" -> R.string.inline_opens_tasker_island_integrat_75b91046
    "expand" -> R.string.command_expand
    else -> ACTION_HELP[action]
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
        val toneHint = when {
            field.key == "icon_tone" && (value.isBlank() || value == "accent") -> R.string.pill_icon_chip_hint
            field.options == TONES && value == "accent" -> R.string.tone_follows_essentials
            else -> null
        }
        toneHint?.let { hint ->
            Text(stringResource(hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (value.isNotEmpty() && value !in options) {
            if (field.key == "kind" && value in field.options) {
                Text(stringResource(R.string.unsupported_target, choiceLabel(field, value)), color = MaterialTheme.colorScheme.error)
            } else {
                OutlinedTextField(
                    value, onPick, label = { Text(stringResource(R.string.inline_tasker_variable_69a258e5)) },
                    supportingText = { Text(choiceVariableHint(field, options)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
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
private fun ButtonsEditor(builderState: BuilderState, rules: BuilderRules) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldTitle(stringResource(R.string.inline_buttons_up_to_4_05d1d25c), stringResource(R.string.inline_add_buttons_to_the_view_each_15ca830d)) {
            PluginIcon("button", Modifier.size(20.dp))
        }
        builderState.buttons.forEachIndexed { index, button ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(button.label, { builderState.buttons[index] = button.copy(label = it) }, label = { Text(context.getString(R.string.inline_button_label_e19d60a5)) },
                        supportingText = variableSupport("label", button.label), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.identifier, { builderState.buttons[index] = button.copy(identifier = it) }, label = { Text(context.getString(R.string.inline_identifier_id_6787905b)) },
                        supportingText = variableSupport("id", button.identifier), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(button.value, { builderState.buttons[index] = button.copy(value = it) }, label = { Text(context.getString(R.string.inline_value_value_optional_eb60c812)) },
                        supportingText = variableSupport("value", button.value), singleLine = true, modifier = Modifier.fillMaxWidth())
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
        FieldTitle(stringResource(R.string.inline_information_rows_4ab5aef4), stringResource(R.string.inline_label_and_value_rows_the_bui_0b06aaea)) {
            PluginIcon("items", Modifier.size(20.dp))
        }
        builderState.rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(row.label, { builderState.rows[index] = row.copy(label = it) }, label = { Text(context.getString(R.string.inline_label_39d86997)) },
                    supportingText = variableSupport("label", row.label), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(row.value, { builderState.rows[index] = row.copy(value = it) }, label = { Text(context.getString(R.string.inline_value_c0a60e09)) },
                    supportingText = variableSupport("value", row.value), singleLine = true, modifier = Modifier.weight(1f))
            }
            MoveControls(index, builderState.rows.size) { builderState.rows.add(it, builderState.rows.removeAt(index)) }
            TextButton(onClick = { builderState.rows.removeAt(index) }) { Text(context.getString(R.string.inline_remove_row_9ed817e8)) }
        }
        OutlinedButton(enabled = builderState.rows.size < BuilderJson.ROWS_LIMIT, onClick = { builderState.rows.add(BuilderRow()) }) { Text(context.getString(R.string.inline_add_row_8184648e)) }
    }
}
