package pl.nes0x.taskerislandintegration.configuration

import org.json.JSONArray
import org.json.JSONException

// Base64 travels as text in Binder, with other fields and Tasker metadata.
internal const val MAX_EMBEDDED_IMAGE_CHARS = 180_000
internal const val MAX_TASKER_RESULT_BYTES = 512 * 1024
internal val embeddedImageFields = setOf("icon_b64", "line_icon_b64", "trailing_icon_b64", "exp_icon_b64", "exp_image_b64")
internal val imageContainers = setOf("entries", "compact_cells", "exp_pages")

internal fun String.exceedsEmbeddedImageLimit() = length > MAX_EMBEDDED_IMAGE_CHARS

internal data class CheckedImages(val configuration: IslandConfiguration, val omitted: Boolean)

/** Only recognized image slots are changed. An empty value also clears the old image on merge. */
internal fun checkEmbeddedImages(configuration: IslandConfiguration, depth: Int = 0): CheckedImages {
    if (depth > 3 || configuration.values.none { it.exceedsEmbeddedImageLimit() }) return CheckedImages(configuration, false)
    var omitted = false
    val checked = configuration.mapValues { (key, value) ->
        when {
            key in embeddedImageFields && value.exceedsEmbeddedImageLimit() -> {
                omitted = true
                ""
            }
            key in imageContainers && value.trimStart().startsWith("[") -> {
                val list = try { ConfigurationJson.array(value) } catch (_: JSONException) { null }
                // Do not change validation or spend time traversing invalid, unbounded lists.
                if (list == null || list.length() !in 1..ConfigurationJson.listLimit(key)) return@mapValues value
                var changed = false
                val kept = JSONArray()
                for (index in 0 until list.length()) {
                    val entry = list.optJSONObject(index)
                    if (entry == null) {
                        kept.put(list.get(index))
                        continue
                    }
                    val next = checkEmbeddedImages(parseConfiguration(entry), depth + 1)
                    if (next.omitted) {
                        changed = true
                        next.configuration.forEach { (field, fieldValue) ->
                            ConfigurationJson.update(entry, field, fieldValue)
                        }
                        if (key == "compact_cells" && listOf("icon_b64", "emoji", "text").all {
                                entry.optString(it).isBlank()
                            }) continue
                    }
                    kept.put(entry)
                }
                if (changed) {
                    omitted = true
                    if (kept.length() == 0) "" else kept.toString()
                } else value
            }
            else -> value
        }
    }
    return CheckedImages(if (omitted) checked else configuration, omitted)
}
