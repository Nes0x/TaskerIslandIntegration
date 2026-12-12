package pl.nes0x.taskerislandintergration

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.sameerasw.island.sdk.*

/** Spec (mapa tekstów) -> payloady SDK. Czysta zamiana danych, bez efektów ubocznych. */
object Payloads {
    private fun tone(s: String?) = when (s?.lowercase()) {
        "alert" -> IslandTone.ALERT
        "none" -> IslandTone.NONE
        else -> IslandTone.ACCENT
    }

    // A fully populated feed can send 32 assets in one Binder transaction.
    private const val ICON_SIZE = 64

    private fun bitmap(emoji: String, b64: String): Bitmap? {
        decodeEmbeddedImage(b64, ICON_SIZE)?.let { return it }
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

    fun item(spec: Spec, assets: MutableMap<String, Bitmap>, allowOpen: Boolean = false, reportDismiss: Boolean = false): IslandItemPayload {
        val k = spec.s("key").take(40)
        val iid = bitmap(spec.s("emoji"), spec.s("icon_b64"))?.let { assets["i.$k"] = it; "i.$k" }
        val cells = mutableListOf<IslandCellPayload>()
        if (iid != null) cells += IslandCellPayload(key = "$k.icon", iconId = iid, tone = tone(spec["icon_tone"] ?: "none"), soloOnly = spec.b("icon_solo_only"))
        if (spec.s("text").isNotBlank()) cells += IslandCellPayload(key = "$k.text", text = spec.s("text").take(32), tone = tone(spec["text_tone"] ?: spec["tone"]), soloOnly = spec.b("solo_only"))
        if (spec.s("text2").isNotBlank()) cells += IslandCellPayload(
            key = "$k.text2",
            text = spec.s("text2").take(32),
            tone = tone(spec["text2_tone"] ?: spec["text_tone"] ?: spec["tone"]),
            soloOnly = spec.b("text2_solo_only"),
        )
        if (cells.isEmpty()) cells += IslandCellPayload(key = "$k.text", text = "•", tone = tone(spec["tone"]))
        val customCells = spec.compactCellSpecs()?.mapIndexedNotNull { index, cell ->
            val icon = bitmap(cell.s("emoji"), cell.s("icon_b64"))?.let {
                val assetKey = "cell.$k.$index"
                assets[assetKey] = it
                assetKey
            }
            val text = cell.s("text").take(32).takeIf { it.isNotBlank() }
            if (icon == null && text == null) return@mapIndexedNotNull null
            val suffix = cell.s("key").trim().take(18)
            IslandCellPayload(
                key = if (suffix.isBlank()) "$k.cell.$index" else "$k.key.$suffix",
                text = text,
                iconId = icon,
                tone = tone(cell["tone"] ?: spec["tone"] ?: if (text == null) "none" else "accent"),
                soloOnly = cell.b("solo_only"),
            )
        }.orEmpty()

        val start = spec.s("line_start").ifBlank { spec.s("text") }
        val lineIcon = bitmap(spec.s("line_emoji"), spec.s("line_icon_b64"))?.let { assets["l.$k"] = it; "l.$k" } ?: iid
        val expandable = spec.hasExpanded()
        val expandedTimeoutMs = spec["expanded_timeout_s"]?.trim()?.toLongOrNull()
            ?.coerceIn(0L, 86_400L)?.times(1000L)

        // Każdy gest ma jawną akcję. Nic nie zostaje "domyślne po stronie hosta" (poza tapem w rozwijalnym elemencie).
        fun list(g: Gesture) = spec[g.field] ?: Gestures.default(g, expandable)

        return IslandItemPayload(
            key = k,
            compact = customCells.ifEmpty { cells.take(2) },
            compactVisible = spec["compact_visible"]?.lowercase() != "false",
            placement = if (spec["placement"]?.lowercase() == "pinned") IslandPlacement.PINNED else IslandPlacement.DYNAMIC,
            priority = spec.i("priority") ?: 30,
            priorityOverride = spec.i("priority_override"),
            line = if (spec["line_visible"]?.equals("false", true) == true) null else
                IslandLinePayload(start.take(120), spec.s("line_end").take(120), iconId = lineIcon, tone = tone(spec["line_tone"] ?: spec["tone"])),
            expanded = if (expandable) IslandExpandedPayload(
                heightDp = (spec.i("exp_height") ?: 240).coerceIn(80, 640),
                scrollable = spec.b("exp_scrollable"),
            ) else null,
            accent = colorInt(spec["accent"]),
            dismissible = spec.b("dismissible"),
            expandedTimeoutMs = expandedTimeoutMs,
            onExpandedTimeout = spec.s("on_timeout")
                .takeIf { it.isNotBlank() && expandedTimeoutMs != 0L }
                ?.let { Gestures.hostAction(it, k, Gesture.TIMEOUT, allowOpen) },
            interactions = IslandInteractionsPayload(
                onTap = Gestures.hostAction(list(Gesture.TAP), k, Gesture.TAP, allowOpen),
                onLongPress = Gestures.hostAction(list(Gesture.LONG_PRESS), k, Gesture.LONG_PRESS, allowOpen),
                onExpandedTap = Gestures.hostAction(list(Gesture.EXPANDED_TAP), k, Gesture.EXPANDED_TAP, allowOpen),
                onOpen = Gestures.hostAction(list(Gesture.OPEN), k, Gesture.OPEN, allowOpen),
                onDismiss = if (spec.b("dismissible")) {
                    spec["on_dismiss"]?.let { Gestures.hostAction(it, k, Gesture.DISMISS, allowOpen) }
                        ?: if (reportDismiss) Gestures.hostAction("callback", k, Gesture.DISMISS) else null
                } else null,
            ),
        )
    }

    fun brief(spec: Spec, assets: MutableMap<String, Bitmap>): BriefCardPayload {
        val k = spec.s("key").take(40)
        val iid = bitmap(spec.s("emoji"), spec.s("icon_b64"))?.let { assets["b.$k"] = it; "b.$k" }
        val tid = bitmap(spec.s("trailing_emoji"), spec.s("trailing_icon_b64"))?.let { assets["bt.$k"] = it; "bt.$k" }
        return BriefCardPayload(
            key = k,
            // host i tak przycina tytuł karty do 32 znaków, a tekst z prawej do 16
            title = spec.s("title").ifBlank { spec.s("text") }.take(32),
            subtitle = spec.s("subtitle").take(120),
            iconId = iid,
            tone = tone(spec["tone"]),
            trailingIconId = tid,
            trailingText = spec.s("trailing_text").take(16).ifBlank { null },
            trailingTone = tone(spec["trailing_tone"] ?: spec["tone"]),
            // Strona domyślnie zawsze jest: tap w kartę otwiera stronę, a nie aplikację. Wyłączasz przez page:false.
            pageHeightDp = if (!spec.hasBriefPage()) null
                else (spec.i("page_height") ?: spec.i("exp_height") ?: (if (spec.hasExpanded()) 240 else 96)).coerceIn(80, 640),
        )
    }

    fun option(spec: Spec) = IslandOptionPayload(
        key = spec.s("key").take(64),
        title = spec.s("title").ifBlank { spec.s("text") }.ifBlank { spec.s("key") }.take(48),
        checked = spec.b("checked"),
    )

    fun attachment(spec: Spec) = IslandAttachmentPayload(
        key = spec.s("key").take(40),
        anchor = IslandAnchor.MEDIA,
        matchTitle = spec["match_title"],
        heightDp = (spec.i("exp_height") ?: 72).coerceIn(40, 240),
        beatMs = spec.s("beat_ms").toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(250f, 2000f),
        beatOffsetMs = spec.s("beat_offset_ms").toFloatOrNull()?.takeIf { it.isFinite() },
        movingLights = spec["moving_lights"]?.lowercase() != "false",
    )
}
