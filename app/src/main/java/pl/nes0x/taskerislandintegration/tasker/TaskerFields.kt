package pl.nes0x.taskerislandintegration.tasker

import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.dynamic

/** Tasker replaces bundle strings verbatim. Keep JSON punctuation outside substitution. */
internal object TaskerFields {
    const val VERSION = "ti_builder_version"
    private const val PREFIX = "ti_field_"

    fun write(bundle: Bundle, configuration: IslandConfiguration): Array<String> {
        bundle.putInt(VERSION, 1)
        val replacements = mutableListOf<String>()
        configuration.forEach { (key, value) ->
            bundle.putString(PREFIX + key, value)
            if (key == "token") return@forEach
            val structuredValue = parseStructuredValue(key, value)
            if (structuredValue == null) replacements += PREFIX + key
            else visit(structuredValue, "ti_part_$key") { path, leaf ->
                bundle.putString(path, leaf)
                replacements += path
                leaf
            }
        }
        return replacements.toTypedArray()
    }

    fun isVersioned(bundle: Bundle) = bundle.getInt(VERSION) == 1

    fun token(bundle: Bundle): String? = bundle.getString(PREFIX + "token")

    fun read(bundle: Bundle): IslandConfiguration = bundle.keySet().filter { it.startsWith(PREFIX) }.associate {
        val key = it.removePrefix(PREFIX)
        val value = bundle.getString(it).orEmpty()
        val structuredValue = if (isVersioned(bundle)) parseStructuredValue(key, value) else null
        var changed = false
        if (structuredValue != null) visit(structuredValue, "ti_part_$key") { path, leaf ->
            val replacement = bundle.getString(path) ?: leaf
            if (replacement != leaf) changed = true
            replacement
        }
        key to if (changed) structuredValue.toString() else value
    }

    private fun parseStructuredValue(key: String, value: String): Any? {
        if (!value.dynamic()) return null
        return runCatching {
            when (key) {
                "json" -> ConfigurationJson.parse(value)
                in ConfigurationJson.lists -> ConfigurationJson.array(value)
                else -> null
            }
        }.getOrNull()
    }

    private fun visit(node: Any, path: String, depth: Int = 0, replace: (String, String) -> String) {
        require(depth <= 32) { "Tasker JSON nesting limit exceeded" }
        fun child(value: Any, index: Int): Any {
            val name = "${path}_$index"
            if (value is String && value.dynamic()) return replace(name, value)
            visit(value, name, depth + 1, replace)
            return value
        }
        when (node) {
            is JSONObject -> node.keys().asSequence().toList().sorted().forEachIndexed { index, key ->
                node.put(key, child(node.get(key), index))
            }
            is JSONArray -> for (index in 0 until node.length()) node.put(index, child(node.get(index), index))
        }
    }
}
