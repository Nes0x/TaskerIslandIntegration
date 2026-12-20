package pl.nes0x.taskerislandintegration

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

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
    private val line = !raw.isDisabled("line_visible")
    private val icon = hasValue("emoji") || hasValue("icon_b64")
    private val standard = !raw.isDisabled("compact_visible") &&
        (!hasValue("compact_cells") || BuilderJson.isVariable(raw.stringValue("compact_cells")))
    private val trailing = hasValue("trailing_text") || hasValue("trailing_icon_b64") || hasValue("trailing_emoji")
    private val buttons by lazy(LazyThreadSafetyMode.NONE) { SurfaceButton.parse(raw.stringValue("exp_buttons")) }
    val hasButtons get() = BuilderJson.isVariable(raw.stringValue("exp_buttons")) || buttons.isNotEmpty()
    private val pages by lazy(LazyThreadSafetyMode.NONE) { raw.expandedPages() }
    private fun inherited(key: String) = patch && key !in raw
    private val unknownPages = inherited("exp_pages") || BuilderJson.isVariable(raw.stringValue("exp_pages"))
    private val hasPageProgress get() = unknownPages || pages.orEmpty().any { "exp_progress" in it }
    private val second = !icon || !hasValue("text") ||
        listOf("emoji", "icon_b64", "text").any { raw.stringValue(it).dynamic() }
    val surface = when (mode) {
        "brief" -> raw.hasBriefPage()
        "attach" -> true
        "item" -> !raw.isDisabled("expanded") && (canBeEnabled("expanded") || raw.hasExpanded() || patch)
        else -> false
    }
    val cardSurface = mode == "brief" && canBeEnabled("draws_content")

    private val action = raw.stringValue("action").normalizedChoice()

    private fun command(key: String): Boolean {
        // Keep the supplied arguments until Tasker resolves a variable command.
        if (action.dynamic()) return true
        return when (key) {
            "action", "token" -> true
            "kind" -> action in setOf("clear", "remove", "collapse", "dismiss", "keep_alive", "open_app")
            "key" -> action !in setOf("", "clear", "batch", "republish")
            "entries" -> action == "batch"
            "peek_ms" -> action == "peek"
            else -> false
        }
    }

    fun active(key: String): Boolean {
        if (key !in fields) return false
        if (mode == "action") return command(key)
        if (surfaceField(key) && !surface && !(cardSurface && key in cardContentFields)) return false
        if (key.startsWith("line_") && key != "line_visible" && !line) return false
        return when (key) {
            "text" -> if (mode == "item") standard else !hasValue("title") || patch || raw.stringValue("title").dynamic()
            "exp_height" -> mode != "brief" || !hasValue("page_height")
            "priority" -> !hasValue("priority_override") || patch
            "tone" -> mode == "item" || icon || trailing || patch
            "icon_b64" -> mode != "item" || standard
            "emoji" -> (mode != "item" || standard) && (!hasValue("icon_b64") || raw.stringValue("icon_b64").dynamic())
            "text2" -> standard && second
            "text_tone" -> standard && (hasValue("text") || hasValue("text2") || patch)
            "solo_only" -> standard && (hasValue("text") || patch)
            "text2_tone", "text2_solo_only" -> standard && second && (hasValue("text2") || patch)
            "icon_tone", "icon_solo_only" -> standard && (icon || patch)
            "compact_cells" -> !raw.isDisabled("compact_visible")
            "line_emoji" -> !hasValue("line_icon_b64") || raw.stringValue("line_icon_b64").dynamic()
            "trailing_emoji" -> !hasValue("trailing_icon_b64") || raw.stringValue("trailing_icon_b64").dynamic()
            "trailing_tone" -> trailing || patch
            "peek" -> line && !(surface && raw.booleanValue("expand"))
            "peek_ms" -> active("peek") && canBeEnabled("peek")
            "on_dismiss" -> canBeEnabled("dismissible") || inherited("dismissible")
            "on_timeout" -> raw.integerOrNull("expanded_timeout_s") != 0
            "on_expire" -> raw.stringValue("expire_s").dynamic() || (raw.stringValue("expire_s").trim().toLongOrNull() ?: 0) > 0 || inherited("expire_s")
            "on_page" -> unknownPages || pages.orEmpty().size > 1
            "input_action", "input_clear", "exp_input_button" -> "exp_input" in raw || patch
            "exp_button_columns" -> inherited("exp_buttons") || hasButtons
            "exp_progress_label" -> hasValue("exp_progress") || inherited("exp_progress") || (surface && hasPageProgress)
            "beat_offset_ms" -> hasValue("beat_ms") || inherited("beat_ms")
            "accent" -> mode == "item" || surface || cardSurface
            else -> true
        }
    }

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
            if (action == "batch" && "entries" in result) normalizedBatch?.let { result["entries"] = it.toString() }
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
                val array = JSONArray(result.stringValue("compact_cells"))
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

    private val normalizedBatch: JSONArray? by lazy(LazyThreadSafetyMode.NONE) {
        runCatching { normalizeBatch(raw.stringValue("entries")) }.getOrNull()
    }

    private fun normalizeBatch(value: String): JSONArray {
        val array = JSONArray(value)
        require(array.length() in 1..23)
        for (index in 0 until array.length()) {
            val jsonObject = array.getJSONObject(index)
            val entry = parseConfiguration(jsonObject).toMutableMap()
            require(entry.stringValue("action").isBlank() && !entry.booleanValue("expand") && !entry.booleanValue("peek") && "token" !in entry)
            val kind = entry.normalizedKind()
            if (kind.dynamic()) continue
            require(kind in IslandEntries.kinds)
            if (kind == "brief") entry.normalizeBriefTap()
            val rules = BuilderRules(kind, entry)
            require(entry.keys.all { it == "kind" || it in rules.fields })
            array.put(index, BuilderJson.encode(rules.payload(), jsonObject))
        }
        return array
    }

    private fun validBatch(context: Context, runtime: Boolean): Boolean {
        val array = normalizedBatch ?: return false
        for (index in 0 until array.length()) {
            val entry = parseConfiguration(array.getJSONObject(index))
            val kind = entry.normalizedKind()
            if (kind.dynamic()) {
                if (runtime) return false
                continue
            }
            if (BuilderRules(kind, entry).errors(context, runtime).isNotEmpty()) return false
        }
        return true
    }

    private fun validActions(value: String, runtime: Boolean, cardTap: Boolean = false): Boolean =
        Gestures.tokens(value, allowOpen = true).all { token ->
            when {
                token.dynamic() -> !runtime
                token == "default" -> !cardTap
                token.startsWith("expand:") -> token.substringAfter(':').isNotBlank()
                else -> token in ACTION_HELP
            }
        }

    private fun validInteger(key: String, value: String): Boolean {
        if (key == "expire_s") return value.trim().toLongOrNull()?.let { it >= 0 } == true
        val number = value.trim().toIntOrNull() ?: return false
        return when (key) {
            "expanded_timeout_s" -> number in 0..86400
            "exp_progress" -> number in 0..100
            "peek_ms" -> number == 0 || number in 1000..8000
            "page_height", "exp_height" -> if (mode == "attach") number in 40..240 else number in 80..640
            else -> true
        }
    }

    fun errors(context: Context, runtime: Boolean = false): List<String> = buildList {
        val configuration = payload()
        fun invalid(fieldName: String) { add(context.getString(R.string.inline_check_field_1_s_7c59a4e9, fieldName)) }
        if (mode == "action" && action.isBlank()) invalid("action")
        if (configuration["action"] == "batch" && configuration.stringValue("entries").isBlank()) invalid("entries")
        if (action in setOf("collapse", "dismiss", "keep_alive") && configuration.normalizedKind() in setOf("option", "attach")) {
            invalid("kind")
        }
        overlongFields(runtime).forEach(::invalid)
        if (mode != "action" && (runtime || !configuration.stringValue("key").dynamic())) {
            runCatching { IslandEntries.validateKey(context, mode, IslandEntries.targetKey(configuration)) }.onFailure { add(it.message.orEmpty()) }
        }
        for ((fieldName, fieldValue) in configuration) {
            val field = fields[fieldName] ?: continue
            if (fieldName == "kind" && configuration["action"] == "clear" && fieldValue.isBlank()) continue
            if (fieldValue.isEmpty() && (configuration.booleanValue("merge") || field.type != BuilderFieldType.CHOICE)) continue
            // Validate literal parts of structured lists and action chains even when other parts are variables.
            if (fieldName in BuilderJson.lists && BuilderJson.isVariable(fieldValue)) {
                if (runtime) invalid(fieldName)
                continue
            }
            if (fieldName !in BuilderJson.lists && field.type != BuilderFieldType.GESTURE && fieldValue.dynamic()) {
                if (runtime && field.type !in setOf(BuilderFieldType.TEXT, BuilderFieldType.MULTI)) invalid(fieldName)
                continue
            }
            val valid = when (field.type) {
                BuilderFieldType.INT -> validInteger(fieldName, fieldValue)
                BuilderFieldType.DECIMAL -> fieldValue.toFloatOrNull()?.let { it.isFinite() && (fieldName != "beat_ms" || it in 250f..2000f) } == true
                BuilderFieldType.BOOL -> fieldValue.flagValue() != null
                BuilderFieldType.CHOICE -> fieldValue.lowercase() in field.options
                BuilderFieldType.GESTURE -> validActions(fieldValue, runtime, cardTap = fieldName == "card_tap")
                BuilderFieldType.BUTTONS -> {
                    buttons.forEachIndexed { index, button ->
                        if (!validActions(button.actions, runtime)) add(context.getString(R.string.invalid_button_action, index + 1))
                    }
                    continue
                }
                BuilderFieldType.COLOR -> (fieldName == "exp_bg" && fieldValue.equals("host", true)) || parseColorValue(fieldValue) != null
                else -> when (fieldName) {
                    "compact_cells" -> configuration.compactCellConfigurations()?.all { cell ->
                        val tone = cell.stringValue("tone")
                        val solo = cell.stringValue("solo_only")
                        (tone.isBlank() || tone in TONES || (!runtime && tone.dynamic())) &&
                            (solo.isBlank() || solo.flagValue() != null || (!runtime && solo.dynamic()))
                    } == true
                    "exp_pages" -> pages?.all { page ->
                        "exp_progress" !in page || (!runtime && page.stringValue("exp_progress").dynamic()) || page.integerOrNull("exp_progress") in 0..100
                    } == true
                    "entries" -> validBatch(context, runtime)
                    else -> true
                }
            }
            if (!valid) invalid(fieldName)
        }
        if (configuration.keys.any { it in BuilderJson.lists }) {
            val unknown = mutableListOf<String>()
            runCatching { BuilderJson.cleanLists(configuration.toMutableMap(), unknown, "", runtime) }
                .onFailure { add(context.getString(R.string.inline_check_lists_1d93df50) + " · " + it.message.orEmpty().take(100)) }
            if (unknown.isNotEmpty()) add(context.getString(R.string.inline_unsupported_fields_8f387403) + " · " + unknown.joinToString())
        }
        if (JSONObject(configuration).toString().length > IslandEntries.MAX_REQUEST_CHARS) add(context.getString(R.string.inline_payload_too_large_for_ipc_561879e4))
    }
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
