package pl.nes0x.taskerislandintergration

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun MoveControls(index: Int, size: Int, move: (Int) -> Unit) {
    val context = LocalContext.current
    if (size > 1) Row {
        TextButton(enabled = index > 0, onClick = { move(index - 1) }) { Text(context.getString(R.string.inline_move_up_7b00ca39)) }
        TextButton(enabled = index + 1 < size, onClick = { move(index + 1) }) { Text(context.getString(R.string.inline_move_down_42344c33)) }
    }
}

@Composable
internal fun ObjectListEditor(field: String, raw: String, change: (String) -> Unit) {
    val context = LocalContext.current
    val items = remember(raw) {
        runCatching {
            val entriesArray = JSONArray(raw.ifBlank { "[]" })
            List(entriesArray.length()) { entriesArray.getJSONObject(it) }
        }.getOrNull()
    } ?: return
    val limit = when (field) {
        "compact_cells" -> 2
        "entries" -> 23
        "exp_buttons" -> SurfaceButton.LIMIT
        "exp_pages" -> 8
        else -> Int.MAX_VALUE
    }
    fun update(block: MutableList<JSONObject>.() -> Unit) {
        val list = items.toMutableList().apply(block)
        change(if (list.isEmpty()) "" else JSONArray(list).toString())
    }
    items.forEachIndexed { index, jsonObject ->
        val kind = jsonObject.optString("kind", "item")
        ExpandablePanel("#${index + 1} · " + jsonObject.optString("key", jsonObject.optString("exp_title", jsonObject.optString("text")))) {
            if (field == "entries") {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    IslandEntries.kinds.forEach { identifier ->
                        FilterChip(kind == identifier, {
                            if (identifier != kind) update {
                                val current = parseConfiguration(jsonObject)
                                val common = current.filterKeys { it in modeSchema(identifier).fields }
                                this[index] = BuilderJson.encode(common, jsonObject).put("kind", identifier)
                            }
                        }, { Text(modeLabelResource(identifier)?.let(context::getString) ?: identifier) })
                    }
                }
            }
            val rules = BuilderRules(kind, parseConfiguration(jsonObject))
            val keys = when (field) {
                "compact_cells" -> listOf("key", "text", "emoji", "icon_b64", "tone", "solo_only")
                "exp_pages" -> pageFields.toList()
                "exp_buttons" -> listOf("label", "id", "value", "actions")
                "exp_rows" -> listOf("label", "value")
                else -> rules.fields.keys.filter { rules.active(it) && it !in setOf("token","peek","peek_ms","expand","entries") }
            }
            keys.forEach { key ->
                val value = jsonObject.optString(key)
                fun updateField(text: String) = update {
                    this[index] = JSONObject(jsonObject.toString()).apply {
                        if (text.isEmpty()) remove(key) else put(key, text)
                    }
                }
                val field = rules.fields[key]
                val label = when (key) {
                    "label" -> context.getString(R.string.inline_label_39d86997)
                    "value" -> context.getString(R.string.inline_value_c0a60e09)
                    "key", "id" -> context.getString(R.string.inline_identifier_94d2ff5f)
                    "text" -> context.getString(R.string.inline_text_3f7b586c)
                    "actions" -> context.getString(R.string.inline_actions_7c98da5b)
                    else -> field?.label?.let(context::getString) ?: key
                }
                when {
                    key in BuilderJson.lists -> {
                        ObjectListEditor(key, value, ::updateField)
                        ExpandablePanel("$label · JSON / %") {
                            OutlinedTextField(value, ::updateField, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    key == "actions" || field?.type == BuilderFieldType.GESTURE -> {
                        Text(label)
                        ActionEditor(value, rules.actions(key), ::updateField)
                    }
                    field != null && field.type in setOf(BuilderFieldType.BOOL, BuilderFieldType.CHOICE) -> {
                        val options = if (field.type == BuilderFieldType.BOOL) listOf("true","false") else field.options
                        ChipsField(field, value, listOf("") + options, { choiceLabel(field, it) }, ::updateField)
                    }
                    else -> OutlinedTextField(value, ::updateField, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
                }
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
