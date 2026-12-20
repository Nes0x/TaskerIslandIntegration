package pl.nes0x.taskerislandintegration

import android.content.Context

internal const val ITEM_KEY_LIMIT = 40

/** These old input keys remain valid; the visual editor displays their value in one field. */
internal fun builderAliasTarget(mode: String, key: String): String? = when {
    (mode == "brief" || mode == "option") && key == "text" -> "title"
    mode == "brief" && key == "exp_height" -> "page_height"
    else -> null
}

internal fun builderLegacyAlias(mode: String, key: String): String? = when {
    (mode == "brief" || mode == "option") && key == "title" -> "text"
    mode == "brief" && key == "page_height" -> "exp_height"
    else -> null
}

internal fun IslandConfiguration.builderFieldValue(mode: String, key: String): String =
    stringValue(key).ifBlank { builderLegacyAlias(mode, key)?.let { stringValue(it) }.orEmpty() }

internal val taskerVariable = Regex("%[A-Za-z][A-Za-z0-9_]*")
internal fun String.dynamic() = taskerVariable.containsMatchIn(this)

internal class BuilderRules(val mode: String, private val raw: IslandConfiguration) {
    val schema = modeSchema(mode)
    val fields = schema.fields
    private fun hasValue(key: String) = raw.stringValue(key).isNotBlank()
    private fun canBeEnabled(key: String) = raw.booleanValue(key) || raw.stringValue(key).dynamic()
    private val patch = canBeEnabled("merge")
    val partialUpdate get() = patch
    internal val line = !raw.isDisabled("line_visible")
    internal val icon = hasValue("emoji") || hasValue("icon_b64")
    internal val standard = !raw.isDisabled("compact_visible") &&
        (!hasValue("compact_cells") || ConfigurationJson.isVariable(raw.stringValue("compact_cells")))
    internal val buttons by lazy(LazyThreadSafetyMode.NONE) { SurfaceButton.parse(raw.stringValue("exp_buttons")) }
    val hasButtons get() = ConfigurationJson.isVariable(raw.stringValue("exp_buttons")) || buttons.isNotEmpty()
    internal val pages by lazy(LazyThreadSafetyMode.NONE) { raw.expandedPages() }
    val surface = when (mode) {
        "brief" -> raw.hasBriefPage()
        "attach" -> true
        "item" -> !raw.isDisabled("expanded") && (canBeEnabled("expanded") || raw.hasExpanded() || patch)
        else -> false
    }
    val cardSurface = mode == "brief" && canBeEnabled("draws_content")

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
        "text" -> 32.takeIf { mode in setOf("item", "brief") }
        "text2" -> 32.takeIf { mode == "item" }
        "line_start", "line_end" -> 120.takeIf { mode == "item" }
        "title" -> when (mode) {
            "brief" -> 32
            "option" -> 48
            else -> null
        }
        "subtitle" -> 120.takeIf { mode == "brief" }
        "trailing_text" -> 16.takeIf { mode == "brief" }
        else -> null
    }

    fun overlongFields(runtime: Boolean = false): Set<String> = payload().filter { (fieldName, fieldValue) ->
        characterLimit(fieldName)?.let { fieldValue.length > it && (!fieldValue.dynamic() || runtime) } == true
    }.keys

    val inputKeys get() = raw.keys

    fun forExport(host: EssentialsHost, portable: Boolean): BuilderRules =
        if (mode == "item" && !portable && !host.extended && raw.keys.any { it in extendedFields })
            BuilderRules(mode, host.compatible(raw))
        else this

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
            if (!hasValue("line_start") && hasValue("text")) result["line_start"] = raw.stringValue("text")
            if (!hasValue("line_icon_b64") && !hasValue("line_emoji") && icon) {
                val source = if (hasValue("icon_b64")) "icon_b64" else "emoji"
                result["line_$source"] = raw.stringValue(source)
            }
        }
        if ("compact_cells" in result) {
            raw.compactCellConfigurations()?.let { cells ->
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

/** Plugin events originate in IslandBridge.performGestureActions, even for local actions without TAPPED. */
internal fun BuilderRules.pluginEvents(context: Context, allowOpen: Boolean, extended: Boolean): List<String> = buildList {
    val configuration = payload()
    if (mode == "action") return@buildList
    if (mode == "option") add("option · %ti_id · %ti_value")
    if (mode == "item") {
        for (gesture in Gesture.entries) {
            if (gesture == Gesture.EXPANDED_TAP || gesture == Gesture.CARD_TAP) continue
            if (gesture == Gesture.TAP && configuration.isDisabled("compact_visible")) continue
            if (gesture == Gesture.DISMISS && (!extended || !active("on_dismiss"))) continue
            if (gesture == Gesture.TIMEOUT && (!extended || configuration.stringValue("on_timeout").isBlank())) continue
            val actions = configuration[gesture.field] ?: Gestures.default(gesture, surface)
            val action = Gestures.hostAction(actions, "preview", gesture, allowOpen)
            if (actions.dynamic() || action.target == "${gesture.wire}:preview") add(gesture.wire)
        }
    }
    if (mode == "brief" && configuration.stringValue("card_tap").isNotBlank()) {
        val actions = configuration.stringValue("card_tap")
        val action = Gestures.hostAction(actions, "preview", Gesture.CARD_TAP, allowOpen)
        if (actions.dynamic() || action.target == "${Gesture.CARD_TAP.wire}:preview") add(Gesture.CARD_TAP.wire)
    }
    if (surface) {
        if (mode == "brief") add(context.getString(R.string.inline_tap_when_the_card_page_opens_cb44317a))
        add("shown")
        add("hidden")
        add("expanded_tap")
        if ("exp_input" in configuration) add("input · %ti_value")
        if (hasButtons) add("button · %ti_id · %ti_value")
        if (active("on_page")) add("page · %ti_value")
    }
    if (active("on_expire")) add("expire")
}
