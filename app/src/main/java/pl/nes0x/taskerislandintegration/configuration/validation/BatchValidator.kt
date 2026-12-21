package pl.nes0x.taskerislandintegration.configuration.validation

import android.content.Context
import org.json.JSONArray
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.entryLimits
import pl.nes0x.taskerislandintegration.configuration.normalizeBriefTap
import pl.nes0x.taskerislandintegration.configuration.normalizedKind
import pl.nes0x.taskerislandintegration.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.configuration.stringValue

/** Validate all entries before applying any of them. A variable kind can only wait in a draft. */
internal class BatchValidator(value: String) {
    val normalized: JSONArray? by lazy(LazyThreadSafetyMode.NONE) {
        runCatching { normalizeBatch(value) }.getOrNull()
    }

    private fun normalizeBatch(value: String): JSONArray {
        val array = ConfigurationJson.array(value)
        require(array.length() in 1..ConfigurationJson.BATCH_LIMIT)
        for (index in 0 until array.length()) {
            val jsonObject = array.getJSONObject(index)
            val entry = parseConfiguration(jsonObject).toMutableMap()
            require(entry.stringValue("action").isBlank() && !entry.booleanValue("expand") && !entry.booleanValue("peek") && "token" !in entry)
            val kind = entry.normalizedKind()
            if (kind.dynamic()) continue
            require(kind in entryLimits)
            if (kind == "brief") entry.normalizeBriefTap()
            val rules = BuilderRules(kind, entry)
            require(entry.keys.all { it == "kind" || it in rules.fields })
            array.put(index, ConfigurationJson.encode(rules.payload(), jsonObject))
        }
        return array
    }

    fun isValid(context: Context, runtime: Boolean): Boolean {
        val array = normalized ?: return false
        for (index in 0 until array.length()) {
            val entry = parseConfiguration(array.getJSONObject(index))
            val kind = entry.normalizedKind()
            if (kind.dynamic()) {
                if (runtime) return false
                continue
            }
            if (BuilderRules(kind, entry).errors(context, runtime).isNotEmpty()) return false
        }
        return true
    }
}
