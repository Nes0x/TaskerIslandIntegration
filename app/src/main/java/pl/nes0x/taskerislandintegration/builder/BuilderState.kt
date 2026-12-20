package pl.nes0x.taskerislandintegration

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import org.json.JSONArray
import org.json.JSONObject

internal class BuilderViewModel : ViewModel() {
    var recovery: java.io.File? = null
    override fun onCleared() { recovery?.delete() }
    var initialized = false
    val state = BuilderState()
}

data class BuilderRow(val label: String = "", val value: String = "")

class BuilderState {
    var mode by mutableStateOf("item")
    var step by mutableIntStateOf(0)
    val values = mutableStateMapOf<String, String>()
    val buttons = mutableStateListOf<SurfaceButton>()
    val rows = mutableStateListOf<BuilderRow>()

    fun setField(fieldName: String, fieldValue: String) {
        if (fieldValue.isEmpty()) values.remove(fieldName) else values[fieldName] = fieldValue
        if (mode == "item" && fieldValue.flagValue() == true) {
            val other = when (fieldName) {
                "peek" -> "expand"
                "expand" -> "peek"
                else -> return
            }
            // Only replace an explicit choice, never a Tasker variable.
            if (values.booleanValue(other)) values[other] = "false"
        }
    }

    internal fun setVisibleField(key: String, value: String) {
        setField(key, value)
        builderLegacyAlias(mode, key)?.let(values::remove)
    }

    internal val operationFeedback = mutableStateMapOf<BuilderOperation, BuilderOperationFeedback>()
    private var feedbackSequence = 0L

    internal fun report(
        operation: BuilderOperation,
        messages: List<String>,
        attention: Boolean = false,
    ) {
        operationFeedback[operation] = BuilderOperationFeedback(++feedbackSequence, messages, attention)
    }

    internal fun clearFeedback(operation: BuilderOperation) {
        operationFeedback.remove(operation)
    }

    internal var testCommand by mutableStateOf<IslandCommand?>(null)
        private set
    internal var testResult by mutableStateOf<CommandResult?>(null)
    internal var testSequence by mutableStateOf(0L)
        private set

    internal fun reportTest(context: Context, command: IslandCommand, result: CommandResult?) {
        testCommand = command.takeIf { result != null }
        testResult = result
        testSequence = ++feedbackSequence
        if (result == null) report(BuilderOperation.TEST, listOf(context.getString(R.string.review_failed)), attention = true)
        else clearFeedback(BuilderOperation.TEST)
    }

    var dialog by mutableStateOf("")
    var rejectedSource by mutableStateOf<String?>(null)
        private set
    var editingJson by mutableStateOf<String?>(null)
    var pendingFile by mutableStateOf("")
    var graphicalJson by mutableStateOf(false)
    var projectIdentifier by mutableStateOf<String?>(null)
    var portable by mutableStateOf(false)
    private var original by mutableStateOf(JSONObject())
    var unsupported by mutableStateOf<List<String>>(emptyList())
        private set

    internal fun restoreValues(jsonObject: JSONObject, unknown: List<String>, rejected: String?) {
        rejectedSource = rejected
        original = jsonObject
        values.putAll(parseConfiguration(jsonObject))
        unsupported = unknown
    }

    internal fun acknowledgeUnknown() { unsupported = emptyList() }

    internal fun openExisting(context: Context, previous: IslandConfiguration) {
        val source = JSONObject(previous - "token").toString()
        runCatching { importJson(context, source) }.onFailure {
            reset("item")
            rejectedSource = source
            editingJson = source
            dialog = "import"
            unsupported = listOf(it.message.orEmpty())
        }
        previous["token"]?.let { values["token"] = it }
    }

    fun reset(newMode: String) {
        mode = newMode
        values.clear()
        buttons.clear()
        rows.clear()
        rejectedSource = null
        projectIdentifier = null
        portable = false
        original = JSONObject()
        unsupported = emptyList()
    }

