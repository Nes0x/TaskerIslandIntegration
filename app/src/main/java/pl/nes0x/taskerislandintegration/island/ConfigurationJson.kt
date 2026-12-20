package pl.nes0x.taskerislandintegration

import android.content.Context
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.Strictness
import org.json.JSONArray
import org.json.JSONObject

internal object ConfigurationJson {
    const val ROWS_LIMIT = 64
    const val MAX_DOCUMENT_CHARS = 1_000_000
    private val wholeVariable = Regex("%[A-Za-z][A-Za-z0-9_]*%?")
    fun isVariable(value: String) = wholeVariable.matches(value.trim())
    private val gson = GsonBuilder().setStrictness(Strictness.STRICT).create()
    const val BATCH_LIMIT = 23
    const val CELL_LIMIT = 2
    const val PAGE_LIMIT = 8
    val lists = setOf("entries", "exp_pages", "compact_cells", "exp_buttons", "exp_rows")

    // Field arrays also come from legacy string extras. Keep Android's original array reader.
    fun array(text: String): JSONArray = JSONArray(text)

    fun objects(text: String): List<JSONObject> = array(text).let { array ->
        List(array.length(), array::getJSONObject)
    }

    fun objectList(entries: List<JSONObject>): String = if (entries.isEmpty()) "" else JSONArray(entries).toString()

    fun copy(data: JSONObject) = JSONObject(data, data.keys().asSequence().toList().toTypedArray())

    fun fields(data: JSONObject): IslandConfiguration = buildMap {
        data.keys().forEach { key -> put(key, if (data.isNull(key)) "" else data.get(key).toString()) }
    }

    // Storage must retain _exp and string values, including explicit clears and nested JSON text.
    fun stored(entries: List<IslandConfiguration>): String = JSONArray(entries.map { JSONObject(it) }).toString()
    fun restore(text: String) = objects(text).map(::fields)
    fun raw(fields: IslandConfiguration): String = JSONObject(fields).toString()

    fun rows(rows: List<BuilderRow>) = objectList(rows.map { row ->
        JSONObject(mapOf("label" to row.label, "value" to row.value))
    })

    fun buttons(buttons: List<SurfaceButton>) = objectList(buttons.map { button ->
        JSONObject(mapOf("label" to button.label, "id" to button.identifier, "actions" to button.actions, "value" to button.value))
    })

    /** Retain the source type of a list when editing individual nested fields. */
    fun update(data: JSONObject, field: String, value: String?) {
        when {
            value == null -> data.remove(field)
            data.optString(field) == value -> Unit
            data.opt(field) is JSONArray && value.isNotBlank() -> data.put(field, array(value))
            else -> data.put(field, value)
        }
    }

    /** Private envelopes are produced locally and may contain images beyond the import limit. */
    fun document(vararg fields: Pair<String, Any?>): String =
        JSONObject(fields.toMap().filterValues { it != null }).toString()

    fun readDocument(text: String) = JSONObject(text)

    fun withoutToken(text: String): String = parse(text).apply { remove("token") }.toString()

    fun parse(text: String): JSONObject {
        val source = text.trim().removePrefix("json:").trim()
        require(source.length <= MAX_DOCUMENT_CHARS)
        val root = requireNotNull(gson.fromJson(source, JsonObject::class.java))
        return JSONObject(root.toString())
    }

    fun encode(configuration: IslandConfiguration, original: JSONObject = JSONObject()): JSONObject {
        val result = JSONObject()
        configuration.forEach { (key, value) ->
            if (key == "token" || key == "_exp") return@forEach
            val previous = original.opt(key)
            when {
                key in lists && value.trimStart().startsWith("[") -> {
                    val array = runCatching { array(value) }.getOrNull()
                    if (array != null) {
                        if (key == "entries") for (index in 0 until array.length()) array.optJSONObject(index)?.remove("token")
                        result.put(key, array)
                    } else result.put(key, value)
                }
                previous != null && previous.toString() == value -> result.put(key, previous)
                else -> result.put(key, value)
            }
        }
        return result
    }
}

fun parseConfiguration(context: Context, text: String): IslandConfiguration {
    require(text.length <= IslandEntries.MAX_REQUEST_CHARS) { context.getString(R.string.inline_payload_too_large_for_ipc_19cbeff0) }
    return ConfigurationJson.fields(ConfigurationJson.parse(text))
}

internal fun parseConfiguration(jsonObject: JSONObject) = ConfigurationJson.fields(jsonObject)
