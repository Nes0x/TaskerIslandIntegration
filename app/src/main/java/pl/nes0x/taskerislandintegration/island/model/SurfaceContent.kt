package pl.nes0x.taskerislandintegration.island.model

import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.configuration.SurfaceRow
import pl.nes0x.taskerislandintegration.configuration.briefTap
import pl.nes0x.taskerislandintegration.configuration.fieldValueOrAlias
import pl.nes0x.taskerislandintegration.configuration.integerOrNull
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.stringValue

/** Shared content for expanded pills, Brief pages, custom cards and media attachments. */
internal class SurfaceContent(fields: IslandConfiguration, showHeader: Boolean) {
    val title = fields.stringValue("exp_title").ifBlank {
        if (showHeader) fields.fieldValueOrAlias("brief", "title") else ""
    }
    val body = fields.stringValue("exp_body").ifBlank { if (showHeader) fields.stringValue("subtitle") else "" }
    val icon = EntryIcon.from(fields, "exp_")
    val image = fields.stringValue("exp_image_b64")
    val progress = fields.integerOrNull("exp_progress")
    val progressLabel = fields.stringValue("exp_progress_label")
    val rows = SurfaceRow.parse(fields.stringValue("exp_rows"))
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
    val columns = (fields.integerOrNull("exp_button_columns") ?: if (brief) 2 else SurfaceButton.LIMIT).coerceIn(1, SurfaceButton.LIMIT)
    val onTap = fields["expanded_tap"] ?: "callback"
    val briefTap = fields.briefTap()
    val onShown = fields.stringValue("on_shown")
    val onHidden = fields.stringValue("on_hidden")
    val onPage = fields.stringValue("on_page")
    val showHeader = brief && !fields.isDisabled("page_header")
}
