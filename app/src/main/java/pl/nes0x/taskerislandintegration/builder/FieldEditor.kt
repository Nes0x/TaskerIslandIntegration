package pl.nes0x.taskerislandintegration.builder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.preview.BriefCardPreview
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.fieldValueOrAlias
import pl.nes0x.taskerislandintegration.configuration.normalizedChoice
import pl.nes0x.taskerislandintegration.configuration.validation.ACTION_HELP
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderField
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderFieldType
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.ui.FieldTitle
import pl.nes0x.taskerislandintegration.ui.HelpButton
import pl.nes0x.taskerislandintegration.ui.IslandInputShape
import pl.nes0x.taskerislandintegration.ui.appExpansionMotion

@Composable
internal fun ExpandablePanel(
    title: String,
    initiallyExpanded: Boolean = false,
    icon: String? = null,
    card: Boolean = false,
    showDivider: Boolean = !card,
    nested: Boolean = false,
    animateNestedExpansion: Boolean = false,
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
    // A nested panel inside an accordion inherits its resize; a focused page has no such parent.
    val expansion = if (nested && !animateNestedExpansion) Modifier else Modifier.appExpansionMotion()
    Column(Modifier.fillMaxWidth().then(panelModifier).then(expansion)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) context.getString(R.string.inline_collapse_46838b30) else context.getString(R.string.inline_expand_a5bc43ba)) { open = !open }
                .semantics { stateDescription = if (open) context.getString(R.string.inline_expanded_aeea3495) else context.getString(R.string.inline_collapsed_3f545724) }.heightIn(min = 58.dp).padding(horizontal = inset, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                val size = if (nested) 18.dp else 22.dp
                BuilderSectionIcon(icon, Modifier.size(size))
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
    val fieldValue = builderState.values.fieldValueOrAlias(builderState.mode, field.key)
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
    if (field.key == "exp_image_b64") {
        SymbolField(label, help, "", fieldValue, imageOnly = true) { _, image ->
            builderState.setVisibleField(field.key, image)
        }
        return
    }
    if (field.key in setOf("entries", "compact_cells", "exp_pages")) {
        FieldTitle(label, help, leadingIcon = leading)
        ObjectListEditor(field.key, fieldValue) { builderState.setField(field.key, it) }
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
            supportingText = variableSupport(field.key, fieldValue),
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
            shape = IslandInputShape,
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
                    Box(Modifier.testTag("builder_shape_preview")) { BriefCardPreview(configuration) }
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
