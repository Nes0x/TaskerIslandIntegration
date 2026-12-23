package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.island.sdk.IslandCardShape
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.validation.BuilderField
import pl.nes0x.islandkit.cards.configuration.validation.BuilderFieldType
import pl.nes0x.islandkit.cards.configuration.validation.BuilderGroup
import pl.nes0x.islandkit.cards.configuration.validation.TONES
import pl.nes0x.islandkit.cards.configuration.validation.actionLabelResource
import pl.nes0x.islandkit.cards.configuration.validation.modeLabelResource
import pl.nes0x.taskerislandintegration.design.BuilderIcon
import pl.nes0x.taskerislandintegration.design.DesignIcon

@Composable
internal fun modeDescription(mode: String): String = when (mode) {
    "item" -> stringResource(R.string.builder_mode_item_description)
    "brief" -> stringResource(R.string.builder_mode_brief_description)
    "attach" -> stringResource(R.string.builder_mode_attach_description)
    "option" -> stringResource(R.string.builder_mode_option_description)
    "action" -> stringResource(R.string.builder_mode_action_description)
    else -> ""
}

// Display text only. Never substitute these labels for the underlying protocol values.
@Composable
internal fun actionLabel(value: String): String =
    actionLabelResource(value)?.let { stringResource(it) } ?: value

@Composable
internal fun choiceLabel(field: BuilderField, value: String): String = when {
    value.isEmpty() -> stringResource(R.string.builder_choice_default)
    field.type == BuilderFieldType.BOOL -> when (value) {
        "true" -> stringResource(R.string.builder_choice_yes)
        "false" -> stringResource(R.string.builder_choice_no)
        else -> value
    }
    field.key == "shape" -> when (value.lowercase()) {
        IslandCardShape.WIDE -> stringResource(R.string.builder_shape_wide)
        IslandCardShape.SQUARE -> stringResource(R.string.builder_shape_square)
        else -> value
    }
    field.key == "action" -> actionLabel(value)
    field.key == "kind" -> modeLabelResource(value)?.let { stringResource(it) } ?: value
    field.options == TONES -> when (value) {
        "accent" -> stringResource(R.string.builder_choice_accent)
        "alert" -> stringResource(R.string.builder_choice_warning)
        "none" -> stringResource(R.string.builder_choice_original_colors)
        else -> value
    }
    field.key == "placement" -> when (value) {
        "dynamic" -> stringResource(R.string.builder_choice_dynamic)
        "pinned" -> stringResource(R.string.builder_choice_pinned)
        else -> value
    }
    else -> value
}

@Composable
internal fun actionSummary(actions: String) = actionSummary(LocalContext.current, actions)

internal fun actionSummary(context: Context, actions: String): String =
    actions.split("+", ",").joinToString(" → ") { raw ->
        val value = raw.trim()
        val name = value.substringBefore(":")
        val label = actionLabelResource(name)?.let(context::getString) ?: name
        if (":" in value) "$label · ${value.substringAfter(':')}" else label
    }

@Composable
internal fun configurationSummary(mode: String, configuration: IslandConfiguration): String {
    val action = configuration.stringValue("action")
    val kind = if (mode == "action") configuration.stringValue("kind") else mode
    val type = when {
        action == "clear" && kind.isBlank() -> stringResource(R.string.all_types)
        kind.isBlank() -> stringResource(R.string.inline_pill_4b10a36b)
        else -> modeLabelResource(kind)?.let { stringResource(it) } ?: kind
    }
    val id = configuration.stringValue("key").ifBlank { "default" }
    return when (action) {
        "" -> if (mode == "action") stringResource(R.string.inline_choose_an_action_02302009) else "$type · $id"
        "republish", "batch" -> actionLabel(action)
        "clear" -> "${actionLabel(action)} · $type"
        else -> "${actionLabel(action)} · $type · $id"
    }
}

internal fun groupIcon(group: BuilderGroup): String {
    val keys = group.fields.map { it.key }.toSet()
    return when {
        "compact_cells" in keys -> "items"
        "line_start" in keys -> "peek"
        "tone" in keys -> "item"
        "page" in keys || "subtitle" in keys -> "brief"
        "match_title" in keys -> "attach"
        "checked" in keys -> "option"
        "action" in keys -> "action"
        "expire_s" in keys || "expanded_timeout_s" in keys || keys == setOf("on_expire") -> "time"
        "exp_bg" in keys || "trailing_tone" in keys -> "appearance"
        "tap" in keys || "card_tap" in keys || "expanded_tap" in keys -> "gesture"
        "key" in keys -> "settings"
        else -> "content"
    }
}

@Composable
internal fun FormFieldIcon(field: BuilderField) {
    val name = when {
        field.key == "key" -> "key"
        field.key == "action" -> "action"
        field.key == "kind" || field.key == "compact_cells" || field.key == "entries" -> "items"
        field.key == "shape" || field.key == "placement" || field.key.endsWith("_columns") -> "shape"
        field.key == "exp_pages" || field.key == "page" || field.key.startsWith("page_") -> "page"
        field.key == "data" -> "json"
        field.key == "exp_input" || field.key.startsWith("input_") -> "input"
        field.key == "match_title" -> "attach"
        field.key.contains("emoji") || field.key.endsWith("_b64") -> "image"
        field.type == BuilderFieldType.COLOR || field.options == TONES -> "appearance"
        field.type == BuilderFieldType.GESTURE -> when (field.key) {
            "long_press" -> "long"
            "on_expire", "on_timeout" -> "time"
            else -> "tap"
        }
        field.key.endsWith("_ms") || field.key.endsWith("_s") -> "time"
        field.type == BuilderFieldType.BOOL -> "option"
        field.type == BuilderFieldType.BUTTONS -> "button"
        field.type in setOf(BuilderFieldType.INT, BuilderFieldType.DECIMAL, BuilderFieldType.ROWS) -> "settings"
        else -> "text"
    }
    if (name in setOf("shape", "text", "image", "appearance", "settings")) {
        BuilderIcon(name, Modifier.size(20.dp))
    } else {
        DesignIcon(name, Modifier.size(20.dp))
    }
}
