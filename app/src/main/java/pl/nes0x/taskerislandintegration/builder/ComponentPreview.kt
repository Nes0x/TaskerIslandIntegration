package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.sameerasw.island.sdk.IslandCardShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
private fun PreviewBitmap(bitmap: android.graphics.Bitmap?, tone: String?, size: Dp = 24.dp) {
    if (bitmap == null) return
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val tint = when (tone?.lowercase()) {
        "none" -> null
        "alert" -> MaterialTheme.colorScheme.error
        else -> IslandBridge.previewHostInfo?.let { Color(it.accent) } ?: Color.White
    }
    Image(image, null, Modifier.size(size), colorFilter = tint?.let { ColorFilter.tint(it) })
}

@Composable
internal fun BuilderInlinePreview(mode: String, configuration: IslandConfiguration, onOpen: () -> Unit) {
    val openLabel = stringResource(R.string.builder_inline_open_preview)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("builder_inline_preview")
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.preview_approximate),
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            PluginIcon("open", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.weight(1.7f), contentAlignment = Alignment.CenterEnd) {
            ComponentPreview(mode, configuration, includeSurface = false, showCaption = false, compact = true)
        }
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
        Column(Modifier.padding(if (compact) 4.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Row(Modifier.padding(horizontal = if (compact) 8.dp else 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                item.compact.forEach { cell ->
                                    PreviewBitmap(cell.iconId?.let(assets::get), cell.tone, size = if (compact) 18.dp else 24.dp)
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
                        if (!compact) Text(stringResource(R.string.line_preview_label), style = MaterialTheme.typography.labelSmall)
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = Color.Black, contentColor = Color.White) {
                            Row(
                                Modifier.padding(horizontal = if (compact) 8.dp else 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PreviewBitmap(line.iconId?.let(assets::get), line.tone, size = if (compact) 18.dp else 24.dp)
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
                    val option = HostPayloadFactory.option(configuration + ("key" to IslandEntries.targetKey(configuration)))
                    Text(option.title, Modifier.weight(1f), maxLines = if (compact) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis)
                    Switch(option.checked, null)
                }
                "brief" -> if (compact && configuration.booleanValue("draws_content")) FullPreviewHint()
                    else BriefCardPreview(configuration, compact)
                "attach" -> {
                    val track = HostPayloadFactory.attachment(configuration).matchTitle.orEmpty()
                    Text(
                        if (track.isBlank()) stringResource(R.string.preview_audio_fallback)
                        else stringResource(R.string.preview_audio_track, track),
                        maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (includeSurface && BuilderRules(mode, configuration).surface) {
                SurfaceBody(configuration.surfaceKey(mode), mode, configuration, IslandBridge.previewHostInfo) { _, _, _, _ -> }
            }
        }
    }
}

@Composable
private fun FullPreviewHint() {
    Text(
        stringResource(R.string.builder_inline_full_preview_hint),
        style = MaterialTheme.typography.bodySmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun BriefCardPreview(configuration: IslandConfiguration, compact: Boolean = false) {
    val host = IslandBridge.previewHostInfo
    // Use the preferred shape in the editor even when the host may override it.
    val (card, assets) = remember(configuration) {
        val bitmaps = mutableMapOf<String, android.graphics.Bitmap>()
        HostPayloadFactory.brief(configuration, bitmaps, supportsCardShapes = true) to bitmaps
    }
    val isSquare = card.shape == IslandCardShape.SQUARE
    val shape = if (isSquare) Modifier.widthIn(max = if (compact) 64.dp else 144.dp).fillMaxWidth().aspectRatio(1f)
        else Modifier.fillMaxWidth().heightIn(min = if (compact) 36.dp else 64.dp)
    Surface(
        modifier = if (!isSquare && card.drawsContent) shape.height(80.dp) else shape,
        shape = MaterialTheme.shapes.large,
        color = if (card.drawsContent) islandBackdrop(host) else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        if (card.drawsContent) {
            SurfaceBody(configuration.surfaceKey("card"), "card", configuration, host)
        } else if (isSquare) {
            Column(
                Modifier.fillMaxSize().padding(if (compact) 6.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    PreviewBitmap(card.iconId?.let(assets::get), card.tone, size = minOf(maxWidth, maxHeight))
                    if (!compact) Row(
                        Modifier.align(Alignment.TopEnd),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PreviewBitmap(card.trailingIconId?.let(assets::get), card.trailingTone, size = 16.dp)
                        card.trailingText?.let { BriefPreviewSubtitle(it, maxLines = 1) }
                    }
                }
                BriefPreviewTitle(card.title)
                if (!compact) card.subtitle?.takeIf { it.isNotBlank() }?.let { BriefPreviewSubtitle(it, maxLines = 1) }
            }
        } else {
            Row(
                Modifier.padding(if (compact) 6.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PreviewBitmap(card.iconId?.let(assets::get), card.tone, size = if (compact) 18.dp else 24.dp)
                val hasSubtitle = !card.subtitle.isNullOrBlank() && !compact
                BriefPreviewTitle(card.title, Modifier.weight(1f, fill = !hasSubtitle))
                if (!compact) {
                    card.subtitle?.takeIf { it.isNotBlank() }?.let {
                        BriefPreviewSubtitle(it, Modifier.weight(1f), maxLines = 2)
                    }
                    PreviewBitmap(card.trailingIconId?.let(assets::get), card.trailingTone, size = 16.dp)
                    card.trailingText?.let { BriefPreviewSubtitle(it, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun BriefPreviewTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title.ifBlank { stringResource(R.string.builder_shape_empty_preview) },
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun BriefPreviewSubtitle(text: String, modifier: Modifier = Modifier, maxLines: Int) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
