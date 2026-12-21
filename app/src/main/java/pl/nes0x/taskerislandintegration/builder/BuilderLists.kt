package pl.nes0x.taskerislandintegration.builder

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.builderLegacyAlias
import pl.nes0x.taskerislandintegration.configuration.fieldValueOrAlias
import pl.nes0x.taskerislandintegration.configuration.normalizedKind
import pl.nes0x.taskerislandintegration.configuration.pageFields
import pl.nes0x.taskerislandintegration.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderFieldType
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.configuration.validation.modeLabelResource
import pl.nes0x.taskerislandintegration.configuration.validation.modeSchema
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.ui.FieldTitle
import pl.nes0x.taskerislandintegration.ui.HelpButton
import pl.nes0x.taskerislandintegration.ui.IslandInputShape

@Composable
internal fun MoveControls(index: Int, size: Int, move: (Int) -> Unit) {
    val context = LocalContext.current
    if (size > 1) FlowRow {
        TextButton(enabled = index > 0, onClick = { move(index - 1) }) { Text(context.getString(R.string.inline_move_up_7b00ca39)) }
        TextButton(enabled = index + 1 < size, onClick = { move(index + 1) }) { Text(context.getString(R.string.inline_move_down_42344c33)) }
    }
}

@Composable
internal fun ListTextEditor(
    key: String, value: String, variableTitle: String? = null, onChange: (String) -> Unit,
) {
    val title = variableTitle ?: stringResource(R.string.edit_list_text)
    ExpandablePanel(title, initiallyExpanded = value.startsWith("%"), showDivider = variableTitle != null) {
        OutlinedTextField(
            value, onChange,
            label = { Text(stringResource(if (variableTitle != null) R.string.inline_tasker_variable_69a258e5 else R.string.json_or_variable)) },
            supportingText = { Text(stringResource(R.string.variable_list_hint, "%$key", listVariableExample(key))) },
            maxLines = 6, modifier = Modifier.fillMaxWidth(),
            shape = IslandInputShape,
        )
    }
}

