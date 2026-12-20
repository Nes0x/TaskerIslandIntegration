package pl.nes0x.taskerislandintegration

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import com.sameerasw.island.sdk.*

/** IslandConfiguration (mapa tekstów) -> payloady SDK. Czysta zamiana danych, bez efektów ubocznych. */
object HostPayloadFactory {
    private fun tone(toneName: String?) = when (toneName?.lowercase()) {
        "alert" -> IslandTone.ALERT
        "none" -> IslandTone.NONE
        else -> IslandTone.ACCENT
    }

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

    private fun MutableMap<String, Bitmap>.addIcon(
        id: String, configuration: IslandConfiguration, prefix: String = "",
    ): String? {
        val image = iconBitmap(configuration.stringValue("${prefix}emoji"), configuration.stringValue("${prefix}icon_b64"))
            ?: return null
        put(id, image)
        return id
    }

    private fun standardCells(
        configuration: IslandConfiguration, key: String, iconId: String?,
    ): List<IslandCellPayload> = buildList(2) {
        if (iconId != null) add(IslandCellPayload(
            key = "$key.icon", iconId = iconId, tone = tone(configuration["icon_tone"]?.takeIf { it.isNotBlank() } ?: defaultPillIconTone(configuration.stringValue("icon_b64"))),
            soloOnly = configuration.booleanValue("icon_solo_only"),
        ))
        val textTone = configuration["text_tone"] ?: configuration["tone"]
        val first = configuration.stringValue("text")
        if (first.isNotBlank()) add(IslandCellPayload(
            key = "$key.text", text = first.take(32), tone = tone(textTone),
            soloOnly = configuration.booleanValue("solo_only"),
        ))
        val second = configuration.stringValue("text2")
        if (size < 2 && second.isNotBlank()) add(IslandCellPayload(
            key = "$key.text2", text = second.take(32), tone = tone(configuration["text2_tone"] ?: textTone),
            soloOnly = configuration.booleanValue("text2_solo_only"),
        ))
        if (isEmpty()) add(IslandCellPayload(key = "$key.text", text = "•", tone = tone(configuration["tone"])))
    }

    fun item(configuration: IslandConfiguration, assets: MutableMap<String, Bitmap>, allowOpen: Boolean = false, reportDismiss: Boolean = false): IslandItemPayload {
        val entryKey = configuration.stringValue("key").take(40)
        // A custom layout may still inherit the standard icon for its line.
        val iconIdentifier by lazy(LazyThreadSafetyMode.NONE) {
            assets.addIcon("i.$entryKey", configuration)
        }
        val customCells = configuration.compactCellConfigurations()?.mapIndexedNotNull { index, cell ->
            val icon = assets.addIcon("cell.$entryKey.$index", cell)
            val text = cell.stringValue("text").take(32).takeIf { it.isNotBlank() }
            if (icon == null && text == null) return@mapIndexedNotNull null
            val suffix = cell.stringValue("key").trim().take(18)
            IslandCellPayload(
                key = if (suffix.isBlank()) "$entryKey.cell.$index" else "$entryKey.key.$suffix",
                text = text,
                iconId = icon,
                tone = tone(cell["tone"]?.takeIf { it.isNotBlank() } ?: configuration["tone"]?.takeIf { it.isNotBlank() }
                    ?: if (text == null) defaultPillIconTone(cell.stringValue("icon_b64")) else "accent"),
                soloOnly = cell.booleanValue("solo_only"),
            )
        }.orEmpty()

        val compact = customCells.ifEmpty { standardCells(configuration, entryKey, iconIdentifier) }
        val line = if (configuration.isDisabled("line_visible")) null else IslandLinePayload(
            start = configuration.stringValue("line_start").ifBlank { configuration.stringValue("text") }.take(120),
            end = configuration.stringValue("line_end").take(120),
            iconId = assets.addIcon("l.$entryKey", configuration, "line_") ?: iconIdentifier,
            tone = tone(configuration["line_tone"] ?: configuration["tone"]),
        )
        val expandable = configuration.hasExpanded()
        val expandedTimeoutMilliseconds = configuration["expanded_timeout_s"]?.trim()?.toLongOrNull()
            ?.coerceIn(0L, 86_400L)?.times(1000L)

        // Każdy gest ma jawną akcję. Nic nie zostaje "domyślne po stronie hosta" (poza tapem w rozwijalnym elemencie).
        fun actionsForGesture(gesture: Gesture) = configuration[gesture.field] ?: Gestures.default(gesture, expandable)

        return IslandItemPayload(
            key = entryKey,
            compact = compact,
            compactVisible = configuration["compact_visible"]?.lowercase() != "false",
            placement = if (configuration["placement"]?.lowercase() == "pinned") IslandPlacement.PINNED else IslandPlacement.DYNAMIC,
            priority = configuration.integerOrNull("priority") ?: 30,
            priorityOverride = configuration.integerOrNull("priority_override"),
            line = line,
            expanded = if (expandable) IslandExpandedPayload(
                heightDp = (configuration.integerOrNull("exp_height") ?: 240).coerceIn(80, 640),
                scrollable = configuration.booleanValue("exp_scrollable"),
            ) else null,
            accent = parseColorValue(configuration["accent"]),
            dismissible = configuration.booleanValue("dismissible"),
            expandedTimeoutMs = expandedTimeoutMilliseconds,
            onExpandedTimeout = configuration.stringValue("on_timeout")
                .takeIf { it.isNotBlank() && expandedTimeoutMilliseconds != 0L }
                ?.let { Gestures.hostAction(it, entryKey, Gesture.TIMEOUT, allowOpen) },
            interactions = IslandInteractionsPayload(
                onTap = Gestures.hostAction(actionsForGesture(Gesture.TAP), entryKey, Gesture.TAP, allowOpen),
                onLongPress = Gestures.hostAction(actionsForGesture(Gesture.LONG_PRESS), entryKey, Gesture.LONG_PRESS, allowOpen),
                onExpandedTap = Gestures.hostAction(actionsForGesture(Gesture.EXPANDED_TAP), entryKey, Gesture.EXPANDED_TAP, allowOpen),
                onOpen = Gestures.hostAction(actionsForGesture(Gesture.OPEN), entryKey, Gesture.OPEN, allowOpen),
                onDismiss = if (configuration.booleanValue("dismissible")) {
                    configuration["on_dismiss"]?.let { Gestures.hostAction(it, entryKey, Gesture.DISMISS, allowOpen) }
                        ?: if (reportDismiss) Gestures.hostAction("callback", entryKey, Gesture.DISMISS) else null
                } else null,
            ),
        )
    }

