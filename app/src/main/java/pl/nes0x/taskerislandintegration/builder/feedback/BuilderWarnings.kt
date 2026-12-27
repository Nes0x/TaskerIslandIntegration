package pl.nes0x.taskerislandintegration.builder.feedback

import android.content.Context
import pl.nes0x.islandkit.cards.configuration.CardActionKind
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.ATTACHMENT_HEIGHT_DP
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.Gestures
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.LONG_TEXT_LIMIT
import pl.nes0x.islandkit.cards.configuration.OPTION_TITLE_LIMIT
import pl.nes0x.islandkit.cards.configuration.PANEL_HEIGHT_DP
import pl.nes0x.islandkit.cards.configuration.SHORT_TEXT_LIMIT
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.briefTap
import pl.nes0x.islandkit.cards.configuration.checkEmbeddedImages
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.islandkit.cards.configuration.hasBriefPage
import pl.nes0x.islandkit.cards.configuration.hasExpanded
import pl.nes0x.islandkit.cards.configuration.integerOrNull
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.parseColorValue
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.surfaceField
import pl.nes0x.islandkit.cards.configuration.targetKey
import pl.nes0x.islandkit.cards.configuration.validation.BuilderFieldType
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.islandkit.cards.configuration.validation.modeSchema
import pl.nes0x.islandkit.cards.configuration.validation.validateKey
import pl.nes0x.islandkit.cards.core.R as CoreR
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.actionSummary
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.island.IslandBridge