    internal fun draft(): IslandConfiguration = buildMap {
        putAll(this@BuilderState.values)
        if (buttons.isNotEmpty()) put("exp_buttons", SurfaceButton.encode(buttons))
        if (rows.isNotEmpty()) {
            val array = JSONArray()
            rows.forEach { array.put(JSONObject().put("label", it.label).put("value", it.value)) }
            put("exp_rows", array.toString())
        }
    }

    internal fun rules() = BuilderRules(mode, draft())
    fun buildConfiguration(): IslandConfiguration = rules().payload()
    internal fun errors(context: Context, rules: BuilderRules = rules()): List<String> = buildList {
        addAll(rules.errors(context))
        if (rules.surface && buttons.any { it.label.isBlank() }) add(context.getString(R.string.inline_enter_button_labels_94db1118))
        if (rules.surface && rows.any { it.label.isBlank() }) add(context.getString(R.string.inline_enter_row_labels_f4c628a6))
    }
    internal fun json(configuration: IslandConfiguration = buildConfiguration()) = BuilderJson.encode(configuration, original)

    internal fun importJson(context: Context, text: String, acceptUnknown: Boolean = false) {
        val jsonObject = BuilderJson.parse(text)
        val importedValues = parseConfiguration(jsonObject).toMutableMap()
        val newMode = BuilderJson.mode(context, importedValues)
        if (newMode == "action") {
            importedValues["action"] = importedValues.stringValue("action").normalizedChoice()
            importedValues["kind"]?.let { importedValues["kind"] = it.normalizedChoice() }
        } else importedValues.remove("kind")
        if (newMode == "brief") importedValues.normalizeBriefTap()
        val rules = BuilderRules(newMode, importedValues)
        val unknown = (importedValues.keys - rules.fields.keys).toMutableList()
        BuilderJson.cleanLists(importedValues, unknown, "")
        require(acceptUnknown || unknown.isEmpty()) {
            context.getString(R.string.inline_unsupported_fields_8f387403) + " · " + unknown.joinToString()
        }
        val parsedButtons = SurfaceButton.parse(importedValues.stringValue("exp_buttons"))
        val parsedRows = pairs(importedValues.stringValue("exp_rows"), "label", "value")
        reset(newMode)
        jsonObject.remove("token")
        portable = importedValues.keys.any { it in extendedFields }
        original = jsonObject
        unsupported = unknown
        values.putAll(importedValues.filterKeys { it in rules.fields })
        if (parsedButtons.isNotEmpty() && !BuilderJson.isVariable(importedValues.stringValue("exp_buttons"))) {
            values.remove("exp_buttons")
            buttons.addAll(parsedButtons)
        }
        if (parsedRows.isNotEmpty() && !BuilderJson.isVariable(importedValues.stringValue("exp_rows"))) {
            values.remove("exp_rows")
            rows.addAll(parsedRows.map { BuilderRow(it.first, it.second) })
        }
    }

    fun load(context: Context, text: String): String = try {
        importJson(context, text, acceptUnknown = true)
        if (unsupported.isEmpty()) context.getString(R.string.inline_loaded_b73f304a) else
            context.getString(R.string.inline_skipped_fields_5f56df1f) + " · " + unsupported.joinToString()
    } catch (exception: Exception) {
        context.getString(R.string.inline_invalid_json_1_s_af89acca, exception.message)
    }

}

