package pl.nes0x.taskerislandintegration

import org.json.JSONArray
import org.json.JSONException

private val previewLists = setOf("compact_cells", "exp_pages", "exp_rows", "exp_buttons")
private val previewTextFields = setOf(
    "text", "text2", "title", "subtitle", "trailing_text", "line_start", "line_end",
    "exp_title", "exp_body", "exp_progress_label", "exp_input", "exp_input_button",
    "match_title", "label", "value",
)
private val previewVisibleFlags = setOf("checked", "compact_visible", "line_visible", "expanded", "page", "draws_content")

/** Samples are local to the review dialog. Nothing here resolves or executes a Tasker action. */
internal fun IslandConfiguration.withSampleValues(sampleText: String): IslandConfiguration =
    mapNotNull { (key, value) -> sampleField(key, value, sampleText)?.let { key to it } }.toMap()

private fun sampleField(key: String, value: String, sampleText: String, depth: Int = 0): String? {
    if (!value.dynamic()) return value
    return when {
        key in previewTextFields -> taskerVariable.replace(value) {
            if (it.value.equals("%BATT", ignoreCase = true)) "75" else sampleText
        }
        key in previewVisibleFlags -> "true"
        key == "exp_progress" -> "42"
        key == "shape" -> "wide"
        key.endsWith("emoji") -> "•"
        key in previewLists && depth < 3 -> {
            if (!value.trimStart().startsWith("[")) {
                if (key == "exp_rows" && !taskerVariable.matches(value.trim())) {
                    taskerVariable.replace(value) { sampleText }
                } else null
            } else try {
                val list = JSONArray(value)
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    val keys = item.keys().asSequence().toList()
                    for (name in keys) {
                        val original = item.opt(name)
                        val text = when (original) {
                            is String -> original
                            is JSONArray -> original.toString()
                            else -> continue
                        }
                        val sample = sampleField(name, text, sampleText, depth + 1)
                        when {
                            sample == null -> item.remove(name)
                            sample == text -> Unit
                            original is JSONArray -> item.put(name, JSONArray(sample))
                            else -> item.put(name, sample)
                        }
                    }
                }
                list.toString()
            } catch (_: JSONException) {
                null
            }
        }
        // Unknown inputs (including variable images and entire lists) use the normal preview defaults.
        else -> null
    }
}
