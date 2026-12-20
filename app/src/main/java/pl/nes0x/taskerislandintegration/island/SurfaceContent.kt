package pl.nes0x.taskerislandintegration

/** Shared content for expanded pills, Brief pages, custom cards and media attachments. */
internal class SurfaceContent(fields: IslandConfiguration, showHeader: Boolean) {
    val title = fields.stringValue("exp_title").ifBlank {
        if (showHeader) fields.stringValue("title").ifBlank { fields.stringValue("text") } else ""
    }
    val body = fields.stringValue("exp_body").ifBlank { if (showHeader) fields.stringValue("subtitle") else "" }
    val icon = EntryIcon.from(fields, "exp_")
    val image = fields.stringValue("exp_image_b64")
    val progress = fields.integerOrNull("exp_progress")
    val progressLabel = fields.stringValue("exp_progress_label")
    val rows = pairs(fields.stringValue("exp_rows"), "label", "value")
}

/** Resolve remote controls only when the surface is requested, outside the compact publication path. */
internal class SurfaceControls(fields: IslandConfiguration, brief: Boolean) {
    val key = fields.stringValue("key")
    val data = fields.stringValue("data")
    val inputHint = fields["exp_input"]
    val inputButton = fields.stringValue("exp_input_button").ifBlank { "OK" }
    val inputAction = fields["input_action"] ?: "callback"
    val clearInput = !fields.isDisabled("input_clear")
    val buttons = SurfaceButton.parse(fields.stringValue("exp_buttons"))
    val columns = (fields.integerOrNull("exp_button_columns") ?: if (brief) 2 else 4).coerceIn(1, 4)
    val onTap = fields["expanded_tap"] ?: "callback"
    val briefTap = fields.briefTap()
    val onShown = fields.stringValue("on_shown")
    val onHidden = fields.stringValue("on_hidden")
    val onPage = fields.stringValue("on_page")
    val showHeader = brief && !fields.isDisabled("page_header")
}
