package pl.nes0x.taskerislandintegration

internal class BriefCard(fields: IslandConfiguration) {
    val key = fields.stringValue("key").take(ITEM_KEY_LIMIT)
    val title = fields.builderFieldValue("brief", "title").take(32)
    val subtitle = fields.stringValue("subtitle").take(120)
    val icon = EntryIcon.from(fields)
    val tone = Tone.from(fields["tone"])
    val trailingIcon = EntryIcon.from(fields, "trailing_")
    val trailingText = fields.stringValue("trailing_text").take(16).ifBlank { null }
    val trailingTone = Tone.from(fields["trailing_tone"] ?: fields["tone"])
    val shape = briefCardShape(fields.stringValue("shape"))
    val drawsContent = fields.booleanValue("draws_content")
    val tap = fields["card_tap"]?.takeIf { it.isNotBlank() }
    val pageHeightDp = if (!fields.hasBriefPage()) null else {
        val defaultHeight = if (fields.hasExpanded()) 240 else 96
        (fields.integerOrNull("page_height") ?: fields.integerOrNull("exp_height") ?: defaultHeight).coerceIn(80, 640)
    }
}

internal class MediaAttachment(fields: IslandConfiguration) {
    val key = fields.stringValue("key").take(ITEM_KEY_LIMIT)
    val matchTitle = fields["match_title"]?.take(120)
    val heightDp = (fields.integerOrNull("exp_height") ?: 72).coerceIn(40, 240)
    val beatMs = fields.finite("beat_ms")?.coerceIn(250f, 2000f)
    val beatOffsetMs = fields.finite("beat_offset_ms")
    val movingLights = !fields.isDisabled("moving_lights")

    private fun IslandConfiguration.finite(name: String) = this[name]?.toFloatOrNull()?.takeIf { it.isFinite() }
}

internal class IslandOption(fields: IslandConfiguration) {
    val key = fields.stringValue("key").take(64)
    val title = fields.builderFieldValue("option", "title").ifBlank { fields.stringValue("key") }.take(48)
    val checked = fields.booleanValue("checked")
}
