package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.sameerasw.island.sdk.IslandCardShape
import androidx.compose.ui.unit.dp

@Composable
private fun PreviewIcon(configuration: IslandConfiguration, prefix: String = "", tone: String? = "none") {
    val encoded = configuration.stringValue(prefix + "icon_b64")
    val emoji = configuration.stringValue(prefix + "emoji")
    val image = remember(encoded, emoji) { HostPayloadFactory.iconBitmap(emoji, encoded)?.asImageBitmap() }
    val tint = when (tone?.lowercase()) {
        "none" -> null
        "alert" -> MaterialTheme.colorScheme.error
        else -> IslandBridge.previewHostInfo?.let { Color(it.accent) } ?: MaterialTheme.colorScheme.primary
    }
    if (image != null) Image(image, null, Modifier.size(24.dp), colorFilter = tint?.let { ColorFilter.tint(it) })
}

@Composable
internal fun ComponentPreview(
    mode: String,
    configuration: IslandConfiguration,
    includeSurface: Boolean,
    showCaption: Boolean = !includeSurface,
) {
    if (mode == "action") return
    if (showCaption) Text(stringResource(R.string.preview_approximate), style = MaterialTheme.typography.labelSmall)
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                "item" -> {
                    val showPill = !configuration.isDisabled("compact_visible")
                    if (showPill) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = Color.Black,
                            contentColor = Color.White,
                        ) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val cells = configuration.compactCellConfigurations()
                                if (cells == null) {
                                    PreviewIcon(configuration, tone = configuration["icon_tone"] ?: "none")
                                    Text(listOf(configuration.stringValue("text"), configuration.stringValue("text2")).filter { it.isNotBlank() }.joinToString(" ").ifBlank {
                                        if (configuration.stringValue("emoji").isBlank() && configuration.stringValue("icon_b64").isBlank()) "•" else ""
                                    })
                                } else cells.forEach { cell ->
                                    val text = cell.stringValue("text")
                                    PreviewIcon(cell, tone = cell["tone"] ?: configuration["tone"] ?: if (text.isBlank()) "none" else "accent")
                                    Text(text)
                                }
                            }
                        }
                    }
                    val lineStart = configuration.stringValue("line_start").ifBlank { configuration.stringValue("text") }
                    val lineEnd = configuration.stringValue("line_end")
                    val explicitLineIcon = configuration.stringValue("line_emoji").isNotBlank() ||
                        configuration.stringValue("line_icon_b64").isNotBlank()
                    val distinctLineIcon = explicitLineIcon && listOf("emoji", "icon_b64").any {
                        configuration.stringValue("line_$it") != configuration.stringValue(it)
                    }
                    val distinctLineText = lineStart.isNotBlank() && lineStart != configuration.stringValue("text") ||
                        lineEnd.isNotBlank()
                    val requestsLine = configuration.booleanValue("peek") && !configuration.booleanValue("expand")
                    if (!configuration.isDisabled("line_visible") && configuration.hasLineContent() &&
                        (requestsLine || !showPill || distinctLineText || distinctLineIcon)
                    ) {
                        Text(stringResource(R.string.line_preview_label), style = MaterialTheme.typography.labelSmall)
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = Color.Black, contentColor = Color.White) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PreviewIcon(configuration, if (explicitLineIcon) "line_" else "", configuration["line_tone"] ?: configuration["tone"])
                                if (lineStart.isNotBlank()) Text(lineStart, Modifier.weight(1f, fill = false))
                                if (lineEnd.isNotBlank()) Text(lineEnd)
                            }
                        }
                    }
                }
                "option" -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(configuration.stringValue("title").ifBlank { configuration.stringValue("text") }
                        .ifBlank { IslandEntries.targetKey(configuration) }, Modifier.weight(1f))
                    Switch(configuration.booleanValue("checked"), null)
                }
                "brief" -> BriefCardPreview(configuration)
                "attach" -> Text("♫ " + configuration.stringValue("match_title"))
            }
            val rules = BuilderRules(mode, configuration)
            if (includeSurface && rules.surface) {
                SurfaceBody(configuration.surfaceKey(mode), mode, configuration, IslandBridge.previewHostInfo) { _, _, _, _ -> }
            }
        }
    }
}

@Composable
internal fun BriefCardPreview(configuration: IslandConfiguration) {
    val host = IslandBridge.previewHostInfo
    val isSquare = briefCardShape(configuration.stringValue("shape")) == IslandCardShape.SQUARE
    val title = configuration.stringValue("title").ifBlank { configuration.stringValue("text") }
    val shape = if (isSquare) Modifier.widthIn(max = 144.dp).fillMaxWidth().aspectRatio(1f)
        else Modifier.fillMaxWidth().heightIn(min = 64.dp)
    val drawn = configuration.booleanValue("draws_content")
    Surface(
        modifier = if (!isSquare && drawn) shape.height(80.dp) else shape,
        shape = MaterialTheme.shapes.large,
        color = if (drawn) {
            if (host?.darkTheme == false) Color.White else Color.Black
        } else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        if (drawn) {
            SurfaceBody(configuration.surfaceKey("card"), "card", configuration, host)
        } else if (isSquare) {
            Column(
                Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PreviewIcon(configuration, tone = configuration["tone"])
                BriefPreviewText(title, configuration.stringValue("subtitle"))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PreviewIcon(configuration, "trailing_", configuration["trailing_tone"])
                    Text(configuration.stringValue("trailing_text"), style = MaterialTheme.typography.labelSmall)
                }
            }
        } else {
            Row(
                Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PreviewIcon(configuration, tone = configuration["tone"])
                Column(Modifier.weight(1f)) { BriefPreviewText(title, configuration.stringValue("subtitle")) }
                PreviewIcon(configuration, "trailing_", configuration["trailing_tone"])
                Text(configuration.stringValue("trailing_text"), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun BriefPreviewText(title: String, subtitle: String) {
    Text(
        title.ifBlank { stringResource(R.string.builder_shape_empty_preview) },
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (subtitle.isNotBlank()) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
