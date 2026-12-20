package pl.nes0x.taskerislandintegration

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.Strictness
import org.json.JSONArray
import org.json.JSONObject

internal object BuilderJson {
    const val ROWS_LIMIT = 64
    const val MAX_DOCUMENT_CHARS = 1_000_000
    private val wholeVariable = Regex("%[A-Za-z][A-Za-z0-9_]*%?")
    fun isVariable(value: String) = wholeVariable.matches(value.trim())
    private val gson = GsonBuilder().setStrictness(Strictness.STRICT).create()
    val lists = setOf("entries", "exp_pages", "compact_cells", "exp_buttons", "exp_rows")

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

    fun mode(context: android.content.Context, configuration: IslandConfiguration) =
        if (configuration.stringValue("action").isNotBlank()) "action" else IslandEntries.targetKind(context, configuration)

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
    fun cleanLists(
        configuration: MutableMap<String, String>, unknown: MutableList<String>, path: String, runtime: Boolean = false,
    ) {
        for (key in lists) {
            val value = configuration.stringValue(key).trim()
            if (value.isBlank() || isVariable(value)) continue
            val limit = when (key) {
                "exp_buttons" -> SurfaceButton.LIMIT
                "exp_rows" -> ROWS_LIMIT
                else -> null
            }
            if (limit != null && !value.startsWith("[")) {
                // Older profiles accepted extra shorthand rows. The renderer still caps them at 64.
                if (!runtime || key != "exp_rows") {
                    require(shorthandEntries(value).take(limit + 1).count() <= limit) { key }
                }
                continue
            }
            val array = JSONArray(value)
            if (limit != null) require(array.length() <= limit) { key }
            for (index in 0 until array.length()) {
                val entry = array.getJSONObject(index)
                val location = "$path$key[$index]."
                require(!entry.has("token")) { location + "token" }
                if (limit != null) require(entry.optString("label").isNotBlank()) { location + "label" }
                val allowed = if (key == "entries") {
                    require(path.isEmpty() && !entry.has("entries") && !entry.has("action")) { location }
                    val kind = parseConfiguration(entry).normalizedKind()
                    if (kind.dynamic()) continue
                    modeSchema(kind).fields.keys + "kind" + (if (kind == "brief") setOf("tap") else emptySet())
                } else members.getValue(key)
                (entry.keys().asSequence().toList() - allowed).forEach {
                    unknown += location + it
                    entry.remove(it)
                }
                if (key == "entries" || key == "exp_pages") {
                    val child = parseConfiguration(entry).toMutableMap()
                    cleanLists(child, unknown, location, runtime)
                    array.put(index, encode(child, entry))
                }
            }
            configuration[key] = array.toString()
        }
    }
}
