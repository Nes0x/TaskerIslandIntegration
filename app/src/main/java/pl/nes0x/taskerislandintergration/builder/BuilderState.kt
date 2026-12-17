package pl.nes0x.taskerislandintergration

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

    fun setField(fieldName: String, fieldValue: String) { if (fieldValue.isEmpty()) values.remove(fieldName) else values[fieldName] = fieldValue }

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

    internal fun openExisting(context: Context, mode: String, previous: IslandConfiguration) {
        reset(mode)
        val source = JSONObject((previous - "action" - "token") + ("kind" to mode)).toString()
        runCatching { importJson(context, source, locked = mode) }.onFailure {
            // Keep the host's data editable even when a legacy list exceeds today's limits.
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

    internal fun importJson(context: Context, text: String, locked: String? = null, command: String? = null, acceptUnknown: Boolean = false) {
        val jsonObject = BuilderJson.parse(text)
        val importedValues = parseConfiguration(jsonObject).toMutableMap()
        val newMode = BuilderJson.mode(context, importedValues)
        if (newMode == "action" && !importedValues.stringValue("action").dynamic()) importedValues["action"] = importedValues.stringValue("action").trim().lowercase()
        require((locked == null || locked == newMode) && (command == null || command == importedValues["action"])) {
            context.getString(R.string.inline_json_does_not_match_this_tas_eb09e0f2)
        }
        if (newMode != "action") importedValues.remove("kind")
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
        if (parsedButtons.isNotEmpty() && !importedValues.stringValue("exp_buttons").matches(Regex("%[A-Za-z0-9_]+%?"))) {
            values.remove("exp_buttons")
            buttons.addAll(parsedButtons)
        }
        if (parsedRows.isNotEmpty() && !importedValues.stringValue("exp_rows").matches(Regex("%[A-Za-z0-9_]+%?"))) {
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
        if (fires("tap", if (expandable) "default" else "callback")) callbackEvents += "tap"
        if (fires("long_press", "callback")) callbackEvents += context.getString(R.string.inline_long_unavailable_if_essentia_003c8b1c)
        if (fires("on_open", "callback")) callbackEvents += "open"
    }
    if (mode == "brief" && payload.hasBriefPage() && callback(payload.briefTap())) callbackEvents += context.getString(R.string.inline_tap_when_the_card_page_opens_cb44317a)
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

internal fun BuilderState.warnings(context: Context, allowOpen: Boolean, rules: BuilderRules = rules()): List<String> {
    val payload = rules.payload()
    val warnings = mutableListOf<String>()
    val inactive = rules.inputKeys - payload.keys
    if (inactive.isNotEmpty()) warnings += context.getString(R.string.inline_inactive_103a54ac) + " · " + inactive.joinToString()
    val dynamic = payload.filterValues { it.dynamic() }.keys
    if (dynamic.isNotEmpty()) warnings += context.getString(R.string.inline_conditional_on_tasker_variab_a56aa58f) + " · " + dynamic.joinToString()
    if ("priority" in payload || "priority_override" in payload) warnings += context.getString(R.string.inline_order_11_100_92661a95) + " · priority_override → Essentials → priority"
    if (mode == "brief" && payload.hasBriefPage() && Gestures.tokens(payload.briefTap(), true).any { it in setOf("remove","clear","dismiss","collapse") })
        warnings += context.getString(R.string.inline_this_action_closes_the_page_8835fa87)
    fun tooLong(fieldName: String, maximumLength: Int) { if ((payload[fieldName] ?: "").length > maximumLength) warnings += context.getString(R.string.inline_1_s_maximum_2_s_characters_t_c77206b1, fieldName, maximumLength) }

    fun checkActions(key: String, value: String) {
        val tokens = Gestures.tokens(value, true)
        val ignored = tokens.filter { it !in rules.actions(key) && !it.startsWith("expand:") && !it.dynamic() }
        if (ignored.isNotEmpty()) warnings += "$key · " + context.getString(R.string.inline_no_effect_a38d35e3) + " · " + ignored.joinToString()
        if (tokens.size > 1 && tokens.any { it == "ignore" || it == "default" }) {
            warnings += "$key · " + context.getString(R.string.inline_review_action_order_58d95e93) + " · " + tokens.joinToString(" → ")
        }
    }
    rules.fields.values.filter { it.type == BuilderFieldType.GESTURE && it.key in payload }.forEach { checkActions(it.key, payload.stringValue(it.key)) }
    if ("exp_buttons" in payload) buttons.forEach { checkActions("button", it.actions) }
    if (mode == "action") {
        if (payload["action"].isNullOrBlank()) warnings += context.getString(R.string.inline_choose_an_action_02302009)
        else if (payload["action"] == "batch") {
            if (!payload.stringValue("entries").dynamic() && runCatching { IslandEntries.batch(context, payload, 0) { emptyList() } }.isFailure)
                warnings += context.getString(R.string.inline_entries_must_contain_1_to_23_5c6b8cb5)
        } else if ((payload["action"] ?: "") != "clear" && (payload["action"] ?: "") != "republish" && payload["key"].isNullOrBlank())
            warnings += context.getString(R.string.inline_without_key_the_action_targe_ecd5e264)
        return warnings
    }
    if (payload["key"].isNullOrBlank()) warnings += context.getString(R.string.inline_missing_key_each_new_item_wi_05645e4d)
    runCatching { IslandEntries.validateKey(context, mode, IslandEntries.targetKey(payload)) }
        .onFailure { warnings += it.message.orEmpty() }
    if ((payload["key"] ?: "").length > 40) warnings += context.getString(R.string.inline_key_is_limited_to_40_charact_2854d2cd)

    tooLong("text", 32); tooLong("text2", 32); tooLong("line_start", 120); tooLong("line_end", 120)
    tooLong("subtitle", 120); tooLong("trailing_text", 16)
    if (mode == "brief") tooLong("title", 32)
    if (mode == "option") tooLong("title", 48)

    payload.integerOrNull("exp_progress")?.let { if (it !in 0..100) warnings += context.getString(R.string.inline_exp_progress_will_be_limited_713fcb16) }
    payload.integerOrNull("expanded_timeout_s")?.let { if (it !in 0..86400) warnings += context.getString(R.string.inline_expanded_timeout_s_must_be_b_249a65b7) }
    if (payload.integerOrNull("expanded_timeout_s")?.let { it > 0 } == true && !payload.hasExpanded())
        warnings += context.getString(R.string.inline_expanded_timeout_s_requires_84f3daa1)
    if (payload.integerOrNull("expanded_timeout_s") == 0 && payload.stringValue("on_timeout").isNotBlank())
        warnings += context.getString(R.string.inline_on_timeout_will_not_run_when_27b13b88)
    payload.integerOrNull("exp_height")?.let {
        val range = if (mode == "attach") 40..240 else 80..640
        if (it !in range) warnings += context.getString(R.string.inline_exp_height_must_be_1_s_2_s_d_b54aa468, range.first, range.last)
    }
    payload.integerOrNull("page_height")?.let { if (it !in 80..640) warnings += context.getString(R.string.inline_page_height_will_be_limited_b86464b6) }
    if (mode == "item" && payload.stringValue("compact_cells").isNotBlank() && payload.compactCellConfigurations() == null)
        warnings += context.getString(R.string.inline_compact_cells_requires_a_jso_a214bca0)
    if (mode == "item" && payload.compactCellConfigurations() == null && payload.stringValue("icon_b64").ifBlank { payload.stringValue("emoji") }.isNotBlank() && payload.stringValue("text").isNotBlank() && payload.stringValue("text2").isNotBlank())
        warnings += context.getString(R.string.inline_a_pill_fits_two_cells_the_ic_85d1fcef)
    if (mode == "brief" && payload.hasBriefPage() && payload.briefTap().contains("collapse", true) && buttons.isNotEmpty())
        warnings += context.getString(R.string.inline_the_card_collapses_on_tap_fo_d6c58147)
    if (payload["priority_override"] != null) warnings += context.getString(R.string.inline_priority_lower_numbers_have_f6b39b66)
    if (payload.booleanValue("peek") && payload.booleanValue("expand"))
        warnings += context.getString(R.string.inline_with_both_peek_and_expand_pe_f18a199c)
    if (mode == "item" && payload.booleanValue("expand") && !payload.hasExpanded())
        warnings += context.getString(R.string.inline_expand_requires_an_expanded_90862851)
    if (payload.booleanValue("merge")) warnings += context.getString(R.string.inline_merge_updates_only_supplied_b342f200)
    if (buttons.any { it.label.isNotBlank() && it.actions.isBlank() }) warnings += context.getString(R.string.inline_a_button_without_actions_doe_70658b93)
    listOf("accent", "exp_bg", "exp_text_color").forEach { key ->
        payload[key]?.let { value ->
            if (!value.dynamic() && parseColorValue(value) == null && !(key == "exp_bg" && value.equals("host", true))) {
                warnings += context.getString(R.string.inline_1_s_invalid_color_2_s_ef67e49c, key, value)
            }
        }
    }
    if (payload.stringValue("exp_pages").isNotBlank() && payload.expandedPages() == null)
        warnings += context.getString(R.string.inline_exp_pages_requires_a_json_li_2f076d5e)
    listOf("icon_b64", "line_icon_b64", "trailing_icon_b64", "exp_image_b64").forEach { fieldName ->
        if ((payload[fieldName] ?: "").length > 300_000) warnings += context.getString(R.string.inline_1_s_large_base64_data_reduce_793674a4, fieldName)
    }
    if (payload.booleanValue("dismissible") && "remove" !in Gestures.tokens(payload.stringValue("on_dismiss"), allowOpen)) {
        warnings += context.getString(R.string.inline_dismissible_swiping_keeps_th_d040e6d7)
    }
    if (mode == "attach") warnings += context.getString(R.string.inline_the_host_shows_one_attachmen_01a6e5f6)
    if (mode == "brief" && payload["page"]?.lowercase() == "false") warnings += context.getString(R.string.inline_page_false_disables_card_tap_67e3b831)
    val actionFields = GROUPS.flatMap { it.fields }.filter { it.type == BuilderFieldType.GESTURE }.map { payload.stringValue(it.key) }
    if (!allowOpen && (actionFields + buttons.map { it.actions }).any { "open_app" in Gestures.tokens(it, true) })
        warnings += context.getString(R.string.inline_open_app_falls_back_to_callb_cbf1e6f1)
    return warnings
}
