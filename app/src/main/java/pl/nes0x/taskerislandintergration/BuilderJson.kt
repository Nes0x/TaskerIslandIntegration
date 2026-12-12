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

    fun encode(spec: Spec, original: JSONObject = JSONObject()): JSONObject {
        val result = JSONObject()
        spec.forEach { (key, value) ->
            if (key == "token" || key == "_exp") return@forEach
            val previous = original.opt(key)
            when {
                key in lists && value.trimStart().startsWith("[") -> {
                    val array = runCatching { JSONArray(value) }.getOrNull()
                    if (array != null) {
                        if (key == "entries") for (i in 0 until array.length()) array.optJSONObject(i)?.remove("token")
                        result.put(key, array)
                    } else result.put(key, value)
                }
                previous != null && previous.toString() == value -> result.put(key, previous)
                else -> result.put(key, value)
            }
        }
        return result
    }

    fun mode(spec: Spec) = if (spec.s("action").isNotBlank()) "action" else IslandEntries.targetKind(spec)

    private val members = mapOf(
        "exp_buttons" to setOf("label", "id", "value", "actions"),
        "exp_rows" to setOf("label", "value"),
        "compact_cells" to setOf("key", "emoji", "icon_b64", "text", "tone", "solo_only"),
        "exp_pages" to pageFields,
    )

    fun checkLists(spec: Spec) {
        cleanLists(spec.toMutableMap(), mutableListOf(), "")
    }

    /** Work on a private copy so even a failed nested import leaves the draft untouched. */
    fun cleanLists(spec: MutableMap<String, String>, unknown: MutableList<String>, path: String) {
        for (key in lists) {
            val value = spec.s(key).trim()
            if (value.isBlank() || value.matches(Regex("%[A-Za-z][A-Za-z0-9_]*%?"))) continue
            if (key in setOf("exp_buttons","exp_rows") && !value.startsWith("[")) {
                require(key != "exp_buttons" || pairs(value,"label","id").size <= SurfaceButton.LIMIT) { key }
                require(key != "exp_rows" || pairs(value, "label", "value").size <= ROWS_LIMIT) { key }
                continue
            }
            val array = JSONArray(value)
            if (key == "exp_buttons") require(array.length() <= SurfaceButton.LIMIT) { key }
            if (key == "exp_rows") require(array.length() <= ROWS_LIMIT) { key }
            for (i in 0 until array.length()) {
                val entry = array.getJSONObject(i)
                val location = "$path$key[$i]."
                require(!entry.has("token")) { location + "token" }
                if (key in setOf("exp_buttons","exp_rows")) require(entry.optString("label").isNotBlank()) { location + "label" }
                val allowed = if (key == "entries") {
                    require(path.isEmpty() && !entry.has("entries") && !entry.has("action")) { location }
                    val kind = entry.optString("kind", "item")
                    if (kind.dynamic()) continue
                    BuilderRules(kind, emptyMap()).fields.keys + "kind" + (if (kind == "brief") setOf("tap") else emptySet())
                } else members.getValue(key)
                (entry.keys().asSequence().toList() - allowed).forEach {
                    unknown += location + it
                    entry.remove(it)
                }
                if (key == "entries" || key == "exp_pages") {
                    val child = jsonToSpec(entry).toMutableMap()
                    cleanLists(child, unknown, location)
                    array.put(i, encode(child, entry))
                }
            }
            spec[key] = array.toString()
        }
    }
}