    fun brief(
        configuration: IslandConfiguration,
        assets: MutableMap<String, Bitmap>,
        supportsCardShapes: Boolean = false,
        allowOpen: Boolean = false,
    ): BriefCardPayload {
        val entryKey = configuration.stringValue("key").take(40)
        val shape = if (supportsCardShapes) briefCardShape(configuration.stringValue("shape")) else IslandCardShape.WIDE
        return BriefCardPayload(
            key = entryKey,
            // host i tak przycina tytuł karty do 32 znaków, a tekst z prawej do 16
            title = configuration.stringValue("title").ifBlank { configuration.stringValue("text") }.take(32),
            subtitle = configuration.stringValue("subtitle").take(120),
            iconId = assets.addIcon("b.$entryKey", configuration),
            tone = tone(configuration["tone"]),
            trailingIconId = assets.addIcon("bt.$entryKey", configuration, "trailing_"),
            trailingText = configuration.stringValue("trailing_text").take(16).ifBlank { null },
            trailingTone = tone(configuration["trailing_tone"] ?: configuration["tone"]),
            // Strona domyślnie zawsze jest: tap w kartę otwiera stronę, a nie aplikację. Wyłączasz przez page:false.
            pageHeightDp = if (!configuration.hasBriefPage()) null
                else (configuration.integerOrNull("page_height") ?: configuration.integerOrNull("exp_height") ?: (if (configuration.hasExpanded()) 240 else 96)).coerceIn(80, 640),
            shape = shape,
            drawsContent = supportsCardShapes && configuration.booleanValue("draws_content"),
            onTap = if (supportsCardShapes) {
                configuration.stringValue("card_tap").takeIf { it.isNotBlank() }
                    ?.let { Gestures.hostAction(it, entryKey, Gesture.CARD_TAP, allowOpen) }
            } else null,
        )
    }

    fun option(configuration: IslandConfiguration) = IslandOptionPayload(
        key = configuration.stringValue("key").take(64),
        title = configuration.stringValue("title").ifBlank { configuration.stringValue("text") }.ifBlank { configuration.stringValue("key") }.take(48),
        checked = configuration.booleanValue("checked"),
    )

    fun attachment(configuration: IslandConfiguration) = IslandAttachmentPayload(
        key = configuration.stringValue("key").take(40),
        anchor = IslandAnchor.MEDIA,
        matchTitle = configuration["match_title"]?.take(120),
        heightDp = (configuration.integerOrNull("exp_height") ?: 72).coerceIn(40, 240),
        beatMs = configuration.stringValue("beat_ms").toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(250f, 2000f),
        beatOffsetMs = configuration.stringValue("beat_offset_ms").toFloatOrNull()?.takeIf { it.isFinite() },
        movingLights = configuration["moving_lights"]?.lowercase() != "false",
    )
}
