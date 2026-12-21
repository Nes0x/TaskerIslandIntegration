package pl.nes0x.taskerislandintegration.builder

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.embeddedImageFields
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderField

/** Use the options visible for this command. Blank means omission, not a Tasker value. */
@Composable
internal fun choiceVariableHint(field: BuilderField, options: List<String>): String {
    val name = if (field.key == "shape") stringResource(R.string.variable_shape_name) else "%${field.key}"
    val values = options.filter(String::isNotBlank).map { token ->
        val label = choiceLabel(field, token)
        if (label == token) token else "$token ($label)"
    }
    return stringResource(R.string.variable_choices, name, values.joinToString(", "))
}

internal fun listVariableExample(key: String) = when (key) {
    "entries" -> """[{"kind":"brief","key":"plan","title":"Plan"}]"""
    "compact_cells" -> """[{"key":"temp","text":"21 °C"}]"""
    "exp_pages" -> """[{"exp_title":"Plan"}]"""
    "exp_rows" -> """[{"label":"A","value":"1"}]"""
    "exp_buttons" -> """[{"label":"OK","id":"ok","actions":"callback"}]"""
    else -> error("Unknown list field: $key")
}

@Composable
internal fun variableSupport(key: String, value: String): (@Composable () -> Unit)? {
    if (value != "%" && !value.dynamic()) return null
    val hint = when (key) {
        "key", "id" -> R.string.variable_id_hint
        "exp_progress" -> R.string.variable_progress_hint
        "peek_ms" -> R.string.variable_peek_hint
        "beat_ms", "beat_offset_ms" -> R.string.variable_decimal_hint
        "priority", "priority_override" -> R.string.variable_priority_hint
        "page_height", "exp_height" -> R.string.variable_height_hint
        "expire_s", "expanded_timeout_s" -> R.string.variable_seconds_hint
        "exp_bg", "exp_text_color", "accent" -> R.string.color_tasker_variable_hint
        in embeddedImageFields -> R.string.image_size_variable_help
        else -> R.string.variable_text_hint
    }
    return { Text(stringResource(hint)) }
}
