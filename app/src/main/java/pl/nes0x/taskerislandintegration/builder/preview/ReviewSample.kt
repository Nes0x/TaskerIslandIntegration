package pl.nes0x.taskerislandintegration.builder.preview

import org.json.JSONArray
import org.json.JSONException
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.ConfigurationJson
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.islandkit.cards.configuration.taskerVariable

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
                if (key == "exp_rows" && !ConfigurationJson.isVariable(value)) {
                    taskerVariable.replace(value) { sampleText }
                } else null
            } else try {
                val list = ConfigurationJson.array(value)
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    val keys = item.keys().asSequence().toList()
                    for (name in keys) {
                        val original = item.opt(name)
                        if (original !is String && original !is JSONArray) continue
                        val text = original.toString()
                        ConfigurationJson.update(item, name, sampleField(name, text, sampleText, depth + 1))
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

private val literalTextFields = setOf(
    "text", "text2", "title", "subtitle", "trailing_text", "line_start", "line_end",
    "exp_title", "exp_body", "exp_progress_label", "exp_input", "exp_input_button",
    "emoji", "line_emoji", "trailing_emoji", "exp_emoji",
)
private val literalListFields = mapOf(
    "compact_cells" to setOf("text", "emoji"),
    "exp_pages" to setOf("exp_title", "exp_body", "exp_progress_label", "exp_emoji"),
    "exp_rows" to setOf("label", "value"),
    "exp_buttons" to setOf("label"),
)

/** Allow unresolved display text, never an unresolved target, action or typed value. */
internal fun IslandConfiguration.canSendLiteralPreview(): Boolean =
    stringValue(CardCommand.FIELD).isBlank() && entries.all { (key, value) ->
        !value.dynamic() || key in literalTextFields ||
            literalListFields[key]?.let { allowed ->
                runCatching {
                    val array = ConfigurationJson.array(value)
                    (0 until array.length()).all { index ->
                        val entry = array.getJSONObject(index)
                        entry.keys().asSequence().all { name -> !entry.optString(name).dynamic() || name in allowed }
                    }
                }.getOrDefault(false)
            } == true
    }
