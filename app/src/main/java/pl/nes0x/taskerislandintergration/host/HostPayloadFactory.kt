package pl.nes0x.taskerislandintergration

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.sameerasw.island.sdk.*

/** IslandConfiguration (mapa tekstów) -> payloady SDK. Czysta zamiana danych, bez efektów ubocznych. */
object HostPayloadFactory {
    private fun tone(toneName: String?) = when (toneName?.lowercase()) {
        "alert" -> IslandTone.ALERT
        "none" -> IslandTone.NONE
        else -> IslandTone.ACCENT
    }

    // A fully populated feed can send 32 assets in one Binder transaction.
    private const val ICON_SIZE = 64

    private fun bitmap(emoji: String, base64Image: String): Bitmap? {
        decodeEmbeddedImage(base64Image, ICON_SIZE)?.let { return it }
        if (emoji.isBlank()) return null
        val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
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

    fun item(configuration: IslandConfiguration, assets: MutableMap<String, Bitmap>, allowOpen: Boolean = false, reportDismiss: Boolean = false): IslandItemPayload {
        val entryKey = configuration.stringValue("key").take(40)
        val iconIdentifier = bitmap(configuration.stringValue("emoji"), configuration.stringValue("icon_b64"))?.let { assets["i.$entryKey"] = it; "i.$entryKey" }
        val cells = mutableListOf<IslandCellPayload>()
        if (iconIdentifier != null) cells += IslandCellPayload(key = "$entryKey.icon", iconId = iconIdentifier, tone = tone(configuration["icon_tone"] ?: "none"), soloOnly = configuration.booleanValue("icon_solo_only"))
        if (configuration.stringValue("text").isNotBlank()) cells += IslandCellPayload(key = "$entryKey.text", text = configuration.stringValue("text").take(32), tone = tone(configuration["text_tone"] ?: configuration["tone"]), soloOnly = configuration.booleanValue("solo_only"))
        if (configuration.stringValue("text2").isNotBlank()) cells += IslandCellPayload(
            key = "$entryKey.text2",
            text = configuration.stringValue("text2").take(32),
            tone = tone(configuration["text2_tone"] ?: configuration["text_tone"] ?: configuration["tone"]),
            soloOnly = configuration.booleanValue("text2_solo_only"),
        )
        if (cells.isEmpty()) cells += IslandCellPayload(key = "$entryKey.text", text = "•", tone = tone(configuration["tone"]))
        val customCells = configuration.compactCellConfigurations()?.mapIndexedNotNull { index, cell ->
            val icon = bitmap(cell.stringValue("emoji"), cell.stringValue("icon_b64"))?.let {
                val assetKey = "cell.$entryKey.$index"
                assets[assetKey] = it
                assetKey
            }
            val text = cell.stringValue("text").take(32).takeIf { it.isNotBlank() }
            if (icon == null && text == null) return@mapIndexedNotNull null
            val suffix = cell.stringValue("key").trim().take(18)
            IslandCellPayload(
                key = if (suffix.isBlank()) "$entryKey.cell.$index" else "$entryKey.key.$suffix",
                text = text,
                iconId = icon,
                tone = tone(cell["tone"] ?: configuration["tone"] ?: if (text == null) "none" else "accent"),
                soloOnly = cell.booleanValue("solo_only"),
            )
        }.orEmpty()

        val start = configuration.stringValue("line_start").ifBlank { configuration.stringValue("text") }
        val lineIcon = bitmap(configuration.stringValue("line_emoji"), configuration.stringValue("line_icon_b64"))?.let { assets["l.$entryKey"] = it; "l.$entryKey" } ?: iconIdentifier
        val expandable = configuration.hasExpanded()
        val expandedTimeoutMilliseconds = configuration["expanded_timeout_s"]?.trim()?.toLongOrNull()
            ?.coerceIn(0L, 86_400L)?.times(1000L)

        // Każdy gest ma jawną akcję. Nic nie zostaje "domyślne po stronie hosta" (poza tapem w rozwijalnym elemencie).
        fun actionsForGesture(gesture: Gesture) = configuration[gesture.field] ?: Gestures.default(gesture, expandable)

        return IslandItemPayload(
            key = entryKey,
            compact = customCells.ifEmpty { cells.take(2) },
            compactVisible = configuration["compact_visible"]?.lowercase() != "false",
            placement = if (configuration["placement"]?.lowercase() == "pinned") IslandPlacement.PINNED else IslandPlacement.DYNAMIC,
            priority = configuration.integerOrNull("priority") ?: 30,
            priorityOverride = configuration.integerOrNull("priority_override"),
            line = if (configuration["line_visible"]?.equals("false", true) == true) null else
                IslandLinePayload(start.take(120), configuration.stringValue("line_end").take(120), iconId = lineIcon, tone = tone(configuration["line_tone"] ?: configuration["tone"])),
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

    fun brief(configuration: IslandConfiguration, assets: MutableMap<String, Bitmap>): BriefCardPayload {
        val entryKey = configuration.stringValue("key").take(40)
        val iconIdentifier = bitmap(configuration.stringValue("emoji"), configuration.stringValue("icon_b64"))?.let { assets["b.$entryKey"] = it; "b.$entryKey" }
        val trailingIconIdentifier = bitmap(configuration.stringValue("trailing_emoji"), configuration.stringValue("trailing_icon_b64"))?.let { assets["bt.$entryKey"] = it; "bt.$entryKey" }
        return BriefCardPayload(
            key = entryKey,
            // host i tak przycina tytuł karty do 32 znaków, a tekst z prawej do 16
            title = configuration.stringValue("title").ifBlank { configuration.stringValue("text") }.take(32),
            subtitle = configuration.stringValue("subtitle").take(120),
            iconId = iconIdentifier,
            tone = tone(configuration["tone"]),
            trailingIconId = trailingIconIdentifier,
            trailingText = configuration.stringValue("trailing_text").take(16).ifBlank { null },
            trailingTone = tone(configuration["trailing_tone"] ?: configuration["tone"]),
            // Strona domyślnie zawsze jest: tap w kartę otwiera stronę, a nie aplikację. Wyłączasz przez page:false.
            pageHeightDp = if (!configuration.hasBriefPage()) null
                else (configuration.integerOrNull("page_height") ?: configuration.integerOrNull("exp_height") ?: (if (configuration.hasExpanded()) 240 else 96)).coerceIn(80, 640),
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
        matchTitle = configuration["match_title"],
        heightDp = (configuration.integerOrNull("exp_height") ?: 72).coerceIn(40, 240),
        beatMs = configuration.stringValue("beat_ms").toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(250f, 2000f),
        beatOffsetMs = configuration.stringValue("beat_offset_ms").toFloatOrNull()?.takeIf { it.isFinite() },
        movingLights = configuration["moving_lights"]?.lowercase() != "false",
    )
}
