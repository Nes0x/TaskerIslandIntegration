package pl.nes0x.taskerislandintegration.configuration.validation

import android.content.Context
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.Gesture
import pl.nes0x.taskerislandintegration.configuration.ITEM_KEY_LIMIT
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.LONG_TEXT_LIMIT
import pl.nes0x.taskerislandintegration.configuration.OPTION_TITLE_LIMIT
import pl.nes0x.taskerislandintegration.configuration.SHORT_TEXT_LIMIT
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.configuration.TRAILING_TEXT_LIMIT
import pl.nes0x.taskerislandintegration.configuration.canBeEnabled
import pl.nes0x.taskerislandintegration.configuration.compactCellConfigurations
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.expandedPages
import pl.nes0x.taskerislandintegration.configuration.hasBriefPage
import pl.nes0x.taskerislandintegration.configuration.hasExpanded
import pl.nes0x.taskerislandintegration.configuration.hasValue
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.normalizedChoice
import pl.nes0x.taskerislandintegration.configuration.stringValue

internal class BuilderRules(val mode: String, private val raw: IslandConfiguration) {
    val schema = modeSchema(mode)
    val fields = schema.fields
    val partialUpdate = raw.canBeEnabled("merge")
    internal val line = !raw.isDisabled("line_visible")
    internal val icon = raw.hasValue("emoji") || raw.hasValue("icon_b64")
    internal val standard = !raw.isDisabled("compact_visible") &&
        (!raw.hasValue("compact_cells") || ConfigurationJson.isVariable(raw.stringValue("compact_cells")))
    internal val buttons by lazy(LazyThreadSafetyMode.NONE) { SurfaceButton.parse(raw.stringValue("exp_buttons")) }
    val hasButtons get() = ConfigurationJson.isVariable(raw.stringValue("exp_buttons")) || buttons.isNotEmpty()
    internal val cells by lazy(LazyThreadSafetyMode.NONE) { raw.compactCellConfigurations() }
    internal val pages by lazy(LazyThreadSafetyMode.NONE) { raw.expandedPages() }
    val surface = when (mode) {
        "brief" -> raw.hasBriefPage()
        "attach" -> true
        "item" -> !raw.isDisabled("expanded") && (raw.canBeEnabled("expanded") || raw.hasExpanded() || partialUpdate)
        else -> false
    }
    val cardSurface = mode == "brief" && raw.canBeEnabled("draws_content")

    private val action = raw.stringValue("action").normalizedChoice()

    private val policy = if (mode == "action") CommandFields(action) else EntryFields(this, raw)

    fun active(key: String) = key in fields && policy.active(key)

    fun actions(field: String) = ACTION_HELP.keys.filter { token ->
        when (token) {
            "expand" -> mode == "item" && surface
            "peek" -> mode == "item" && line
            "collapse" -> mode == "item" || (mode == "brief" && (surface || field == "card_tap"))
            "dismiss" -> mode == "item" || (mode == "brief" && surface && field != "card_tap")
            "keep_alive" -> surface && mode != "attach"
            "default" -> field == "brief_tap" || (mode == "item" && Gesture.entries.any { it.field == field })
            else -> true
        }
    }

    fun characterLimit(fieldName: String): Int? = when (fieldName) {
        "key" -> ITEM_KEY_LIMIT
        "text" -> SHORT_TEXT_LIMIT.takeIf { mode in setOf("item", "brief") }
        "text2" -> SHORT_TEXT_LIMIT.takeIf { mode == "item" }
        "line_start", "line_end" -> LONG_TEXT_LIMIT.takeIf { mode == "item" }
        "title" -> when (mode) {
            "brief" -> SHORT_TEXT_LIMIT
            "option" -> OPTION_TITLE_LIMIT
            else -> null
        }
        "subtitle" -> LONG_TEXT_LIMIT.takeIf { mode == "brief" }
        "trailing_text" -> TRAILING_TEXT_LIMIT.takeIf { mode == "brief" }
        else -> null
    }

    fun overlongFields(runtime: Boolean = false): Set<String> = payload().filter { (fieldName, fieldValue) ->
        characterLimit(fieldName)?.let { fieldValue.length > it && (!fieldValue.dynamic() || runtime) } == true
    }.keys

    val inputKeys get() = raw.keys

    fun excluding(fields: Set<String>): BuilderRules =
        if (raw.keys.any(fields::contains)) BuilderRules(mode, raw - fields) else this

    // A rules instance belongs to one draft. Validation, preview and export share its JSON.
    private val normalized by lazy(LazyThreadSafetyMode.NONE) { buildPayload() }
    fun payload(): IslandConfiguration = normalized

    private fun buildPayload(): IslandConfiguration {
        val result = raw.filterKeys(::active).toMutableMap()
        if (mode == "action") {
            if ("action" in result) result["action"] = action
            result["kind"]?.let { result["kind"] = it.normalizedChoice() }
            if (action == "batch" && "entries" in result) batch.normalized?.let { result["entries"] = it.toString() }
            return result
        }
        if (mode != "item") result["kind"] = mode
        // The line inherits legacy compact content even when the pill is custom.
        if (mode == "item" && !standard && line) {
            if (!raw.hasValue("line_start") && raw.hasValue("text")) result["line_start"] = raw.stringValue("text")
            if (!raw.hasValue("line_icon_b64") && !raw.hasValue("line_emoji") && icon) {
                val source = if (raw.hasValue("icon_b64")) "icon_b64" else "emoji"
                result["line_$source"] = raw.stringValue(source)
            }
        }
        if ("compact_cells" in result) {
            cells?.let { cells ->
                val array = ConfigurationJson.array(result.stringValue("compact_cells"))
                cells.forEachIndexed { index, cell ->
                    if (cell.stringValue("icon_b64").isNotBlank() && !cell.stringValue("icon_b64").dynamic()) {
                        array.getJSONObject(index).remove("emoji")
                    }
                }
                result["compact_cells"] = array.toString()
            }
        }
        return result
    }

    internal val batch by lazy(LazyThreadSafetyMode.NONE) { BatchValidator(raw.stringValue("entries")) }

    fun errors(context: Context, runtime: Boolean = false): List<String> =
        ConfigurationValidator(this, context, runtime).errors()

}
