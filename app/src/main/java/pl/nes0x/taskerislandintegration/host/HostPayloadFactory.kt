package pl.nes0x.taskerislandintegration.host

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import com.sameerasw.island.sdk.*
import pl.nes0x.taskerislandintegration.configuration.Gesture
import pl.nes0x.taskerislandintegration.configuration.Gestures
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.island.model.BriefCard
import pl.nes0x.taskerislandintegration.island.model.EntryIcon
import pl.nes0x.taskerislandintegration.island.model.IslandOption
import pl.nes0x.taskerislandintegration.island.model.MediaAttachment
import pl.nes0x.taskerislandintegration.island.model.Pill
import pl.nes0x.taskerislandintegration.island.model.PillCell
import pl.nes0x.taskerislandintegration.island.model.Tone
import pl.nes0x.taskerislandintegration.surface.decodeEmbeddedImage

/** SDK mapping shared by local previews and the Binder publisher. */
object HostPayloadFactory {

    // The full feed is sent in one Binder transaction.
    private const val ICON_SIZE = 64

    internal fun iconBitmap(emoji: String, base64Image: String): Bitmap? {
        decodeEmbeddedImage(base64Image, ICON_SIZE)?.let { return it }
        if (emoji.isBlank()) return null
        val bitmap = createBitmap(ICON_SIZE, ICON_SIZE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 46f
            textAlign = Paint.Align.CENTER
        }
        val label = emoji.take(64)
        val width = paint.measureText(label)
        if (width > ICON_SIZE) paint.textSize *= ICON_SIZE / width
        val center = ICON_SIZE / 2f
        Canvas(bitmap).drawText(label, center, center - (paint.descent() + paint.ascent()) / 2, paint)
        return bitmap
    }

    private val Tone.sdkValue get() = when (this) {
        Tone.ALERT -> IslandTone.ALERT
        Tone.NONE -> IslandTone.NONE
        Tone.ACCENT -> IslandTone.ACCENT
    }

    private fun MutableMap<String, Bitmap>.addIcon(id: String, icon: EntryIcon?): String? {
        icon ?: return null
        val image = iconBitmap(icon.emoji, icon.image) ?: return null
        put(id, image)
        return id
    }

    private fun PillCell.payload(iconId: String?): IslandCellPayload? {
        if (iconId == null && text == null) return null
        return IslandCellPayload(key = key, text = text, iconId = iconId, tone = tone.sdkValue, soloOnly = soloOnly)
    }

    private fun Pill.interactions(allowOpen: Boolean, reportDismiss: Boolean): IslandInteractionsPayload {
        fun actionFor(gesture: Gesture) = action(gesture)?.let { Gestures.hostAction(it, key, gesture, allowOpen) }
        val fallback = dismissible && reportDismiss && action(Gesture.DISMISS) == null
        return IslandInteractionsPayload(
            onTap = actionFor(Gesture.TAP),
            onLongPress = actionFor(Gesture.LONG_PRESS),
            onExpandedTap = actionFor(Gesture.EXPANDED_TAP),
            onOpen = actionFor(Gesture.OPEN),
            onDismiss = if (fallback) Gestures.hostAction("callback", key, Gesture.DISMISS) else actionFor(Gesture.DISMISS),
        )
    }

    fun item(
        configuration: IslandConfiguration,
        assets: MutableMap<String, Bitmap>,
        allowOpen: Boolean = false,
        reportDismiss: Boolean = false,
    ): IslandItemPayload = with(Pill.Builder(configuration).build()) {
        // The line may inherit the standard icon even with a custom compact layout.
        val iconId by lazy(LazyThreadSafetyMode.NONE) { assets.addIcon("i.$key", fallbackCells.first().icon) }
        val compact = cells.mapIndexedNotNull { index, cell ->
            cell.payload(assets.addIcon("cell.$key.$index", cell.icon))
        }.ifEmpty {
            fallbackCells.mapNotNull { it.payload(if (it.icon != null) iconId else null) }.take(2)
        }.ifEmpty {
            listOf(IslandCellPayload(key = "$key.text", text = "•", tone = tone.sdkValue))
        }
        IslandItemPayload(
            key = key,
            compact = compact,
            compactVisible = compactVisible,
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
            expandedTimeoutMs = timeoutMs,
            onExpandedTimeout = action(Gesture.TIMEOUT)?.let { Gestures.hostAction(it, key, Gesture.TIMEOUT, allowOpen) },
            interactions = interactions(allowOpen, reportDismiss),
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