internal fun BuilderState.events(context: Context, allowOpen: Boolean, rules: BuilderRules = rules()): List<String> {
    if (mode == "action") return emptyList()
    if (mode == "option") return buildList {
        add(context.getString(R.string.inline_option_id_option_key_value_t_2d0d3de5))
        if ("callback" in Gestures.tokens(rules.payload().stringValue("on_expire"), allowOpen)) add("expire")
    }
    val payload = rules.payload()
    val expandable = payload.hasExpanded()
    fun callback(actions: String) = "callback" in Gestures.tokens(actions, allowOpen)
    fun fires(field: String, default: String = "") = callback(payload[field] ?: default)
    val callbackEvents = mutableListOf<String>()
    if (mode == "item") {
        if (!payload.isDisabled("compact_visible") && fires("tap", if (expandable) "default" else "callback")) callbackEvents += "tap"
        if (fires("long_press", "callback")) callbackEvents += context.getString(R.string.inline_long_unavailable_if_essentia_003c8b1c)
        if (fires("on_open", "callback")) callbackEvents += "open"
    }
    if (mode == "brief" && payload.hasBriefPage() && callback(payload.briefTap())) callbackEvents += context.getString(R.string.inline_tap_when_the_card_page_opens_cb44317a)
    if (mode == "brief" && callback(payload.stringValue("card_tap"))) callbackEvents += context.getString(R.string.event_card_tap)
    val hasSurface = when (mode) {
        "brief" -> payload.hasBriefPage()
        "item" -> expandable
        else -> true
    }
    if (hasSurface) {
        if (fires("expanded_tap", "callback")) callbackEvents += "expanded_tap"
        if (payload.containsKey("exp_input") && fires("input_action", "callback")) callbackEvents += context.getString(R.string.inline_input_value_entered_text_653cec3f)
        buttons.filter { it.label.isNotBlank() && callback(it.actions) }.forEach {
            callbackEvents += "button · ${it.label} · %id = ${it.identifier.ifBlank { context.getString(R.string.inline_empty_cbd61297) }}" +
                if (it.value.isNotBlank()) " · %value = ${it.value}" else ""
        }
        if (payload.expandedPages().orEmpty().size > 1 && fires("on_page")) callbackEvents += context.getString(R.string.inline_page_value_page_number_5ecf6eb0)
        if (fires("on_shown")) callbackEvents += "shown"
        if (fires("on_hidden")) callbackEvents += "hidden"
    }
    val expandedTimeout = payload.integerOrNull("expanded_timeout_s")
    if (expandable && (expandedTimeout == null || expandedTimeout > 0) && fires("on_timeout")) callbackEvents += "timeout"
    if (mode == "item" && payload.booleanValue("dismissible") && fires("on_dismiss")) callbackEvents += "dismiss"
    if (fires("on_expire")) callbackEvents += "expire"
    return callbackEvents
}

