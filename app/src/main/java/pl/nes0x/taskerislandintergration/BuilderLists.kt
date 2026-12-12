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
        TextButton(enabled = index > 0, onClick = { move(index - 1) }) { Text(tr("W górę", "Move up")) }
        TextButton(enabled = index + 1 < size, onClick = { move(index + 1) }) { Text(tr("W dół", "Move down")) }
    }
}

@Composable
internal fun ObjectListEditor(field: String, raw: String, change: (String) -> Unit) {
    val items = remember(raw) {
        runCatching {
            val a = JSONArray(raw.ifBlank { "[]" })
            List(a.length()) { a.getJSONObject(it) }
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
    items.forEachIndexed { index, obj ->
        val kind = obj.optString("kind", "item")
        ExpandablePanel("#${index + 1} · " + obj.optString("key", obj.optString("exp_title", obj.optString("text")))) {
            if (field == "entries") {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    IslandEntries.kinds.forEach { id ->
                        FilterChip(kind == id, {
                            if (id != kind) update {
                                val current = jsonToSpec(obj)
                                val common = current.filterKeys { it in BuilderRules(id, current).fields }
                                this[index] = BuilderJson.encode(common, obj).put("kind", id)
                            }
                        }, { Text(modeLabel(id)) })
                    }
                }
            }
            val rules = BuilderRules(kind, jsonToSpec(obj))
            val keys = when (field) {
                "compact_cells" -> listOf("key", "text", "emoji", "icon_b64", "tone", "solo_only")
                "exp_pages" -> pageFields.toList()
                "exp_buttons" -> listOf("label", "id", "value", "actions")
                "exp_rows" -> listOf("label", "value")
                else -> rules.fields.keys.filter { rules.active(it) && it !in setOf("token","peek","peek_ms","expand","entries") }
            }
            keys.forEach { key ->
                val value = obj.optString(key)
                fun set(text: String) = update {
                    this[index] = JSONObject(obj.toString()).apply {
                        if (text.isEmpty()) remove(key) else put(key, text)
                    }
                }
                val f = rules.fields[key]
                val label = when (key) {
                    "label" -> tr("Etykieta", "Label")
                    "value" -> tr("Wartość", "Value")
                    "key", "id" -> tr("Identyfikator", "Identifier")
                    "text" -> tr("Tekst", "Text")
                    else -> f?.label ?: key
                }
                when {
                    key in BuilderJson.lists -> {
                        ObjectListEditor(key, value, ::set)
                        ExpandablePanel("$label · JSON / %") {
                            OutlinedTextField(value, ::set, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    key == "actions" || f?.type == BuilderFieldType.GESTURE -> {
                        Text(label)
                        ActionEditor(value, rules.actions(key), ::set)
                    }
                    f != null && f.type in setOf(BuilderFieldType.BOOL, BuilderFieldType.CHOICE) -> {
                        val options = if (f.type == BuilderFieldType.BOOL) listOf("true","false") else f.options
                        ChipsField(f, value, listOf("") + options, { it.ifBlank { tr("domyślnie", "default") } }, ::set)
                    }
                    else -> OutlinedTextField(value, ::set, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
                }
            }
            MoveControls(index, items.size) { target -> update { add(target, removeAt(index)) } }
            TextButton(onClick = { update { removeAt(index) } }) { Text(tr("Usuń", "Remove")) }
        }
    }
    OutlinedButton(enabled = items.size < limit, onClick = {
        update { add(if (field == "exp_buttons") JSONObject().put("actions", "callback") else JSONObject()) }
    }) {
        Text(when (field) {
            "compact_cells" -> tr("Dodaj komórkę", "Add cell")
            "entries" -> tr("Dodaj wpis", "Add entry")
            "exp_pages" -> tr("Dodaj stronę", "Add page")
            "exp_buttons" -> tr("Dodaj przycisk", "Add button")
            else -> tr("Dodaj wiersz", "Add row")
        })
    }
}
