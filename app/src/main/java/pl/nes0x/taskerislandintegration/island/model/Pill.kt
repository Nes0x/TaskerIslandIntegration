package pl.nes0x.taskerislandintegration.island.model

import pl.nes0x.taskerislandintegration.configuration.Gesture
import pl.nes0x.taskerislandintegration.configuration.Gestures
import pl.nes0x.taskerislandintegration.configuration.ITEM_KEY_LIMIT
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.LONG_TEXT_LIMIT
import pl.nes0x.taskerislandintegration.configuration.PANEL_HEIGHT_DP
import pl.nes0x.taskerislandintegration.configuration.SHORT_TEXT_LIMIT
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.compactCellConfigurations
import pl.nes0x.taskerislandintegration.configuration.defaultPillIconTone
import pl.nes0x.taskerislandintegration.configuration.hasExpanded
import pl.nes0x.taskerislandintegration.configuration.integerOrNull
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.parseColorValue
import pl.nes0x.taskerislandintegration.configuration.stringValue

/** Immutable display values. Tasker variables and partial updates are resolved before publication. */
internal data class EntryIcon(val emoji: String, val image: String) {
    companion object {
        fun from(fields: IslandConfiguration, prefix: String = "") =
            EntryIcon(fields.stringValue("${prefix}emoji"), fields.stringValue("${prefix}icon_b64"))
    }
}

internal enum class Tone {
    ACCENT, ALERT, NONE;

    companion object {
        fun from(value: String?) = when (value?.lowercase()) {
            "alert" -> ALERT
            "none" -> NONE
            else -> ACCENT
        }
    }
}

internal data class PillCell(
    val key: String,
    val text: String?,
    val icon: EntryIcon?,
    val tone: Tone,
    val soloOnly: Boolean,
)

internal data class PillLine(val start: String, val end: String, val icon: EntryIcon, val tone: Tone)
internal data class ExpandedView(val heightDp: Int, val scrollable: Boolean)

internal class Pill private constructor(
    val key: String,
    val compactVisible: Boolean,
    val cells: List<PillCell>,
    val fallbackCells: List<PillCell>,
    val tone: Tone,
    val pinned: Boolean,
    val priority: Int,
    val priorityOverride: Int?,
    val line: PillLine?,
    val expanded: ExpandedView?,
    val accent: Int?,
    val dismissible: Boolean,
    val timeoutMs: Long?,
    private val gestures: Map<Gesture, String>,
) {
    fun action(gesture: Gesture): String? = when (gesture) {
        Gesture.DISMISS -> gestures[gesture].takeIf { dismissible }
        Gesture.TIMEOUT -> gestures[gesture]?.takeIf { timeoutMs != 0L && it.isNotBlank() }
        Gesture.CARD_TAP -> null
        else -> gestures[gesture] ?: Gestures.default(gesture, expanded != null)
    }

    class Builder(private val fields: IslandConfiguration) {
        private val key = fields.stringValue("key").take(ITEM_KEY_LIMIT)
        private val defaultTone = fields["tone"]
        private val textTone = fields["text_tone"] ?: defaultTone
        private val icon = EntryIcon.from(fields)

        // Keep both text slots until the renderer knows whether the optional image decoded.
        private fun standardCells() = buildList {
            val iconTone = fields["icon_tone"].orDefault { defaultPillIconTone(icon.image) }
            add(PillCell("$key.icon", null, icon, iconTone, fields.booleanValue("icon_solo_only")))
            fun text(name: String, tone: String?, solo: String) {
                val value = fields.stringValue(name).takeIf { it.isNotBlank() } ?: return
                add(PillCell("$key.$name", value.take(SHORT_TEXT_LIMIT), null, Tone.from(tone), fields.booleanValue(solo)))
            }
            text("text", textTone, "solo_only")
            text("text2", fields["text2_tone"] ?: textTone, "text2_solo_only")
        }

        private fun String?.orDefault(fallback: () -> String) = Tone.from(this?.takeIf { it.isNotBlank() } ?: fallback())

        private fun customCell(index: Int, cell: IslandConfiguration): PillCell {
            val suffix = cell.stringValue("key").trim().take(18)
            val text = cell.stringValue("text").take(SHORT_TEXT_LIMIT).takeIf { it.isNotBlank() }
            val image = EntryIcon.from(cell)
            val tone = (cell["tone"]?.takeIf { it.isNotBlank() } ?: defaultTone).orDefault {
                if (text == null) defaultPillIconTone(image.image) else "accent"
            }
            return PillCell(
                if (suffix.isBlank()) "$key.cell.$index" else "$key.key.$suffix",
                text, image, tone, cell.booleanValue("solo_only"),
            )
        }

        private fun line(): PillLine? {
            if (fields.isDisabled("line_visible")) return null
            return PillLine(
                fields.stringValue("line_start").ifBlank { fields.stringValue("text") }.take(LONG_TEXT_LIMIT),
                fields.stringValue("line_end").take(LONG_TEXT_LIMIT),
                EntryIcon.from(fields, "line_"),
                Tone.from(fields["line_tone"] ?: defaultTone),
            )
        }

        fun build() = Pill(
            key = key,
            compactVisible = !fields.isDisabled("compact_visible"),
            cells = fields.compactCellConfigurations()?.mapIndexed(::customCell).orEmpty(),
            fallbackCells = standardCells(),
            tone = Tone.from(defaultTone),
            pinned = fields["placement"].equals("pinned", ignoreCase = true),
            priority = fields.integerOrNull("priority") ?: 30,
            priorityOverride = fields.integerOrNull("priority_override"),
            line = line(),
            expanded = if (fields.hasExpanded()) ExpandedView(
                (fields.integerOrNull("exp_height") ?: 240).coerceIn(PANEL_HEIGHT_DP), fields.booleanValue("exp_scrollable"),
            ) else null,
            accent = parseColorValue(fields["accent"]),
            dismissible = fields.booleanValue("dismissible"),
            timeoutMs = fields["expanded_timeout_s"]?.trim()?.toLongOrNull()?.coerceIn(0L, 86_400L)?.times(1000L),
            gestures = Gesture.entries.mapNotNull { gesture -> fields[gesture.field]?.let { gesture to it } }.toMap(),
        )
    }
}
