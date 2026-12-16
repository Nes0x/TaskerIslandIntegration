package pl.nes0x.taskerislandintergration

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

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
internal fun actionLabel(value: String): String = when (value) {
    "callback" -> stringResource(R.string.builder_action_callback)
    "collapse" -> stringResource(R.string.builder_action_collapse)
    "ignore" -> stringResource(R.string.builder_action_ignore)
    "default" -> stringResource(R.string.builder_action_default)
    "expand" -> stringResource(R.string.builder_action_expand)
    "dismiss" -> stringResource(R.string.builder_action_dismiss)
    "remove" -> stringResource(R.string.builder_action_remove)
    "peek" -> stringResource(R.string.builder_action_peek)
    "keep_alive" -> stringResource(R.string.builder_action_keep_alive)
    "clear" -> stringResource(R.string.builder_action_clear)
    "open_app" -> stringResource(R.string.builder_action_open_app)
    "republish" -> stringResource(R.string.builder_action_republish)
    "batch" -> stringResource(R.string.builder_action_batch)
    else -> value
}

@Composable
internal fun choiceLabel(field: BuilderField, value: String): String = when {
    value.isEmpty() -> stringResource(R.string.builder_choice_default)
    field.type == BuilderFieldType.BOOL -> when (value) {
        "true" -> stringResource(R.string.builder_choice_yes)
        "false" -> stringResource(R.string.builder_choice_no)
        else -> value
    }
    field.key == "action" -> actionLabel(value)
    field.key == "kind" -> modeLabel(value)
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
internal fun actionSummary(actions: String): String {
    val labels = mutableListOf<String>()
    for (raw in actions.split("+", ",")) {
        val value = raw.trim()
        val name = value.substringBefore(":")
        labels += if (":" in value) actionLabel(name) + ": " + value.substringAfter(":") else actionLabel(name)
    }
    return labels.joinToString(" → ")
}

@Composable
internal fun BuilderIcon(kind: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(24.dp)) {
        val scale = size.width / 24f
        val stroke = Stroke(width = 1.8f * scale)
        fun p(x: Float, y: Float) = Offset(x * scale, y * scale)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, p(x1, y1), p(x2, y2), stroke.width)
        fun rect(x: Float, y: Float, w: Float, h: Float, r: Float = 2f) =
            drawRoundRect(color, p(x, y), Size(w * scale, h * scale), CornerRadius(r * scale), style = stroke)
        when (kind) {
            "item" -> { rect(2f, 7f, 20f, 10f, 5f); drawCircle(color, 1.5f * scale, p(7f, 12f)); line(11f, 12f, 17f, 12f) }
            "brief" -> { rect(4f, 3f, 16f, 18f); line(8f, 8f, 16f, 8f); line(8f, 12f, 16f, 12f); line(8f, 16f, 13f, 16f) }
            "attach" -> { line(9f, 18f, 9f, 5f); line(9f, 5f, 19f, 3f); line(19f, 3f, 19f, 16f); drawCircle(color, 3f * scale, p(6f, 18f)); drawCircle(color, 3f * scale, p(16f, 16f)) }
            "option" -> { rect(2f, 6f, 20f, 12f, 6f); drawCircle(color, 3.5f * scale, p(16f, 12f)) }
            "action" -> { line(4f, 12f, 20f, 12f); line(14f, 6f, 20f, 12f); line(14f, 18f, 20f, 12f) }
            "appearance" -> { drawCircle(color, 8f * scale, p(12f, 12f), style = stroke); drawCircle(color, 2f * scale, p(12f, 12f)); line(12f, 2f, 12f, 6f) }
            "time" -> { drawCircle(color, 9f * scale, p(12f, 12f), style = stroke); line(12f, 6f, 12f, 12f); line(12f, 12f, 16f, 15f) }
            "gesture" -> { drawCircle(color, 5f * scale, p(12f, 8f), style = stroke); line(12f, 8f, 12f, 21f); line(12f, 21f, 19f, 15f) }
            "settings" -> { for ((y, x) in listOf(6f to 9f, 12f to 15f, 18f to 10f)) { line(3f, y, 21f, y); drawCircle(color, 2.4f * scale, p(x, y)) } }
            else -> { rect(4f, 4f, 16f, 16f); line(8f, 9f, 16f, 9f); line(8f, 14f, 16f, 14f) }
        }
    }
}

internal fun groupIcon(group: BuilderGroup): String {
    val keys = group.fields.map { it.key }.toSet()
    return when {
        "tone" in keys || "compact_cells" in keys -> "item"
        "page" in keys || "subtitle" in keys -> "brief"
        "match_title" in keys -> "attach"
        "checked" in keys -> "option"
        "action" in keys -> "action"
        "expire_s" in keys || "expanded_timeout_s" in keys || keys == setOf("on_expire") -> "time"
        "exp_bg" in keys || "trailing_tone" in keys -> "appearance"
        "tap" in keys || "expanded_tap" in keys -> "gesture"
        "key" in keys -> "settings"
        else -> "content"
    }
}
