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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.sameerasw.island.sdk.IslandCardShape
import androidx.compose.ui.unit.dp

@Composable
private fun PreviewIcon(configuration: IslandConfiguration, prefix: String = "", tone: String? = "none") {
    val encoded = configuration.stringValue(prefix + "icon_b64")
    val emoji = configuration.stringValue(prefix + "emoji")
    val bitmap = remember(encoded, emoji) { HostPayloadFactory.iconBitmap(emoji, encoded) }
    PreviewBitmap(bitmap, tone)
}

@Composable
private fun PreviewBitmap(bitmap: android.graphics.Bitmap?, tone: String?) {
    if (bitmap == null) return
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val tint = when (tone?.lowercase()) {
        "none" -> null
        "alert" -> MaterialTheme.colorScheme.error
        else -> IslandBridge.previewHostInfo?.let { Color(it.accent) } ?: Color.White
    }
    Image(image, null, Modifier.size(24.dp), colorFilter = tint?.let { ColorFilter.tint(it) })
}

@Composable
internal fun BuilderInlinePreview(mode: String, configuration: IslandConfiguration) {
    Column(
        Modifier.fillMaxWidth().testTag("builder_inline_preview"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.preview_approximate),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ComponentPreview(mode, configuration, includeSurface = false, showCaption = false, compact = true)
    }
}

@Composable
internal fun ComponentPreview(
    mode: String,
    configuration: IslandConfiguration,
    includeSurface: Boolean,
    showCaption: Boolean = !includeSurface,
    compact: Boolean = false,
) {
    if (mode == "action") return
    if (showCaption) Text(stringResource(R.string.preview_approximate), style = MaterialTheme.typography.labelSmall)
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                "item" -> {
                    // Use the same slot limit, image fallback and tint as the payload sent to Essentials.
                    val (item, assets) = remember(configuration) {
                        val bitmaps = mutableMapOf<String, android.graphics.Bitmap>()
                        HostPayloadFactory.item(configuration, bitmaps) to bitmaps
                    }
                    val showPill = item.compactVisible
                    val line = item.line
                    val requestsLine = configuration.booleanValue("peek") && !configuration.booleanValue("expand")
                    val hasLine = line != null && (line.iconId != null || line.start.isNotBlank() || line.end.isNotBlank())
                    val previewPill = showPill && (!compact || !requestsLine || !hasLine)
                    if (previewPill) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = Color.Black,
                            contentColor = Color.White,
                        ) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                item.compact.forEach { cell ->
                                    PreviewBitmap(cell.iconId?.let(assets::get), cell.tone)
                                    cell.text?.let {
                                        if (compact) Text(it, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        else Text(it)
                                    }
                                }
                            }
                        }
                    }
                    val distinctLineIcon = line?.iconId?.let(assets::get) != null &&
                        listOf("emoji", "icon_b64").any {
                            configuration.stringValue("line_$it").isNotBlank() &&
                                configuration.stringValue("line_$it") != configuration.stringValue(it)
                        }
                    val distinctLineText = line != null && (line.start.isNotBlank() &&
                        line.start != configuration.stringValue("text") || line.end.isNotBlank())
                    if (line != null && hasLine &&
                        (if (compact) !previewPill else requestsLine || !showPill || distinctLineText || distinctLineIcon)
                    ) {
                        Text(stringResource(R.string.line_preview_label), style = MaterialTheme.typography.labelSmall)
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = Color.Black, contentColor = Color.White) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PreviewBitmap(line.iconId?.let(assets::get), line.tone)
                                if (line.start.isNotBlank()) Text(
                                    line.start, Modifier.weight(1f, fill = false),
                                    maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                                )
                                if (line.end.isNotBlank()) Text(
                                    line.end, if (compact) Modifier.weight(1f, fill = false) else Modifier,
                                    maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else if (compact && !previewPill) {
                        FullPreviewHint()
                    }
                }
                "option" -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(configuration.stringValue("title").ifBlank { configuration.stringValue("text") }
                        .ifBlank { IslandEntries.targetKey(configuration) }, Modifier.weight(1f),
                        maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
                    Switch(configuration.booleanValue("checked"), null)
                }
                "brief" -> if (compact && configuration.booleanValue("draws_content")) FullPreviewHint()
                    else BriefCardPreview(configuration, compact)
                "attach" -> Text(
                    "♫ " + configuration.stringValue("match_title"),
                    maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                )
            }
            val rules = BuilderRules(mode, configuration)
            if (includeSurface && rules.surface) {
                SurfaceBody(configuration.surfaceKey(mode), mode, configuration, IslandBridge.previewHostInfo) { _, _, _, _ -> }
            }
        }
    }
}

@Composable
private fun FullPreviewHint() {
    Text(stringResource(R.string.builder_inline_full_preview_hint), style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun BriefCardPreview(configuration: IslandConfiguration, compact: Boolean = false) {
    val host = IslandBridge.previewHostInfo
    val isSquare = briefCardShape(configuration.stringValue("shape")) == IslandCardShape.SQUARE
    val title = configuration.stringValue("title").ifBlank { configuration.stringValue("text") }
    val shape = if (isSquare) Modifier.widthIn(max = if (compact) 120.dp else 144.dp).fillMaxWidth().aspectRatio(1f)
        else Modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 64.dp)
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
