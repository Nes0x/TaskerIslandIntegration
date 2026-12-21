package pl.nes0x.taskerislandintegration.configuration.validation

import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.normalizedKind
import pl.nes0x.taskerislandintegration.configuration.pageFields
import pl.nes0x.taskerislandintegration.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.configuration.shorthandEntries
import pl.nes0x.taskerislandintegration.configuration.stringValue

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
            val limit = ConfigurationJson.listLimit(key)
            val labelled = key == "exp_buttons" || key == "exp_rows"
            if (labelled && !value.startsWith("[")) {
                // Older profiles accepted extra shorthand rows. The renderer still caps them at 64.
                if (!runtime || key != "exp_rows") {
                    require(shorthandEntries(value).take(limit + 1).count() <= limit) { key }
                }
                continue
            }
            val array = ConfigurationJson.array(value)
            require(array.length() <= limit) { key }
            for (index in 0 until array.length()) {
                val entry = array.getJSONObject(index)
                val location = "$path$key[$index]."
                require(!entry.has("token")) { location + "token" }
                if (labelled) require(entry.optString("label").isNotBlank()) { location + "label" }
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
