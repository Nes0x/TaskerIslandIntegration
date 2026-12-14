package pl.nes0x.taskerislandintergration

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun MoveControls(index: Int, size: Int, move: (Int) -> Unit) {
    if (size > 1) Row {
        TextButton(enabled = index > 0, onClick = { move(index - 1) }) { Text(localizedText("W górę", "Move up")) }
        TextButton(enabled = index + 1 < size, onClick = { move(index + 1) }) { Text(localizedText("W dół", "Move down")) }
    }
}

@Composable
internal fun ObjectListEditor(field: String, raw: String, change: (String) -> Unit) {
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
                        }, { Text(modeLabel(identifier)) })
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
                    "label" -> localizedText("Etykieta", "Label")
                    "value" -> localizedText("Wartość", "Value")
                    "key", "id" -> localizedText("Identyfikator", "Identifier")
                    "text" -> localizedText("Tekst", "Text")
                    "actions" -> localizedText("Akcje", "Actions")
                    else -> field?.label ?: key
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
            TextButton(onClick = { update { removeAt(index) } }) { Text(localizedText("Usuń", "Remove")) }
        }
    }
    OutlinedButton(enabled = items.size < limit, onClick = {
        update { add(if (field == "exp_buttons") JSONObject().put("actions", "callback") else JSONObject()) }
    }) {
        Text(when (field) {
            "compact_cells" -> localizedText("Dodaj komórkę", "Add cell")
            "entries" -> localizedText("Dodaj wpis", "Add entry")
            "exp_pages" -> localizedText("Dodaj stronę", "Add page")
            "exp_buttons" -> localizedText("Dodaj przycisk", "Add button")
            else -> localizedText("Dodaj wiersz", "Add row")
        })
    }
}
