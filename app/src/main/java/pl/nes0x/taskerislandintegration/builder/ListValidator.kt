package pl.nes0x.taskerislandintegration

internal fun configurationMode(context: android.content.Context, configuration: IslandConfiguration) =
        if (configuration.stringValue("action").isNotBlank()) "action" else IslandEntries.targetKind(context, configuration)

/** Validate nested shapes independently of serialization and field visibility. */
internal object ListValidator {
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
        for (key in ConfigurationJson.lists) {
            val value = configuration.stringValue(key).trim()
            if (value.isBlank() || ConfigurationJson.isVariable(value)) continue
            val limit = when (key) {
                "exp_buttons" -> SurfaceButton.LIMIT
                "exp_rows" -> ConfigurationJson.ROWS_LIMIT
                else -> null
            }
            if (limit != null && !value.startsWith("[")) {
                // Older profiles accepted extra shorthand rows. The renderer still caps them at 64.
                if (!runtime || key != "exp_rows") {
                    require(shorthandEntries(value).take(limit + 1).count() <= limit) { key }
                }
                continue
            }
            val array = ConfigurationJson.array(value)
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
                    array.put(index, ConfigurationJson.encode(child, entry))
                }
            }
            configuration[key] = array.toString()
        }
    }
}
