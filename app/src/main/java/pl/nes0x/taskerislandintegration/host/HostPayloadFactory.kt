package pl.nes0x.taskerislandintegration.host

import android.graphics.Bitmap
import com.sameerasw.island.sdk.*
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.Gestures
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.ui.renderEntryIcon
import pl.nes0x.islandkit.cards.model.BriefCard
import pl.nes0x.islandkit.cards.model.EntryIcon
import pl.nes0x.islandkit.cards.model.IslandOption
import pl.nes0x.islandkit.cards.model.MediaAttachment
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.islandkit.cards.model.resolveCompactCells
import pl.nes0x.islandkit.cards.model.Tone

/** SDK mapping shared by local previews and the Binder publisher. */
object HostPayloadFactory {

    private val Tone.sdkValue get() = when (this) {
        Tone.ALERT -> IslandTone.ALERT
        Tone.NONE -> IslandTone.NONE
        Tone.ACCENT -> IslandTone.ACCENT
    }

    private fun MutableMap<String, Bitmap>.addIcon(id: String, icon: EntryIcon?): String? {
        icon ?: return null
        val image = renderEntryIcon(icon.emoji, icon.image) ?: return null
        put(id, image)
        return id
    }

    private fun Pill.interactions(allowOpen: Boolean): IslandInteractionsPayload {
        fun actionFor(gesture: Gesture) = action(gesture)?.let { Gestures.hostAction(it, key, gesture, allowOpen) }
        return IslandInteractionsPayload(
            onTap = actionFor(Gesture.TAP),
            onLongPress = actionFor(Gesture.LONG_PRESS),
            onExpandedTap = actionFor(Gesture.EXPANDED_TAP),
            onOpen = actionFor(Gesture.OPEN),
        )
    }

    fun item(
        configuration: IslandConfiguration,
        assets: MutableMap<String, Bitmap>,
        allowOpen: Boolean = false,
    ): IslandItemPayload = with(Pill.Builder(configuration - extendedFields).build()) {
        // The line may inherit the standard icon even with a custom compact layout.
        val iconId by lazy(LazyThreadSafetyMode.NONE) { assets.addIcon("i.$key", fallbackCells.first().icon) }
        val compact = resolveCompactCells { icon, index ->
            if (index == null) iconId else assets.addIcon("cell.$key.$index", icon)
        }.map { (cell, id) ->
            IslandCellPayload(key = cell.key, text = cell.text, iconId = id, tone = cell.tone.sdkValue, soloOnly = cell.soloOnly)
        }
        IslandItemPayload(
            key = key,
            // Essentials requires a nonempty list even for a line or expanded view only.
            compact = compact.ifEmpty { listOf(IslandCellPayload(key = "$key.text")) },
            compactVisible = compactVisible && compact.isNotEmpty(),
            placement = if (pinned) IslandPlacement.PINNED else IslandPlacement.DYNAMIC,
            priority = priority,
            priorityOverride = priorityOverride,
            line = line?.let {
                IslandLinePayload(
                    start = it.start, end = it.end, tone = it.tone.sdkValue,
                    iconId = assets.addIcon("l.$key", it.icon) ?: iconId,
                )
            },
            expanded = expanded?.let { IslandExpandedPayload(heightDp = it.heightDp, scrollable = it.scrollable) },
            accent = accent,
            dismissible = dismissible,
            interactions = interactions(allowOpen),
        )
    }

    fun brief(
        configuration: IslandConfiguration,
        assets: MutableMap<String, Bitmap>,
        supportsCardShapes: Boolean = false,
        allowOpen: Boolean = false,
    ): BriefCardPayload = with(BriefCard(configuration)) {
        BriefCardPayload(
            key = key,
            title = title,
            subtitle = subtitle,
            iconId = assets.addIcon("b.$key", icon),
            tone = tone.sdkValue,
            trailingIconId = assets.addIcon("bt.$key", trailingIcon),
            trailingText = trailingText,
            trailingTone = trailingTone.sdkValue,
            pageHeightDp = pageHeightDp,
            shape = if (supportsCardShapes) shape else IslandCardShape.WIDE,
            drawsContent = supportsCardShapes && drawsContent,
            onTap = tap?.takeIf { supportsCardShapes }?.let { Gestures.hostAction(it, key, Gesture.CARD_TAP, allowOpen) },
        )
    }

    fun option(configuration: IslandConfiguration) = with(IslandOption(configuration)) {
        IslandOptionPayload(key = key, title = title, checked = checked)
    }

    fun attachment(configuration: IslandConfiguration) = with(MediaAttachment(configuration)) {
        IslandAttachmentPayload(
            key = key, anchor = IslandAnchor.MEDIA, matchTitle = matchTitle, heightDp = heightDp,
            beatMs = beatMs, beatOffsetMs = beatOffsetMs, movingLights = movingLights,
        )
    }
}
