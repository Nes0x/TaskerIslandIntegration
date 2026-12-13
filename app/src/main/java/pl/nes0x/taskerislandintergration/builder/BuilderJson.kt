package pl.nes0x.taskerislandintergration

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.Strictness
import org.json.JSONArray
import org.json.JSONObject

internal object BuilderJson {
    const val ROWS_LIMIT = 64
    private val gson = GsonBuilder().setStrictness(Strictness.STRICT).create()
    val lists = setOf("entries", "exp_pages", "compact_cells", "exp_buttons", "exp_rows")

    fun parse(text: String): JSONObject {
        val source = text.trim().removePrefix("json:").trim()
        require(source.length <= 1_000_000)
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
                    val array = runCatching { JSONArray(value) }.getOrNull()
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

    fun mode(configuration: IslandConfiguration) = if (configuration.stringValue("action").isNotBlank()) "action" else IslandEntries.targetKind(configuration)

    private val members = mapOf(
        "exp_buttons" to setOf("label", "id", "value", "actions"),
        "exp_rows" to setOf("label", "value"),
        "compact_cells" to setOf("key", "emoji", "icon_b64", "text", "tone", "solo_only"),
        "exp_pages" to pageFields,
    )

    fun checkLists(configuration: IslandConfiguration) {
        cleanLists(configuration.toMutableMap(), mutableListOf(), "")
    }

    /** Work on a private copy so even a failed nested import leaves the draft untouched. */
    fun cleanLists(configuration: MutableMap<String, String>, unknown: MutableList<String>, path: String) {
        for (key in lists) {
            val value = configuration.stringValue(key).trim()
            if (value.isBlank() || value.matches(Regex("%[A-Za-z][A-Za-z0-9_]*%?"))) continue
            if (key in setOf("exp_buttons","exp_rows") && !value.startsWith("[")) {
                require(key != "exp_buttons" || pairs(value,"label","id").size <= SurfaceButton.LIMIT) { key }
                require(key != "exp_rows" || pairs(value, "label", "value").size <= ROWS_LIMIT) { key }
                continue
            }
            val array = JSONArray(value)
            if (key == "exp_buttons") require(array.length() <= SurfaceButton.LIMIT) { key }
            if (key == "exp_rows") require(array.length() <= ROWS_LIMIT) { key }
            for (index in 0 until array.length()) {
                val entry = array.getJSONObject(index)
                val location = "$path$key[$index]."
                require(!entry.has("token")) { location + "token" }
                if (key in setOf("exp_buttons","exp_rows")) require(entry.optString("label").isNotBlank()) { location + "label" }
                val allowed = if (key == "entries") {
                    require(path.isEmpty() && !entry.has("entries") && !entry.has("action")) { location }
                    val kind = entry.optString("kind", "item")
                    if (kind.dynamic()) continue
                    modeSchema(kind).fields.keys + "kind" + (if (kind == "brief") setOf("tap") else emptySet())
                } else members.getValue(key)
                (entry.keys().asSequence().toList() - allowed).forEach {
                    unknown += location + it
                    entry.remove(it)
                }
                if (key == "entries" || key == "exp_pages") {
                    val child = parseConfiguration(entry).toMutableMap()
                    cleanLists(child, unknown, location)
                    array.put(index, encode(child, entry))
                }
            }
            configuration[key] = array.toString()
        }
    }
}
