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
import androidx.compose.ui.unit.dp

internal fun modeDescription(mode: String): String = when (mode) {
    "item" -> localizedText("Mały element obok aparatu, np. z poziomem baterii lub stanem zadania. Może pokazać szerszy pasek z informacją albo otworzyć większy panel.", "Small item by the camera, e.g. battery level or task status. It can show a wider information bar or open a larger panel.")
    "brief" -> localizedText("Karta w sekcji Brief w Essentials, np. z planem dnia. Po dotknięciu może otworzyć osobną stronę z informacjami i przyciskami.", "Card in the Essentials Brief list, such as a daily agenda. Tapping can open content and buttons.")
    "attach" -> localizedText("Dodatkowy panel pod odtwarzaczem muzyki. Wymaga obsługi dodatków audio w Essentials.", "Extra panel below the music player. Requires audio attachment support in Essentials.")
    "option" -> localizedText("Przełącznik w ustawieniach Tasker Island Integration w Essentials. Zmiana jego stanu wysyła zdarzenie do Taskera, np. aby włączyć automatyzację.", "Toggle in the Tasker Island Integration settings within Essentials. Changing it sends an event to Tasker, for example to enable an automation.")
    "action" -> localizedText("Polecenie sterujące istniejącymi elementami, np. rozwiń, zwiń lub usuń.", "Command controlling existing items, such as expand, collapse or remove.")
    else -> ""
}

// Display text only. Never substitute these labels for the underlying protocol values.
internal fun actionLabel(value: String): String = when (value) {
    "callback" -> localizedText("Wyślij zdarzenie", "Send event")
    "collapse" -> localizedText("Zwiń", "Collapse")
    "ignore" -> localizedText("Pomiń", "Ignore")
    "default" -> localizedText("Domyślna reakcja Essentials", "Essentials behavior")
    "expand" -> localizedText("Rozwiń", "Expand")
    "dismiss" -> localizedText("Zamknij", "Dismiss")
    "remove" -> localizedText("Usuń element", "Remove item")
    "peek" -> localizedText("Pokaż linię", "Show line")
    "keep_alive" -> localizedText("Przedłuż wyświetlanie", "Delay collapse")
    "clear" -> localizedText("Usuń wszystkie", "Remove all")
    "open_app" -> localizedText("Otwórz aplikację", "Open app")
    "republish" -> localizedText("Wyślij ponownie", "Republish")
    "batch" -> localizedText("Wyślij grupę elementów", "Send batch")
    else -> value
}

internal fun choiceLabel(field: BuilderField, value: String): String = when {
    value.isEmpty() -> localizedText("Domyślnie", "Default")
    field.type == BuilderFieldType.BOOL -> when (value) {
        "true" -> localizedText("Tak", "Yes")
        "false" -> localizedText("Nie", "No")
        else -> value
    }
    field.key == "action" -> actionLabel(value)
    field.key == "kind" -> modeLabel(value)
    field.options == TONES -> when (value) {
        "accent" -> localizedText("Akcent", "Accent")
        "alert" -> localizedText("Ostrzeżenie", "Warning")
        "none" -> localizedText("Bez zmiany koloru", "Original colors")
        else -> value
    }
    field.key == "placement" -> when (value) {
        "dynamic" -> localizedText("Dynamiczna", "Dynamic")
        "pinned" -> localizedText("Przypięta", "Pinned")
        else -> value
    }
    else -> value
}

internal fun actionSummary(actions: String): String = actions.split("+", ",").joinToString(" → ") { raw ->
    val value = raw.trim()
    val name = value.substringBefore(":")
    if (":" in value) actionLabel(name) + ": " + value.substringAfter(":") else actionLabel(name)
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
