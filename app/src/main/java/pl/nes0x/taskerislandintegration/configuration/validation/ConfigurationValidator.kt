package pl.nes0x.taskerislandintegration.configuration.validation

import android.content.Context
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.ATTACHMENT_HEIGHT_DP
import pl.nes0x.taskerislandintegration.configuration.BEAT_MS
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.Gestures
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.MAX_REQUEST_CHARS
import pl.nes0x.taskerislandintegration.configuration.PANEL_HEIGHT_DP
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.flagValue
import pl.nes0x.taskerislandintegration.configuration.normalizedKind
import pl.nes0x.taskerislandintegration.configuration.parseColorValue
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.targetKey

/** Validation runs again after Tasker substitutes variables, including nested array fields. */
internal class ConfigurationValidator(
    private val rules: BuilderRules,
    private val context: Context,
    private val runtime: Boolean,
) {
    private val configuration = rules.payload()
    private val mode = rules.mode

    private fun validActions(value: String, cardTap: Boolean = false): Boolean =
        Gestures.tokens(value, allowOpen = true).all { token ->
            when {
                token.dynamic() -> !runtime
                token == "default" -> !cardTap
                token.startsWith("expand:") -> token.substringAfter(':').isNotBlank()
                else -> token in ACTION_HELP
            }
        }

    private fun validInteger(key: String, value: String): Boolean {
        if (key == "expire_s") return value.trim().toLongOrNull()?.let { it >= 0 } == true
        val number = value.trim().toIntOrNull() ?: return false
        return when (key) {
            "expanded_timeout_s" -> number in 0..86400
            "exp_progress" -> number in 0..100
            "peek_ms" -> number == 0 || number in 1000..8000
            "page_height", "exp_height" -> if (mode == "attach") number in ATTACHMENT_HEIGHT_DP else number in PANEL_HEIGHT_DP
            else -> true
        }
    }

    fun errors(): List<String> = buildList {
        val action = configuration.stringValue("action")
        fun invalid(fieldName: String) { add(context.getString(R.string.inline_check_field_1_s_7c59a4e9, fieldName)) }
        if (mode == "action" && action.isBlank()) invalid("action")
        if (configuration["action"] == "batch" && configuration.stringValue("entries").isBlank()) invalid("entries")
        if (action in setOf("collapse", "dismiss", "keep_alive") && configuration.normalizedKind() in setOf("option", "attach")) {
            invalid("kind")
        }
        rules.overlongFields(runtime).forEach(::invalid)
        if (mode != "action" && (runtime || !configuration.stringValue("key").dynamic())) {
            runCatching { validateKey(context, mode, targetKey(configuration)) }.onFailure { add(it.message.orEmpty()) }
        }
        for ((name, value) in configuration) {
            val field = rules.fields[name] ?: continue
            if (skip(field, value)) continue
            if (field.type == BuilderFieldType.BUTTONS && !ConfigurationJson.isVariable(value)) {
                rules.buttons.forEachIndexed { index, button ->
                    if (!validActions(button.actions)) add(context.getString(R.string.invalid_button_action, index + 1))
                }
            } else if (!valid(field, value)) invalid(name)
        }
        if (configuration.keys.any { it in ConfigurationJson.lists }) {
            val unknown = mutableListOf<String>()
            runCatching { ListValidator.cleanLists(configuration.toMutableMap(), unknown, "", runtime) }
                .onFailure { add(context.getString(R.string.inline_check_lists_1d93df50) + " · " + it.message.orEmpty().take(100)) }
            if (unknown.isNotEmpty()) add(context.getString(R.string.inline_unsupported_fields_8f387403) + " · " + unknown.joinToString())
        }
        if (ConfigurationJson.raw(configuration).length > MAX_REQUEST_CHARS) add(context.getString(R.string.inline_payload_too_large_for_ipc_561879e4))
    }

    private fun skip(field: BuilderField, value: String): Boolean {
        if (field.key == "kind" && configuration["action"] == "clear" && value.isBlank()) return true
        return value.isEmpty() && (configuration.booleanValue("merge") || field.type != BuilderFieldType.CHOICE)
    }

    private fun valid(field: BuilderField, value: String): Boolean {
        val key = field.key
        if (key in ConfigurationJson.lists) {
            if (ConfigurationJson.isVariable(value)) return !runtime
            return when (key) {
                "compact_cells" -> rules.cells?.all(::validCell) == true
                "exp_pages" -> rules.pages?.all(::validPage) == true
                "entries" -> rules.batch.isValid(context, runtime)
                else -> true // ListValidator checks row labels and list sizes.
            }
        }
        if (field.type == BuilderFieldType.GESTURE) return validActions(value, cardTap = key == "card_tap")
        if (value.dynamic()) return !runtime || field.type == BuilderFieldType.TEXT || field.type == BuilderFieldType.MULTI
        return when (field.type) {
            BuilderFieldType.INT -> validInteger(key, value)
            BuilderFieldType.DECIMAL -> value.toFloatOrNull()?.let { it.isFinite() && (key != "beat_ms" || it in BEAT_MS) } == true
            BuilderFieldType.BOOL -> value.flagValue() != null
            BuilderFieldType.CHOICE -> value.lowercase() in field.options
            BuilderFieldType.COLOR -> (key == "exp_bg" && value.equals("host", true)) || parseColorValue(value) != null
            else -> true
        }
    }

    private fun validCell(cell: IslandConfiguration): Boolean {
        val tone = cell.stringValue("tone")
        val solo = cell.stringValue("solo_only")
        return (tone.isBlank() || tone.lowercase() in TONES || (!runtime && tone.dynamic())) &&
            (solo.isBlank() || solo.flagValue() != null || (!runtime && solo.dynamic()))
    }

    private fun validPage(page: IslandConfiguration): Boolean {
        val progress = page["exp_progress"] ?: return true
        return (!runtime && progress.dynamic()) || validInteger("exp_progress", progress)
    }
}
