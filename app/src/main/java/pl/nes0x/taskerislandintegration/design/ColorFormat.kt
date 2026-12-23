package pl.nes0x.taskerislandintegration.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.Locale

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
