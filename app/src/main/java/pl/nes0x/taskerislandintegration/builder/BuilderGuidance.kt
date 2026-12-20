package pl.nes0x.taskerislandintegration

internal fun IslandConfiguration.hasLineContent(): Boolean =
    listOf("line_start", "line_end", "line_emoji", "line_icon_b64", "text", "emoji", "icon_b64")
        .any { stringValue(it).isNotBlank() }

/** Only report a definite draft conflict when it does not depend on a Tasker value. */
internal fun afterSendLineHint(draft: IslandConfiguration): Int? = when {
    draft.isDisabled("line_visible") ->
        if (draft.booleanValue("peek")) R.string.line_hint_disabled else null
    !draft.isDisabled("expanded") && listOf("peek", "expand").all {
        draft.booleanValue(it) || draft.stringValue(it).dynamic()
    } && listOf("peek", "expand").any { draft.stringValue(it).dynamic() } -> R.string.after_send_variable_conflict
    draft.stringValue("line_visible").dynamic() || draft.stringValue("peek").dynamic() ||
        (draft.stringValue("expand").dynamic() || (draft.booleanValue("expand") && draft.stringValue("expanded").dynamic())) -> R.string.builder_hint_tasker_value
    draft.booleanValue("expand") && !draft.isDisabled("expanded") ->
        if (draft.booleanValue("peek")) R.string.warn_expand_priority else null
    !draft.booleanValue("peek") -> R.string.line_hint_enable_after_send
    !draft.hasLineContent() -> R.string.line_hint_add_content
    else -> R.string.line_hint_host_controls
}

internal fun visibilityConflict(mode: String, draft: IslandConfiguration): Int? = when {
    mode == "item" && draft.isDisabled("compact_visible") && draft.isDisabled("line_visible") ->
        R.string.warn_both_hidden
    mode == "item" && draft.isDisabled("expanded") && draft.any { (key, value) ->
        value.isNotBlank() && (key == "expand" && draft.booleanValue(key) || key.startsWith("exp_"))
    } -> R.string.warn_expanded
    mode == "brief" && draft.isDisabled("page") && draft.any { (key, value) ->
        value.isNotBlank() && key.startsWith("exp_")
    } -> R.string.warn_page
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
        R.string.inline_gestures_fb680a14 ->
            if (inactive("on_dismiss") && !draft.stringValue("dismissible").dynamic()) add(R.string.warn_swipe)
        R.string.inline_updates_and_expiry_4c74f8c2 ->
            if (inactive("on_expire") && !draft.stringValue("expire_s").dynamic()) add(R.string.warn_expire)
    }
}
