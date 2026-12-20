package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.Image
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.animateContentSize
import com.sameerasw.island.sdk.IslandItemPayload
import androidx.compose.foundation.background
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
                            PreviewStrip(configuration, item, assets)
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
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PreviewBitmap(line.iconId?.let(assets::get), line.tone, size = 20.dp)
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
    // The tiny bar uses a one-row summary. The expanded preview shows the selected shape.
    val isSquare = !compact && card.shape == IslandCardShape.SQUARE
    val shape = if (isSquare) Modifier.widthIn(max = 144.dp).fillMaxWidth().aspectRatio(1f)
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
                PreviewBitmap(card.iconId?.let(assets::get), card.tone, size = 20.dp)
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


/** Measure the draft first. A saved pill joins the strip only when its whole row fits. */
@Composable
private fun PreviewStrip(configuration: IslandConfiguration, draft: IslandItemPayload, assets: Map<String, android.graphics.Bitmap>) {
    val context = LocalContext.current
    val siblings = remember(IslandBridge.version, configuration["key"]) {
        val now = System.currentTimeMillis()
        IslandStore.load(context, "item").asSequence()
            .filter { it["key"] != configuration["key"] && IslandEntries.isLive(it, now) }
            .take(5).map { fields ->
                val icons = mutableMapOf<String, android.graphics.Bitmap>()
                HostPayloadFactory.item(fields, icons) to icons
            }.filter { it.first.compactVisible && it.first.compact.any { cell -> !cell.soloOnly } }
            .sortedByDescending { it.first.priority }.toList()
    }
    Layout(modifier = Modifier.animateContentSize().padding(horizontal = 10.dp, vertical = 6.dp), content = {
        PreviewCells(draft, assets, false)
        siblings.forEach { (item, icons) -> PreviewCells(item, icons, true) }
    }) { children, constraints ->
        val gap = 10.dp.roundToPx()
        val first = children.first().measure(constraints.copy(minWidth = 0))
        val visible = mutableListOf(first)
        var width = first.width
        for (child in children.drop(1)) {
            val next = child.measure(constraints.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
            if (width + gap + next.width > constraints.maxWidth) continue
            visible += next
            width += gap + next.width
        }
        val height = visible.maxOf { it.height }
        layout(width, height) {
            var x = 0
            visible.forEach {
                it.placeRelative(x, (height - it.height) / 2)
                x += it.width + gap
            }
        }
    }
}

@Composable
private fun PreviewCells(item: IslandItemPayload, assets: Map<String, android.graphics.Bitmap>, sibling: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item.compact.forEach { cell ->
            if (sibling && cell.soloOnly) return@forEach
            PreviewBitmap(cell.iconId?.let(assets::get), cell.tone, size = 20.dp)
            cell.text?.let {
                Text(it, if (sibling) Modifier else Modifier.weight(1f, fill = false),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
