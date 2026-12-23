package pl.nes0x.taskerislandintegration.design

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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R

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
