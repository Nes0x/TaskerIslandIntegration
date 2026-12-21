package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.Image
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import com.sameerasw.island.sdk.IslandItemPayload
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.sameerasw.island.sdk.IslandLinePayload
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.sameerasw.island.sdk.IslandCardShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
private fun PreviewBitmap(bitmap: android.graphics.Bitmap?, tone: String?, size: Dp = 24.dp, capsuleInk: Color? = null) {
    if (bitmap == null) return
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val tint = when (tone?.lowercase()) {
        "none" -> null
        "alert" -> capsuleInk ?: MaterialTheme.colorScheme.error
        else -> capsuleInk ?: IslandBridge.previewHostInfo?.let { Color(it.accent) } ?: Color.White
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
    onCompactGesture: ((PreviewCompactTarget, Gesture) -> Unit)? = null,
    capsulePreview: Boolean = false,
    onPreviewAction: ((gesture: String, actions: String, identifier: String, value: String) -> Unit)? = null,
) {
    if (mode == "action") return
    val previewAction = onPreviewAction.takeUnless { compact }
    if (showCaption) Text(stringResource(R.string.preview_approximate), style = MaterialTheme.typography.labelSmall)
    Card {
        Column(Modifier.padding(if (compact) 4.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                "item" -> ItemPreview(configuration, compact, capsulePreview, onCompactGesture.takeUnless { compact })
                "option" -> OptionPreview(configuration, compact, previewAction)
                "brief" -> when {
                    compact && configuration.booleanValue("draws_content") -> FullPreviewHint()
                    previewAction != null -> InteractiveBriefPreview(configuration, previewAction)
                    else -> BriefCardPreview(configuration, compact)
                }
                "attach" -> {
                    val track = HostPayloadFactory.attachment(configuration).matchTitle.orEmpty()
                    Text(
                        if (track.isBlank()) stringResource(R.string.preview_audio_fallback)
                        else stringResource(R.string.preview_audio_track, track),
                        maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (includeSurface && (mode != "brief" || previewAction == null) && BuilderRules(mode, configuration).surface) {
                SurfaceBody(configuration.surfaceKey(mode), mode, configuration, IslandBridge.previewHostInfo) { _, _, _, _ -> }
            }
        }
    }
}

private val previewCapsuleMinWidth = 48.dp
private val previewCapsuleGap = 6.dp

internal enum class PreviewCompactTarget(val label: Int) {
    PILL(R.string.preview_interaction_pill),
    LINE(R.string.preview_interaction_line),
}

@Composable
private fun ItemPreview(
    configuration: IslandConfiguration,
    compact: Boolean,
    capsulePreview: Boolean,
    onGesture: ((PreviewCompactTarget, Gesture) -> Unit)?,
) {
    // Match the slot limit, image fallback and tint of the real payload.
    val (item, assets) = remember(configuration) {
        val bitmaps = mutableMapOf<String, android.graphics.Bitmap>()
        HostPayloadFactory.item(configuration, bitmaps) to bitmaps
    }
    val requestsLine = configuration.booleanValue("peek") && !configuration.booleanValue("expand")
    val hasLineSettings = configuration.booleanValue("line_visible") ||
        listOf("line_start", "line_end", "line_emoji", "line_icon_b64").any {
            configuration.stringValue(it).isNotBlank()
        }
    val line = item.line?.takeIf {
        (it.iconId != null || it.start.isNotBlank() || it.end.isNotBlank()) &&
            (requestsLine || !item.compactVisible || hasLineSettings)
    }
    if (compact && item.compactVisible && line != null) {
        BoxWithConstraints {
            if (maxWidth >= previewCapsuleMinWidth * 2 + previewCapsuleGap) {
                val pillMaxWidth = (maxWidth * 0.4f).coerceAtLeast(previewCapsuleMinWidth)
                val lineMinWidth = maxWidth - pillMaxWidth - previewCapsuleGap
                val lineHasText = line.start.isNotBlank() || line.end.isNotBlank()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(previewCapsuleGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillThumbnail(configuration, item, assets, Modifier.widthIn(max = pillMaxWidth), capsulePreview = capsulePreview)
                    LineThumbnail(
                        line, assets, compact = true, modifier = Modifier.weight(1f, fill = false),
                        showIcon = !lineHasText || lineMinWidth >= 96.dp,
                    )
                }
            } else {
                // Very little space: keep the fitted draft visible and let the expanded preview show the line.
                PillThumbnail(configuration, item, assets, capsulePreview = capsulePreview)
            }
        }
        return
    }

    if (item.compactVisible) PillThumbnail(configuration, item, assets, capsulePreview = capsulePreview, onGesture = onGesture)
    if (line != null) {
        if (!compact) Text(stringResource(R.string.line_preview_label), style = MaterialTheme.typography.labelSmall)
        LineThumbnail(line, assets, compact, onGesture = onGesture)
    } else if (compact && !item.compactVisible) {
        FullPreviewHint()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PreviewCapsule(
    tag: String,
    modifier: Modifier,
    target: PreviewCompactTarget,
    onGesture: ((PreviewCompactTarget, Gesture) -> Unit)?,
    content: @Composable () -> Unit,
) {
    val interaction = if (onGesture != null) {
        val label = stringResource(target.label)
        Modifier.clip(CircleShape).semantics { contentDescription = label }.combinedClickable(
            role = Role.Button,
            onClickLabel = stringResource(R.string.preview_interaction_tap),
            onLongClickLabel = stringResource(R.string.preview_interaction_hold),
            onLongClick = { onGesture(target, Gesture.LONG_PRESS) },
            onClick = { onGesture(target, Gesture.TAP) },
        )
    } else Modifier
    Surface(modifier = modifier.then(interaction), shape = CircleShape, color = Color.Black, contentColor = Color.White) {
        // Keep even the empty dot preview wider than it is tall, in both preview sizes.
        Box(Modifier.defaultMinSize(minWidth = previewCapsuleMinWidth, minHeight = 32.dp).testTag(tag), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun PillThumbnail(
    configuration: IslandConfiguration,
    item: IslandItemPayload,
    assets: Map<String, android.graphics.Bitmap>,
    modifier: Modifier = Modifier,
    capsulePreview: Boolean = false,
    onGesture: ((PreviewCompactTarget, Gesture) -> Unit)? = null,
) {
    PreviewCapsule("builder_preview_pill", modifier, PreviewCompactTarget.PILL, onGesture) {
        PreviewStrip(configuration, item, assets, capsulePreview)
    }
}

@Composable
private fun LineThumbnail(
    line: IslandLinePayload,
    assets: Map<String, android.graphics.Bitmap>,
    compact: Boolean,
    modifier: Modifier = Modifier,
    showIcon: Boolean = true,
    onGesture: ((PreviewCompactTarget, Gesture) -> Unit)? = null,
) {
    PreviewCapsule("builder_preview_line", modifier, PreviewCompactTarget.LINE, onGesture) {
        Row(
            Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            if (showIcon) PreviewBitmap(line.iconId?.let(assets::get), line.tone, size = 20.dp)
            if (line.start.isNotBlank()) Text(
                line.start, Modifier.weight(1f, fill = false),
                style = if (compact) MaterialTheme.typography.bodySmall else LocalTextStyle.current,
                maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
            )
            if (line.end.isNotBlank()) Text(
                line.end, if (compact) Modifier.weight(1f, fill = false) else Modifier,
                style = if (compact) MaterialTheme.typography.bodySmall else LocalTextStyle.current,
                maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
            )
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
private fun OptionPreview(
    configuration: IslandConfiguration,
    compact: Boolean,
    onAction: ((String, String, String, String) -> Unit)?,
) {
    val option = HostPayloadFactory.option(configuration + ("key" to IslandEntries.targetKey(configuration)))
    var checked by remember(configuration) { mutableStateOf(option.checked) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            option.title, Modifier.weight(1f), maxLines = if (compact) 1 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
        )
        Switch(
            checked = checked,
            onCheckedChange = onAction?.let { action ->
                { selected ->
                    checked = selected
                    action("option", "callback", option.key, selected.toString())
                }
            },
            modifier = Modifier.testTag("builder_preview_option_switch").semantics { contentDescription = option.title },
        )
    }
}

@Composable
private fun InteractiveBriefPreview(
    configuration: IslandConfiguration,
    onAction: (String, String, String, String) -> Unit,
) {
    var pageOpen by remember(configuration) { mutableStateOf(false) }
    val cardTap = configuration.stringValue("card_tap")
    BriefCardPreview(configuration, onTap = {
        when {
            cardTap.isNotBlank() -> onAction("card_tap", cardTap, "", "")
            configuration.hasBriefPage() -> {
                pageOpen = true
                onAction("tap", configuration.briefTap(), "", "")
            }
            else -> onAction("card_tap", "ignore", "", "")
        }
    })
    val pageMotion = Modifier.appPageMotion(if (pageOpen) 1 else 0)
    if (pageOpen) {
        Column(pageMotion.fillMaxWidth().testTag("builder_preview_brief_page")) {
            TextButton(onClick = { pageOpen = false }) {
                Text(stringResource(R.string.inline_back_bd6aff21))
            }
            SurfaceBody(
                configuration.surfaceKey("brief"), "brief", configuration,
                info = IslandBridge.previewHostInfo, preview = onAction,
            )
        }
    }
}

@Composable
internal fun BriefCardPreview(configuration: IslandConfiguration, compact: Boolean = false, onTap: (() -> Unit)? = null) {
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
    val cardShape = MaterialTheme.shapes.large
    val tapModifier = if (onTap == null) Modifier else Modifier.testTag("builder_preview_brief_card")
        .clip(cardShape)
        .clickable(onClickLabel = stringResource(R.string.preview_interaction_tap), role = Role.Button, onClick = onTap)
    Surface(
        modifier = (if (!isSquare && card.drawsContent) shape.height(80.dp) else shape).then(tapModifier),
        shape = cardShape,
        color = if (card.drawsContent) islandBackdrop(host) else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        if (card.drawsContent) {
            SurfaceBody(configuration.surfaceKey("card"), "card", configuration, host) { _, _, _, _ -> }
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
private fun PreviewStrip(
    configuration: IslandConfiguration,
    draft: IslandItemPayload,
    assets: Map<String, android.graphics.Bitmap>,
    capsulePreview: Boolean,
) {
    val context = LocalContext.current
    val draftKey = IslandEntries.targetKey(configuration)
    val siblings = remember(IslandBridge.version, draftKey) {
        val now = System.currentTimeMillis()
        IslandStore.load(context, "item").asSequence()
            .filter { IslandEntries.targetKey(it) != draftKey && IslandEntries.isLive(it, now) }
            .take(5).map { fields ->
                val icons = mutableMapOf<String, android.graphics.Bitmap>()
                HostPayloadFactory.item(fields, icons) to icons
            }.filter { it.first.compactVisible && it.first.compact.any { cell -> !cell.soloOnly } }
            .sortedByDescending { it.first.priority }.toList()
    }
    Layout(
        modifier = Modifier.padding(horizontal = if (capsulePreview) 4.dp else 10.dp, vertical = if (capsulePreview) 3.dp else 6.dp),
        content = {
            PreviewCells(draft, assets, sibling = false, capsulePreview = capsulePreview)
            siblings.forEach { (item, icons) -> PreviewCells(item, icons, sibling = true, capsulePreview = capsulePreview) }
        },
    ) { children, constraints ->
        val gap = (if (capsulePreview) 4.dp else 10.dp).roundToPx()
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
private fun PreviewCells(
    item: IslandItemPayload,
    assets: Map<String, android.graphics.Bitmap>,
    sibling: Boolean,
    capsulePreview: Boolean,
) {
    val ink = Color.Black.takeIf { capsulePreview }
    val modifier = if (capsulePreview) {
        val override = item.accent?.let { Color(it).copy(alpha = 1f) }
        val fill = override?.let { if (it.luminance() < 0.5f) lerp(it, Color.White, 0.5f) else it }
            ?: IslandBridge.previewHostInfo?.let { Color(it.accent) }
            ?: MaterialTheme.colorScheme.primary
        (if (sibling) Modifier else Modifier.testTag("builder_preview_capsule_style"))
            .defaultMinSize(minWidth = 36.dp, minHeight = 24.dp)
            .clip(CircleShape).background(fill).padding(horizontal = 8.dp, vertical = 2.dp)
    } else Modifier
    Row(modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        item.compact.forEach { cell ->
            if (sibling && cell.soloOnly) return@forEach
            PreviewBitmap(cell.iconId?.let(assets::get), cell.tone, size = 20.dp, capsuleInk = ink)
            cell.text?.let {
                Text(it, if (sibling) Modifier else Modifier.weight(1f, fill = false),
                    color = ink ?: Color.Unspecified, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
