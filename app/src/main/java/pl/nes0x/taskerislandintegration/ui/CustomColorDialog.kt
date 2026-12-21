package pl.nes0x.taskerislandintegration.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.Locale
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.ExpandablePanel

internal fun pickerHexColor(input: String, allowAlpha: Boolean): Color? {
    val digits = input.trim().removePrefix("#")
    if (digits.length != 6 && !(allowAlpha && digits.length == 8)) return null
    if (!digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    val argb = digits.toLong(16)
    return Color(if (digits.length == 6) 0xFF000000L or argb else argb)
}

internal fun colorHsv(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val high = maxOf(r, g, b)
    val delta = high - minOf(r, g, b)
    val hue = when {
        delta == 0f -> 0f
        high == r -> (g - b) / delta
        high == g -> 2f + (b - r) / delta
        else -> 4f + (r - g) / delta
    } * 60f
    return floatArrayOf(if (hue < 0f) hue + 360f else hue, if (high == 0f) 0f else delta / high, high)
}

internal fun colorHex(color: Color): String {
    val argb = color.toArgb()
    return if ((argb ushr 24) == 255) String.format(Locale.ROOT, "#%06X", argb and 0x00FFFFFF)
    else String.format(Locale.ROOT, "#%08X", argb)
}

@Composable
internal fun CustomColorDialog(
    initial: Color,
    title: String,
    allowAlpha: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit,
) {
    val start = if (allowAlpha) initial else initial.copy(alpha = 1f)
    val hsv = remember(start) { colorHsv(start) }
    var hue by rememberSaveable { mutableFloatStateOf(hsv[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(hsv[1]) }
    var brightness by rememberSaveable { mutableFloatStateOf(hsv[2]) }
    var alpha by rememberSaveable { mutableFloatStateOf(start.alpha) }
    var hex by rememberSaveable { mutableStateOf(colorHex(start)) }
    val parsed = pickerHexColor(hex, allowAlpha)

    fun setColor(h: Float = hue, s: Float = saturation, v: Float = brightness, a: Float = alpha) {
        hue = h
        saturation = s
        brightness = v
        alpha = a
        hex = colorHex(Color.hsv(h, s, v, a))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ColorPlane(hue, saturation, brightness) { s, v -> setColor(s = s, v = v) }
                ColorSlider(R.string.color_hue, hue, 0f..359.99f) { setColor(h = it) }
                // Independent sliders provide access to the same plane with TalkBack and a keyboard.
                ExpandablePanel(stringResource(R.string.color_fine_adjust), showDivider = false) {
                    ColorSlider(R.string.color_saturation, saturation) { setColor(s = it) }
                    ColorSlider(R.string.color_brightness, brightness) { setColor(v = it) }
                }
                if (allowAlpha) ColorSlider(R.string.color_opacity, alpha) { setColor(a = it) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = MaterialTheme.shapes.small,
                        color = parsed ?: Color.hsv(hue, saturation, brightness, alpha),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        content = {},
                    )
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { input ->
                            hex = input
                            pickerHexColor(input, allowAlpha)?.let { color ->
                                val values = colorHsv(color)
                                if (values[1] > 0f) hue = values[0]
                                saturation = values[1]
                                brightness = values[2]
                                alpha = color.alpha
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.color_hex)) },
                        singleLine = true,
                        isError = parsed == null,
                        shape = IslandInputShape,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onConfirm) }, enabled = parsed != null) {
                Text(stringResource(R.string.color_apply))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.main_cancel)) } },
    )
}

@Composable
private fun ColorSlider(label: Int, value: Float, range: ClosedFloatingPointRange<Float> = 0f..1f, onChange: (Float) -> Unit) {
    val name = stringResource(label)
    Text(name, style = MaterialTheme.typography.labelMedium)
    Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onChange, valueRange = range,
        modifier = Modifier.semantics { contentDescription = name },
    )
}

@Composable
private fun ColorPlane(hue: Float, saturation: Float, brightness: Float, onChange: (Float, Float) -> Unit) {
    val update by rememberUpdatedState(onChange)
    val tone = Color.hsv(hue, 1f, 1f)
    Canvas(
        Modifier.fillMaxWidth().height(132.dp)
            .pointerInput(Unit) {
                detectTapGestures { point ->
                    update((point.x / size.width).coerceIn(0f, 1f), (1f - point.y / size.height).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { point ->
                        update((point.x / size.width).coerceIn(0f, 1f), (1f - point.y / size.height).coerceIn(0f, 1f))
                    },
                ) { change, _ ->
                    change.consume()
                    update((change.position.x / size.width).coerceIn(0f, 1f),
                        (1f - change.position.y / size.height).coerceIn(0f, 1f))
                }
            },
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, tone)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val inset = minOf(8.dp.toPx(), size.minDimension / 2f)
        if (inset > 0) {
            val point = Offset(
                (size.width * saturation).coerceIn(inset, size.width - inset),
                (size.height * (1f - brightness)).coerceIn(inset, size.height - inset),
            )
            drawCircle(Color.Black, inset * 0.875f, point, style = Stroke(width = 3.dp.toPx()))
            drawCircle(Color.White, inset * 0.875f, point, style = Stroke(width = 1.5.dp.toPx()))
        }
    }
}