internal fun BuilderState.warnings(
    context: Context,
    allowOpen: Boolean,
    rules: BuilderRules = rules(),
    includeVariableNote: Boolean = true,
): List<String> {
    val payload = rules.payload()
    val warnings = mutableListOf<String>()
    fun fieldLabel(key: String) = rules.fields[key]?.label?.let(context::getString)
        ?: if (key == "button") context.getString(R.string.inline_buttons_b1d42693) else key
    val inactive = rules.inputKeys - payload.keys - "token"
    fun off(key: String) = values.isDisabled(key)
    fun on(key: String) = values.booleanValue(key)
    if (mode == "item") {
        if (off("compact_visible")) warnings.add(context.getString(when {
            !off("line_visible") -> R.string.warn_hidden
            rules.surface -> R.string.warn_panel_only
            else -> R.string.warn_both_hidden
        }))
        if ("expand" in inactive && on("expand")) warnings.add(Delivery.NO_VIEW.message(context))
        if ("peek" in inactive && on("peek")) warnings.add(if (off("line_visible")) Delivery.NO_LINE.message(context)
            else context.getString(R.string.warn_expand_priority))
        if ("text2" in inactive && !off("compact_visible") && "compact_cells" !in payload)
            warnings.add(context.getString(R.string.warn_slots))
        if ("compact_cells" in payload && inactive.any { it in setOf("text","text2","emoji","icon_b64") })
            warnings.add(context.getString(R.string.warn_cells))
        if (off("expanded") && inactive.any { it != "expand" && surfaceField(it) })
            warnings.add(context.getString(R.string.warn_expanded))
        if ("on_timeout" in inactive && payload.integerOrNull("expanded_timeout_s") == 0)
            warnings.add(context.getString(R.string.warn_timer))
        if ("on_dismiss" in inactive) warnings.add(context.getString(R.string.warn_swipe))
        if ("long_press" in payload) warnings.add(context.getString(R.string.warn_long_press))
        if (payload.keys.any { it == "text_tone" || it == "text2_tone" })
            warnings.add(context.getString(R.string.warn_tone))
    }
    if (mode == "brief") {
        if (IslandBridge.previewHostInfo?.supportsCardShapes == false &&
            (payload.booleanValue("draws_content") || payload.stringValue("shape").let {
                it.equals("square", ignoreCase = true) || it.dynamic()
            })) {
            warnings.add(context.getString(R.string.brief_shape_unsupported))
        }
        if (payload.stringValue("card_tap").isNotBlank()) {
            if (IslandBridge.previewHostInfo?.supportsCardShapes == false) {
                warnings.add(context.getString(R.string.warn_brief_card_tap_unsupported))
            } else if (payload.hasBriefPage()) {
                warnings.add(context.getString(R.string.warn_brief_card_tap_replaces_page))
            }
        }
        if (!payload.hasBriefPage() && inactive.any(::surfaceField))
            warnings.add(context.getString(R.string.warn_page))
    }
    if (inactive.any { it in setOf("emoji","line_emoji","trailing_emoji") && it.replace("emoji","icon_b64") in payload })
        warnings.add(context.getString(R.string.warn_emoji))
    if ("on_expire" in inactive) warnings.add(context.getString(R.string.warn_expire))
    if (rules.surface && "on_page" in inactive) warnings.add(context.getString(R.string.warn_pages))
    if (rules.surface && inactive.any { it in setOf("input_action","input_clear","exp_input_button") })
        warnings.add(context.getString(R.string.warn_input))
    val dynamic = payload.filterValues { it.dynamic() }.keys
    if (includeVariableNote && dynamic.isNotEmpty()) warnings += context.getString(R.string.inline_conditional_on_tasker_variab_a56aa58f) + " · " + dynamic.joinToString(transform = ::fieldLabel)
    if ("priority" in inactive && "priority_override" in payload) warnings += context.getString(R.string.warn_priority)
    if (mode == "brief" && payload.hasBriefPage()) {
        val closesPage = Gestures.tokens(payload.briefTap(), true).any { it in setOf("remove", "clear", "dismiss", "collapse") }
        if (closesPage) warnings += context.getString(
            if (buttons.isEmpty()) R.string.inline_this_action_closes_the_page_8835fa87
            else R.string.inline_the_card_collapses_on_tap_fo_d6c58147
        )
    }
    fun checkActions(key: String, value: String) {
        val tokens = Gestures.tokens(value, true)
        val ignored = tokens.filter { it !in rules.actions(key) && !it.startsWith("expand:") && !it.dynamic() }
        if (ignored.isNotEmpty()) warnings += "${fieldLabel(key)} · " + context.getString(R.string.inline_no_effect_a38d35e3) + " · " + actionSummary(context, ignored.joinToString("+"))
        if (tokens.size > 1 && tokens.any { it == "ignore" || it == "default" }) {
            warnings += "${fieldLabel(key)} · " + context.getString(R.string.inline_review_action_order_58d95e93) + " · " + actionSummary(context, tokens.joinToString("+"))
        }
    }
    rules.fields.values.filter { it.type == BuilderFieldType.GESTURE && it.key in payload }.forEach { checkActions(it.key, payload.stringValue(it.key)) }
    if ("exp_buttons" in payload) buttons.forEach { checkActions("button", it.actions) }
    if (mode == "action") {
        if (payload["action"].isNullOrBlank()) return warnings
        if (!allowOpen && requestsAppOpening(payload)) warnings += Delivery.BLOCKED.message(context)
        if (payload["action"] == "batch") {
            if (!payload.stringValue("entries").dynamic() && runCatching { IslandEntries.batch(context, payload, 0) { emptyList() } }.isFailure)
                warnings += context.getString(R.string.inline_entries_must_contain_1_to_23_5c6b8cb5)
        } else if (payload["action"] !in setOf("clear", "republish") && payload["key"].isNullOrBlank())
            warnings += context.getString(R.string.inline_without_key_the_action_targe_ecd5e264)
        return warnings
    }
    if (payload["key"].isNullOrBlank()) warnings += context.getString(R.string.inline_missing_key_each_new_item_wi_05645e4d)
    runCatching { IslandEntries.validateKey(context, mode, IslandEntries.targetKey(payload)) }
        .onFailure { warnings += it.message.orEmpty() }
    payload.integerOrNull("exp_progress")?.let { if (it !in 0..100) warnings += context.getString(R.string.inline_exp_progress_will_be_limited_713fcb16) }
    payload.integerOrNull("expanded_timeout_s")?.let { if (it !in 0..86400) warnings += context.getString(R.string.inline_expanded_timeout_s_must_be_b_249a65b7) }
    if (payload.integerOrNull("expanded_timeout_s")?.let { it > 0 } == true && !payload.hasExpanded())
        warnings += context.getString(R.string.inline_expanded_timeout_s_requires_84f3daa1)
    payload.integerOrNull("exp_height")?.let {
        val range = if (mode == "attach") 40..240 else 80..640
        if (it !in range) warnings += context.getString(R.string.inline_exp_height_must_be_1_s_2_s_d_b54aa468, range.first, range.last)
    }
    payload.integerOrNull("page_height")?.let { if (it !in 80..640) warnings += context.getString(R.string.inline_page_height_will_be_limited_b86464b6) }
    val cells = payload.compactCellConfigurations()
    if (mode == "item" && payload.stringValue("compact_cells").isNotBlank() &&
        "compact_cells" !in dynamic && cells == null)
        warnings += context.getString(R.string.inline_compact_cells_requires_a_jso_a214bca0)
    fun tooLong(value: String, limit: Int) = value.length > limit && !value.dynamic()
    if (cells.orEmpty().any { tooLong(it.stringValue("text"), 32) })
        warnings += context.getString(R.string.warn_cell_text_limit)
    if (tooLong(payload.stringValue("match_title"), 120))
        warnings += context.getString(R.string.warn_track_title_limit)
    if (mode == "option" && payload.stringValue("title").isBlank() && tooLong(payload.stringValue("text"), 48))
        warnings += context.getString(R.string.warn_switch_title_limit)
    if (mode == "item" && payload.booleanValue("expand") && !payload.hasExpanded())
        warnings += context.getString(R.string.inline_expand_requires_an_expanded_90862851)
    if (payload.booleanValue("merge")) warnings += context.getString(R.string.inline_merge_updates_only_supplied_b342f200)
    listOf("accent", "exp_bg", "exp_text_color").forEach { key ->
        payload[key]?.let { value ->
            if (!value.dynamic() && parseColorValue(value) == null && !(key == "exp_bg" && value.equals("host", true))) {
                warnings += context.getString(R.string.inline_1_s_invalid_color_2_s_ef67e49c, fieldLabel(key), value)
            }
        }
    }
    if (payload.stringValue("exp_pages").isNotBlank() && "exp_pages" !in dynamic && payload.expandedPages() == null)
        warnings += context.getString(R.string.inline_exp_pages_requires_a_json_li_2f076d5e)
    if (checkEmbeddedImages(payload).omitted) warnings += context.getString(R.string.image_size_field_warning)
    if (payload.booleanValue("dismissible") && "remove" !in Gestures.tokens(payload.stringValue("on_dismiss"), allowOpen)) {
        warnings += context.getString(R.string.inline_dismissible_swiping_keeps_th_d040e6d7)
    }
    if (!allowOpen && requestsAppOpening(payload))
        warnings += context.getString(R.string.inline_open_app_falls_back_to_callb_cbf1e6f1)
    return warnings.distinct()
}

internal fun BuilderState.requestsAppOpening(payload: IslandConfiguration): Boolean {
    if (mode == "action") return payload["action"] == "open_app"
    fun opensApp(actions: String) = "open_app" in Gestures.tokens(actions, true)
    return payload.any { (key, value) -> modeSchema(mode).fields[key]?.type == BuilderFieldType.GESTURE && opensApp(value) } ||
        ("exp_buttons" in payload && buttons.any { opensApp(it.actions) })
}
