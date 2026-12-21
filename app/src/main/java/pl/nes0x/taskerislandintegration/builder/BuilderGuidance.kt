package pl.nes0x.taskerislandintegration.builder

import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.integerOrNull
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.surfaceField
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules

internal fun IslandConfiguration.hasLineContent(): Boolean =
    listOf("line_start", "line_end", "line_emoji", "line_icon_b64", "text", "emoji", "icon_b64")
        .any { stringValue(it).isNotBlank() }

/** Only report a definite draft conflict when it does not depend on a Tasker value. */
internal fun afterSendLineHint(draft: IslandConfiguration, rules: BuilderRules = BuilderRules("item", draft)): Int? {
    val peek = draft.booleanValue("peek")
    if (draft.isDisabled("line_visible")) return if (peek) R.string.line_hint_disabled else null
    val variablePeek = draft.stringValue("peek").dynamic()
    val canExpand = rules.surface
    val expand = canExpand && draft.booleanValue("expand")
    val variableExpand = canExpand && draft.stringValue("expand").dynamic()
    return when {
        (variablePeek && (expand || variableExpand)) || (peek && variableExpand) -> R.string.after_send_variable_conflict
        draft.stringValue("line_visible").dynamic() || variablePeek || variableExpand ||
            (expand && draft.stringValue("expanded").dynamic()) -> R.string.builder_hint_tasker_value
        expand -> if (peek) R.string.warn_expand_priority else null
        !peek -> R.string.line_hint_enable_after_send
        !draft.hasLineContent() -> R.string.line_hint_add_content
        else -> R.string.line_hint_host_controls
    }
}

internal fun visibilityConflict(mode: String, draft: IslandConfiguration): Int? = when {
    mode == "item" && draft.isDisabled("compact_visible") && draft.isDisabled("line_visible") &&
        !BuilderRules(mode, draft).surface -> R.string.warn_both_hidden
    mode == "item" && draft.isDisabled("expanded") && draft.any { (key, value) ->
        value.isNotBlank() && (key == "expand" && draft.booleanValue(key) || key.startsWith("exp_"))
    } -> R.string.warn_expanded
    mode == "brief" && draft.isDisabled("page") -> {
        val rules = BuilderRules(mode, draft)
        R.string.warn_page.takeIf {
            draft.any { (key, value) ->
                value.isNotBlank() && key in rules.fields && surfaceField(key) && !rules.active(key)
            }
        }
    }
    else -> null
}

internal fun groupConflicts(group: Int, draft: IslandConfiguration, rules: BuilderRules): List<Int> = buildList {
    fun entered(key: String) = draft.stringValue(key).isNotBlank()
    fun inactive(key: String) = entered(key) && !rules.active(key)
    when (group) {
        R.string.inline_pill_4b10a36b -> if (!draft.isDisabled("compact_visible")) {
            if (entered("compact_cells") && !draft.stringValue("compact_cells").dynamic() &&
                listOf("text", "text2", "emoji", "icon_b64").any(::inactive)) add(R.string.warn_cells)
            else if (!entered("compact_cells") && inactive("text2")) add(R.string.warn_slots)
        }
        R.string.inline_expansion_timer_23431f0c ->
            if (inactive("on_timeout") && draft.integerOrNull("expanded_timeout_s") == 0) add(R.string.warn_timer)
        R.string.builder_view_pages ->
            if (inactive("on_page") && !draft.stringValue("exp_pages").dynamic()) add(R.string.warn_pages)
        R.string.builder_view_input ->
            if (listOf("input_action", "exp_input_button").any(::inactive)) add(R.string.warn_input)
        R.string.builder_panel_gestures ->
            if (inactive("on_dismiss") && !draft.stringValue("dismissible").dynamic()) add(R.string.warn_swipe)
        R.string.inline_updates_and_expiry_4c74f8c2 ->
            if (inactive("on_expire") && !draft.stringValue("expire_s").dynamic()) add(R.string.warn_expire)
    }
}

internal enum class BuilderOptionCategory { PILL, BRIEF, PANEL }

internal fun builderOptionCategory(group: Int): BuilderOptionCategory? = when (group) {
    R.string.inline_pill_4b10a36b, R.string.inline_custom_pill_layout_417b4a21,
    R.string.builder_pill_position_priority -> BuilderOptionCategory.PILL
    R.string.inline_brief_row_appearance_97c7870d,
    R.string.inline_brief_tap_and_page_e1639034 -> BuilderOptionCategory.BRIEF
    R.string.inline_expansion_timer_23431f0c, R.string.inline_view_content_13abc8d5,
    R.string.builder_view_pages, R.string.builder_view_input, R.string.inline_buttons_b1d42693,
    R.string.inline_appearance_and_size_aecf0745, R.string.builder_brief_page, R.string.builder_panel_gestures,
    R.string.builder_view_events, R.string.inline_attachment_below_player_aa9133c0 -> BuilderOptionCategory.PANEL
    else -> null
}

internal fun hasPanelOptions(rules: BuilderRules) = rules.surface || rules.cardSurface