@Composable
internal fun ObjectListEditor(field: String, raw: String, parent: BuilderRules? = null, change: (String) -> Unit) {
    val context = LocalContext.current
    val items = remember(raw) {
        runCatching {
            ConfigurationJson.objects(raw.ifBlank { "[]" })
        }.getOrNull()
    } ?: return
    val limit = ConfigurationJson.listLimit(field)
    fun update(block: MutableList<JSONObject>.() -> Unit) {
        val list = items.toMutableList().apply(block)
        change(ConfigurationJson.objectList(list))
    }
    items.forEachIndexed { index, jsonObject ->
        val entry = remember(raw, index) { parseConfiguration(jsonObject) }
        val kind = entry.normalizedKind()
        ExpandablePanel("#${index + 1} · " + jsonObject.optString("key", jsonObject.optString("exp_title", jsonObject.optString("text")))) {
            if (field == "entries") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IslandEntries.kinds.forEach { identifier ->
                        FilterChip(kind == identifier, {
                            if (identifier != kind) update {
                                val common = entry.filterKeys { it in modeSchema(identifier).fields }
                                this[index] = ConfigurationJson.encode(common, jsonObject).put("kind", identifier)
                            }
                        }, { Text(modeLabelResource(identifier)?.let(context::getString) ?: identifier) })
                    }
                }
            }
            val rules = remember(entry, kind) { BuilderRules(kind, entry) }
            val keys = when (field) {
                "compact_cells" -> listOf("key", "text", "emoji", "tone", "solo_only")
                "exp_pages" -> pageFields.filterNot { it == "exp_icon_b64" }
                "exp_buttons" -> listOf("label", "id", "value", "actions")
                "exp_rows" -> listOf("label", "value")
                else -> rules.fields.keys.filter { rules.visibleInForm(it) && it !in setOf("token","peek","peek_ms","expand","entries") }
            }
            @Composable fun EntryField(key: String) {
                val value = if (field == "entries") entry.fieldValueOrAlias(kind, key) else jsonObject.optString(key)
                fun updateField(text: String) = update {
                    this[index] = ConfigurationJson.copy(jsonObject).apply {
                        ConfigurationJson.update(this, key, text.takeIf { it.isNotEmpty() })
                        if (field == "entries") builderLegacyAlias(kind, key)?.let { remove(it) }
                    }
                }
                val definition = rules.fields[key]
                val help = definition?.help?.takeIf { it != 0 }?.let(context::getString).orEmpty()
                val label = when (key) {
                    "label" -> context.getString(R.string.inline_label_39d86997)
                    "value" -> context.getString(R.string.inline_value_c0a60e09)
                    "key" -> stringResource(if (field == "compact_cells") R.string.cell_id else R.string.plugin_key)
                    "id" -> stringResource(R.string.inline_identifier_id_6787905b)
                    "text" -> context.getString(R.string.inline_text_3f7b586c)
                    "actions" -> context.getString(R.string.inline_actions_7c98da5b)
                    else -> definition?.label?.let(context::getString) ?: key
                }
                when {
                    key in symbolFields -> {
                        val imageKey = symbolFields[key]
                        SymbolField(label, help, value, imageKey?.let { jsonObject.optString(it) }) { emoji, image ->
                            update {
                                this[index] = ConfigurationJson.copy(jsonObject).apply {
                                    if (emoji.isEmpty()) remove(key) else put(key, emoji)
                                    if (imageKey != null) {
                                        if (image.isEmpty()) remove(imageKey) else put(imageKey, image)
                                    }
                                }
                            }
                        }
                    }
                    key == "exp_image_b64" -> SymbolField(label, help, "", value, imageOnly = true) { _, image ->
                        updateField(image)
                    }
                    key in ConfigurationJson.lists -> {
                        FieldTitle(label, help)
                        ObjectListEditor(key, value, rules, ::updateField)
                        ListTextEditor(key, value, onChange = ::updateField)
                    }
                    key == "actions" || definition?.type == BuilderFieldType.GESTURE -> {
                        FieldTitle(label, help)
                        ActionEditor(value, (parent ?: rules).actions(key), ::updateField)
                    }
                    definition?.type == BuilderFieldType.BOOL -> BooleanField(definition, value, rules, onPick = ::updateField)
                    definition?.type == BuilderFieldType.CHOICE ->
                        ChipsField(definition, value, listOf("") + definition.options, { choiceLabel(definition, it) }, onPick = ::updateField)
                    else -> OutlinedTextField(value, ::updateField, label = { Text(label) },
                        supportingText = variableSupport(key, value),
                        trailingIcon = if (help.isNotEmpty()) { { HelpButton(label, help) } } else null,
                        modifier = Modifier.fillMaxWidth(), shape = IslandInputShape)
                }
            }
            if (field == "entries") {
                rules.schema.groups.forEach { group ->
                    val visible = group.fields.filter { it.key in keys }
                    if (visible.isNotEmpty()) key(kind, group.title) {
                        ExpandablePanel(stringResource(group.title), initiallyExpanded = group.startOpen, icon = groupIcon(group)) {
                            visible.forEach { key(it.key) { EntryField(it.key) } }
                        }
                    }
                }
            } else {
                keys.forEach { key(it) { EntryField(it) } }
            }
            MoveControls(index, items.size) { target -> update { add(target, removeAt(index)) } }
            TextButton(onClick = { update { removeAt(index) } }) { Text(context.getString(R.string.inline_remove_1eefacec)) }
        }
    }
    OutlinedButton(enabled = items.size < limit, onClick = {
        update { add(if (field == "exp_buttons") JSONObject().put("actions", "callback") else JSONObject()) }
    }) {
        Text(when (field) {
            "compact_cells" -> context.getString(R.string.inline_add_cell_b5128f5f)
            "entries" -> context.getString(R.string.inline_add_entry_34ffd82b)
            "exp_pages" -> context.getString(R.string.inline_add_page_7e5fe9d0)
            "exp_buttons" -> context.getString(R.string.inline_add_button_b49ead73)
            else -> context.getString(R.string.inline_add_row_2a03a950)
        })
    }
}
