package pl.nes0x.taskerislandintegration.builder.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.island.sdk.IslandItemPayload
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.entryLimits
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.targetKey
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.storage.IslandStore

// Keep the draft first. Essentials can additionally apply a user order that the SDK does not expose.
internal fun previewSiblings(entries: List<IslandConfiguration>, draftKey: String, now: Long) =
    entries.asSequence()
        .filter { targetKey(it) != draftKey && IslandEntries.isLive(it, now) && !it.isDisabled("compact_visible") }
        .map { fields ->
            val icons = mutableMapOf<String, android.graphics.Bitmap>()
            HostPayloadFactory.item(fields, icons) to icons
        }
        .filter { (item, _) -> item.compactVisible && item.compact.any { !it.soloOnly } }
        .sortedBy { (item, _) -> (item.priorityOverride ?: item.priority).coerceIn(11, 100) }
        .take(entryLimits.getValue(CardKind.ITEM.wire) - 1)
        .toList()

/** Measure the draft first. A saved pill joins the strip only when its whole row fits. */
@Composable
internal fun PreviewStrip(
    configuration: IslandConfiguration,
    draft: IslandItemPayload,
    assets: Map<String, android.graphics.Bitmap>,
    capsulePreview: Boolean,
) {
    val context = LocalContext.current
    val draftKey = targetKey(configuration)
    val siblings = remember(IslandBridge.version, draftKey) {
        previewSiblings(IslandStore.load(context, CardKind.ITEM.wire), draftKey, System.currentTimeMillis())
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
