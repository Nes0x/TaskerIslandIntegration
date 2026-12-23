package pl.nes0x.taskerislandintegration.surface

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.island.sdk.HostInfo
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.isMaterialIcon
import pl.nes0x.islandkit.cards.configuration.parseColorValue
import pl.nes0x.taskerislandintegration.host.decodeEmbeddedImage
import pl.nes0x.islandkit.cards.model.SurfaceContent

fun colorOf(colorText: String?): Color? = parseColorValue(colorText)?.let { Color(it) }

internal fun islandBackdrop(info: HostInfo?) = if (info?.darkTheme == false) Color.White else Color.Black

internal fun IslandConfiguration.surfaceTextColor(background: Color, backdrop: Color) =
    colorOf(this["exp_text_color"]) ?: contrastingButtonText(background, backdrop)

internal fun panelBackground(value: String?): Color = colorOf(value) ?: Color.Transparent

/** Built-in Island panels use a subtle background, not a solid white button. */
internal fun panelButtonFill(accent: Color, customAccent: Color?): Color =
    customAccent ?: accent.copy(alpha = accent.alpha * 0.2f)

internal fun contrastingButtonText(fill: Color, backdrop: Color): Color {
    val luminance = fill.compositeOver(backdrop).luminance()
    val contrastWithBlack = (luminance + 0.05f) / 0.05f
    val contrastWithWhite = 1.05f / (luminance + 0.05f)
    return if (contrastWithBlack >= contrastWithWhite) Color.Black else Color.White
}

@Composable
internal fun SurfaceDetails(content: SurfaceContent, foregroundColor: Color, accent: Color) {
    val title = content.title
    val body = content.body
    val headerIcon = content.icon.image
    val headerBitmap = remember(headerIcon) { decodeEmbeddedImage(headerIcon, 64) }
    if (headerBitmap != null) Image(
        headerBitmap.asImageBitmap(), null, Modifier.size(40.dp),
        colorFilter = if (headerIcon.isMaterialIcon()) ColorFilter.tint(accent) else null,
    )
    else content.icon.emoji.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 40.sp) }
    if (title.isNotBlank()) Text(title, color = foregroundColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    if (body.isNotBlank()) Text(body, color = foregroundColor.copy(alpha = 0.8f), fontSize = 15.sp)

    val image = content.image
    if (image.isNotBlank()) {
        val bitmap = remember(image) { decodeEmbeddedImage(image, 1024) }
        bitmap?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(12.dp)))
        }
    }

    content.progress?.let { progress ->
        content.progressLabel.takeIf { it.isNotBlank() }?.let { Text(it, color = foregroundColor.copy(alpha = 0.8f), fontSize = 13.sp) }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = accent,
            trackColor = foregroundColor.copy(alpha = 0.15f),
        )
    }

    val rows = content.rows
    rows.forEach { (label, value) ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f), color = foregroundColor.copy(alpha = 0.7f), fontSize = 14.sp)
            Text(value, color = foregroundColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
