package pl.nes0x.taskerislandintegration.builder.preview

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.island.sdk.IslandCellPayload
import com.sameerasw.island.sdk.IslandItemPayload
import com.sameerasw.island.sdk.IslandLinePayload
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewTarget

private val previewCapsuleMinWidth = 48.dp
private val previewCapsuleGap = 6.dp

internal typealias PreviewCompactTarget = IslandPreviewTarget

@Composable
internal fun ItemPreview(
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

    // Only the editable draft needs a placeholder. It has no gesture or saved identity.
    val emptyDraft = !configuration.isDisabled("compact_visible") && !item.compactVisible && line == null
    if (emptyDraft) {
        val placeholder = item.copy(compact = listOf(IslandCellPayload(key = "draft", text = "•")))
        PillThumbnail(configuration, placeholder, assets, capsulePreview = capsulePreview)
    }
    if (item.compactVisible) PillThumbnail(configuration, item, assets, capsulePreview = capsulePreview, onGesture = onGesture)
    if (line != null) {
        if (!compact) HostTranslatableText(R.string.line_preview_label, style = MaterialTheme.typography.labelSmall)
        LineThumbnail(line, assets, compact, onGesture = onGesture)
    } else if (compact && !item.compactVisible && !emptyDraft) {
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
        val label = stringResource(target.labelResource)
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