internal fun BuilderState.warnings(
    context: Context,
    allowOpen: Boolean,
    rules: BuilderRules = rules(),
    includeVariableNote: Boolean = true,
): List<String> {
    val payload = rules.payload()
    val warnings = mutableListOf<String>()
    fun fieldLabel(key: String) = rules.fields[key]?.label?.let(context::getString)
        ?: if (key == "button") context.getString(CoreR.string.inline_buttons_b1d42693) else key
    val inactive = rules.inputKeys - payload.keys - "token"
    fun off(key: String) = values.isDisabled(key)
    fun on(key: String) = values.booleanValue(key)
    if (mode == CardKind.ITEM.wire) {
        if (off("compact_visible")) warnings.add(context.getString(when {
            !off("line_visible") -> R.string.warn_hidden
            rules.surface -> R.string.warn_panel_only
            else -> KitR.string.warn_both_hidden
        }))
        if ("expand" in inactive && on("expand")) warnings.add(Delivery.NO_VIEW.message(context))
        if ("peek" in inactive && on("peek")) warnings.add(if (off("line_visible")) Delivery.NO_LINE.message(context)
            else context.getString(KitR.string.warn_expand_priority))
        if ("text2" in inactive && !off("compact_visible") && "compact_cells" !in payload)
            warnings.add(context.getString(KitR.string.warn_slots))
        if ("compact_cells" in payload && inactive.any { it in setOf("text","text2","emoji","icon_b64") })
            warnings.add(context.getString(KitR.string.warn_cells))
        if (off("expanded") && inactive.any { it != "expand" && surfaceField(it) })
            warnings.add(context.getString(KitR.string.warn_expanded))
        if ("on_timeout" in inactive && payload.integerOrNull("expanded_timeout_s") == 0)
            warnings.add(context.getString(KitR.string.warn_timer))
        if ("on_dismiss" in inactive) warnings.add(context.getString(R.string.warn_swipe))
        if ("long_press" in payload) warnings.add(context.getString(R.string.warn_long_press))
        if (payload.keys.any { it == "text_tone" || it == "text2_tone" })
            warnings.add(context.getString(R.string.warn_tone))
    }
    if (mode == CardKind.BRIEF.wire) {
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
            warnings.add(context.getString(KitR.string.warn_page))
    }
    if (inactive.any { it in setOf("emoji","line_emoji","trailing_emoji") && it.replace("emoji","icon_b64") in payload })
        warnings.add(context.getString(R.string.warn_emoji))
    if ("on_expire" in inactive) warnings.add(context.getString(KitR.string.warn_expire))
    if (rules.surface && "on_page" in inactive) warnings.add(context.getString(KitR.string.warn_pages))
    if (rules.surface && inactive.any { it in setOf("input_action","input_clear","exp_input_button") })
        warnings.add(context.getString(KitR.string.warn_input))
    val dynamic = payload.filterValues { it.dynamic() }.keys
    if (includeVariableNote && dynamic.isNotEmpty()) warnings += context.getString(R.string.inline_conditional_on_tasker_variab_a56aa58f) + " · " + dynamic.joinToString(transform = ::fieldLabel)
    if ("priority" in inactive && "priority_override" in payload) warnings += context.getString(R.string.warn_priority)
    if (mode == CardKind.BRIEF.wire && payload.hasBriefPage()) {
        val closesPage = Gestures.tokens(payload.briefTap(), true).any { it in setOf("remove", "clear", "dismiss", "collapse") }
        if (closesPage) warnings += context.getString(
            if (buttons.isEmpty()) R.string.inline_this_action_closes_the_page_8835fa87
            else R.string.inline_the_card_collapses_on_tap_fo_d6c58147
        )
    }
    fun checkActions(key: String, value: String) {
        val tokens = Gestures.tokens(value, true)
        val available = rules.actions(key)
        val ignored = tokens.filter { it !in available && !it.startsWith(CardActionKind.EXPAND_TARGET.token) && !it.dynamic() }
        if (ignored.isNotEmpty()) warnings += "${fieldLabel(key)} · " + context.getString(R.string.inline_no_effect_a38d35e3) + " · " + actionSummary(context, ignored.joinToString("+"))
        if (tokens.size > 1 && tokens.any { it == "ignore" || it == "default" }) {
            warnings += "${fieldLabel(key)} · " + context.getString(R.string.inline_review_action_order_58d95e93) + " · " + actionSummary(context, tokens.joinToString("+"))
        }
    }
    rules.fields.values.filter { it.type == BuilderFieldType.GESTURE && it.key in payload }.forEach { checkActions(it.key, payload.stringValue(it.key)) }
    if ("exp_buttons" in payload) buttons.forEach { checkActions("button", it.actions) }
    if (mode == CardCommand.MODE) {
        if (payload[CardCommand.FIELD].isNullOrBlank()) return warnings
        if (!allowOpen && requestsAppOpening(payload)) warnings += Delivery.BLOCKED.message(context)
        if (payload[CardCommand.FIELD] == "batch") {
            if (!payload.stringValue("entries").dynamic() && rules.batch.normalized == null)
                warnings += context.getString(R.string.inline_entries_must_contain_1_to_23_5c6b8cb5)
        } else if (payload[CardCommand.FIELD] !in setOf("clear", "republish") && payload["key"].isNullOrBlank())
            warnings += context.getString(R.string.inline_without_key_the_action_targe_ecd5e264)
        return warnings
    }
    if (payload["key"].isNullOrBlank()) warnings += context.getString(R.string.inline_missing_key_each_new_item_wi_05645e4d)
    runCatching { validateKey(context, mode, targetKey(payload)) }
        .onFailure { warnings += it.message.orEmpty() }
    payload.integerOrNull("exp_progress")?.let { if (it !in 0..100) warnings += context.getString(R.string.inline_exp_progress_will_be_limited_713fcb16) }
    payload.integerOrNull("expanded_timeout_s")?.let { if (it !in 0..86400) warnings += context.getString(R.string.inline_expanded_timeout_s_must_be_b_249a65b7) }
    if (payload.integerOrNull("expanded_timeout_s")?.let { it > 0 } == true && !payload.hasExpanded())
        warnings += context.getString(R.string.inline_expanded_timeout_s_requires_84f3daa1)
    payload.integerOrNull("exp_height")?.let {
        val range = if (mode == CardKind.ATTACH.wire) ATTACHMENT_HEIGHT_DP else PANEL_HEIGHT_DP
        if (it !in range) warnings += context.getString(R.string.inline_exp_height_must_be_1_s_2_s_d_b54aa468, range.first, range.last)
    }
    payload.integerOrNull("page_height")?.let { if (it !in PANEL_HEIGHT_DP) warnings += context.getString(R.string.inline_page_height_will_be_limited_b86464b6) }
    val cells = rules.cells.takeIf { "compact_cells" in payload }
    if (mode == CardKind.ITEM.wire && payload.stringValue("compact_cells").isNotBlank() &&
        "compact_cells" !in dynamic && cells == null)
        warnings += context.getString(R.string.inline_compact_cells_requires_a_jso_a214bca0)
    fun tooLong(value: String, limit: Int) = value.length > limit && !value.dynamic()
    if (cells.orEmpty().any { tooLong(it.stringValue("text"), SHORT_TEXT_LIMIT) })
        warnings += context.getString(R.string.warn_cell_text_limit)
    if (tooLong(payload.stringValue("match_title"), LONG_TEXT_LIMIT))
        warnings += context.getString(R.string.warn_track_title_limit)
    if (mode == CardKind.OPTION.wire && payload.stringValue("title").isBlank() && tooLong(payload.stringValue("text"), OPTION_TITLE_LIMIT))
        warnings += context.getString(R.string.warn_switch_title_limit)
    if (mode == CardKind.ITEM.wire && payload.booleanValue("expand") && !payload.hasExpanded())
        warnings += context.getString(R.string.inline_expand_requires_an_expanded_90862851)
    if (payload.booleanValue("merge")) warnings += context.getString(R.string.inline_merge_updates_only_supplied_b342f200)
    listOf("accent", "exp_bg", "exp_text_color").forEach { key ->
        payload[key]?.let { value ->
            if (!value.dynamic() && parseColorValue(value) == null && !(key == "exp_bg" && value.equals("host", true))) {
                warnings += context.getString(R.string.inline_1_s_invalid_color_2_s_ef67e49c, fieldLabel(key), value)
            }
        }
    }
    if (payload.stringValue("exp_pages").isNotBlank() && "exp_pages" !in dynamic && rules.pages == null)
        warnings += context.getString(R.string.inline_exp_pages_requires_a_json_li_2f076d5e)
    if (checkEmbeddedImages(payload).omitted) warnings += context.getString(KitR.string.image_size_field_warning)
    if (payload.booleanValue("dismissible") && "remove" !in Gestures.tokens(payload.stringValue("on_dismiss"), allowOpen)) {
        warnings += context.getString(R.string.inline_dismissible_swiping_keeps_th_d040e6d7)
    }
    if (!allowOpen && requestsAppOpening(payload))
        warnings += context.getString(R.string.inline_open_app_falls_back_to_callb_cbf1e6f1)
    return warnings.distinct()
}

internal fun BuilderState.requestsAppOpening(payload: IslandConfiguration): Boolean {
    if (mode == CardCommand.MODE) return payload[CardCommand.FIELD] == "open_app"
    fun opensApp(actions: String) = "open_app" in Gestures.tokens(actions, true)
    return payload.any { (key, value) -> modeSchema(mode).fields[key]?.type == BuilderFieldType.GESTURE && opensApp(value) } ||
        ("exp_buttons" in payload && buttons.any { opensApp(it.actions) })
}
