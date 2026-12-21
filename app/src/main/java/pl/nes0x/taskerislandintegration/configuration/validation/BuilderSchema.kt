package pl.nes0x.taskerislandintegration.configuration.validation

import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.entryLimits

/**
 * Kreator JSON-a dla Taskera. Wszystko, co kreator wie o polach, jest w tablicy GROUPS poniżej
 * (to ten sam zestaw co w DOCS.md). Wynik to `json:{...}` w jednej linii, gotowy do wklejenia
 * w Tasker → System → Send Intent → Extra.
 */

internal enum class BuilderFieldType { TEXT, MULTI, INT, DECIMAL, COLOR, BOOL, CHOICE, GESTURE, BUTTONS, ROWS }

internal class BuilderField(
    val key: String,
    val label: Int,
    val type: BuilderFieldType,
    val help: Int = 0,
    val options: List<String> = emptyList(),
)

internal class BuilderGroup(val title: Int, val kinds: Set<String>, val startOpen: Boolean, val fields: List<BuilderField>)

internal val TONES = listOf("accent", "alert", "none")
internal val ACTION_HELP = linkedMapOf(
    "callback" to R.string.inline_send_the_gesture_name_item_t_9d03939c,
    "collapse" to R.string.inline_collapse_the_island_for_an_i_d6cfb1d8,
    "ignore" to R.string.inline_skip_this_action_used_alone_058a1980,
    "default" to R.string.inline_use_essentials_defaults_expa_6a138d1f,
    "expand" to R.string.inline_expand_this_item_use_expand_0a2f0b45,
    "dismiss" to R.string.inline_close_the_current_item_or_br_828f0d7e,
    "remove" to R.string.inline_remove_this_item_and_update_e865d2d1,
    "peek" to R.string.inline_show_the_current_line_essent_50486bbd,
    "keep_alive" to R.string.inline_delay_automatic_collapse_6f664029,
    "clear" to R.string.inline_remove_all_saved_items_cards_88e2a0cf,
    "open_app" to R.string.inline_open_tasker_island_integrati_345243e6,
)
internal val MODES = listOf(
    "item" to R.string.inline_pill_4b10a36b,
    "brief" to R.string.inline_brief_card_ad60bbee,
    "attach" to R.string.inline_audio_attachment_49344fe4,
    "option" to R.string.inline_switch_b512e941,
    "action" to R.string.inline_command_58bbd39f,
)

private val ITEM = setOf("item")
internal val VIEW = setOf("item", "brief", "attach")
private val NOT_ACTION = entryLimits.keys

private fun gesture(key: String, label: Int, help: Int) = BuilderField(key, label, BuilderFieldType.GESTURE, help)

internal val GROUPS: List<BuilderGroup> = listOf(
    BuilderGroup(R.string.inline_action_e2921b20, setOf("action"), true, listOf(
        BuilderField("action", R.string.inline_command_58bbd39f, BuilderFieldType.CHOICE, R.string.inline_choose_what_to_do_with_islan_fecaac00,
            listOf("remove", "clear", "expand", "collapse", "dismiss", "peek", "keep_alive", "republish", "open_app", "batch")),
        BuilderField("kind", R.string.inline_item_type_e03a0a34, BuilderFieldType.CHOICE, R.string.inline_choose_the_type_of_item_to_c_a379e1b8, entryLimits.keys.toList()),
        BuilderField("key", R.string.inline_identifier_94d2ff5f, BuilderFieldType.TEXT, R.string.inline_enter_the_identifier_of_the_e9be7e54),
        BuilderField("entries", R.string.inline_items_to_send_8aa196fd, BuilderFieldType.MULTI, R.string.inline_add_1_23_items_to_save_and_p_e0c18166),
        BuilderField("peek_ms", R.string.inline_line_duration_ms_ab1c9a18, BuilderFieldType.INT, R.string.inline_1000_8000_ms_1_8_seconds_ent_2b831722),
        BuilderField("token", R.string.inline_access_token_8c39b13c, BuilderFieldType.TEXT, R.string.inline_required_for_api_intents_unl_48225a87),
    )),
    BuilderGroup(R.string.inline_general_4847f71b, NOT_ACTION, true, listOf(
        BuilderField("key", R.string.inline_identifier_94d2ff5f, BuilderFieldType.TEXT, R.string.inline_give_the_item_an_id_such_as_c006808f),
        BuilderField("data", R.string.inline_extra_data_for_tasker_123b51b4, BuilderFieldType.TEXT, R.string.inline_enter_a_task_name_or_other_t_92cd4718),
        BuilderField("token", R.string.inline_access_token_8c39b13c, BuilderFieldType.TEXT, R.string.inline_required_for_api_intents_unl_48225a87),
    )),
    BuilderGroup(R.string.builder_update_item, NOT_ACTION, false, listOf(
        BuilderField("merge", R.string.inline_update_supplied_fields_only_a1da7613, BuilderFieldType.BOOL, R.string.inline_enable_to_change_only_the_su_bf9e0dce),
    )),
    BuilderGroup(R.string.inline_updates_and_expiry_4c74f8c2, VIEW, false, listOf(
        BuilderField("expire_s", R.string.inline_remove_after_s_529b2163, BuilderFieldType.INT, R.string.inline_remove_the_saved_item_after_d016516d),
        gesture("on_expire", R.string.inline_on_expiry_60b5362b, R.string.inline_choose_an_action_when_the_it_e1f477a3),
    )),
    BuilderGroup(R.string.inline_updates_and_expiry_4c74f8c2, setOf("option"), false, listOf(
        BuilderField("expire_s", R.string.inline_remove_after_s_529b2163, BuilderFieldType.INT, R.string.inline_remove_the_saved_item_after_d016516d),
        gesture("on_expire", R.string.inline_on_expiry_60b5362b, R.string.inline_choose_an_action_when_the_sw_86b8114e),
    )),
    BuilderGroup(R.string.inline_pill_4b10a36b, ITEM, true, listOf(
        BuilderField("emoji", R.string.inline_emoji_icon_85c7ffb2, BuilderFieldType.TEXT, R.string.inline_emoji_displayed_on_the_pill_0d54ba4f),
        BuilderField("icon_b64", R.string.inline_custom_icon_base64_9c5da66f, BuilderFieldType.MULTI, R.string.inline_paste_a_base64_encoded_png_t_82e09814),
        BuilderField("text", R.string.inline_pill_text_90f6dd87, BuilderFieldType.TEXT, R.string.inline_short_information_next_to_th_e7c1793d),
        BuilderField("text2", R.string.inline_second_text_d894398a, BuilderFieldType.TEXT, R.string.inline_additional_pill_text_up_to_3_a2f9b007),
        BuilderField("text_tone", R.string.inline_first_text_tint_3709e10c, BuilderFieldType.CHOICE, R.string.inline_for_compatible_essentials_ve_9fd58503, TONES),
        BuilderField("text2_tone", R.string.inline_second_text_tint_a463a002, BuilderFieldType.CHOICE, R.string.inline_for_compatible_essentials_ve_9fd58503, TONES),
        BuilderField("icon_tone", R.string.inline_pill_icon_tint_30bdc967, BuilderFieldType.CHOICE, R.string.inline_set_the_pill_icon_tint_indep_ecbb8961, TONES),
        BuilderField("solo_only", R.string.inline_first_text_only_when_alone_1b92ca7b, BuilderFieldType.BOOL, R.string.inline_show_the_first_text_only_whe_27c2d82b),
        BuilderField("text2_solo_only", R.string.inline_second_text_only_when_alone_7e7a4923, BuilderFieldType.BOOL, R.string.inline_show_the_second_text_only_wh_c2d8656b),
        BuilderField("icon_solo_only", R.string.inline_icon_only_when_alone_e2c02312, BuilderFieldType.BOOL, R.string.inline_show_the_icon_only_when_this_20c56881),
        BuilderField("compact_visible", R.string.inline_show_pill_809940d5, BuilderFieldType.BOOL, R.string.inline_turn_off_to_keep_this_item_o_5e45c902),
    )),
    BuilderGroup(R.string.builder_pill_position_priority, ITEM, false, listOf(
        BuilderField("placement", R.string.inline_placement_33536f11, BuilderFieldType.CHOICE, R.string.inline_pinned_positioned_closer_to_e3302980, listOf("dynamic", "pinned")),
        BuilderField("priority", R.string.inline_priority_b6bcf758, BuilderFieldType.INT, R.string.inline_determines_which_items_take_85049037),
        BuilderField("priority_override", R.string.inline_override_priority_87440d88, BuilderFieldType.INT, R.string.inline_use_e_g_15_to_temporarily_ov_c0f48ddd),
    )),
    BuilderGroup(R.string.inline_custom_pill_layout_417b4a21, ITEM, false, listOf(
        BuilderField("compact_cells", R.string.inline_custom_pill_cells_fb2ed2ab, BuilderFieldType.MULTI,
            R.string.inline_create_one_or_two_cells_each_1c541ee6),
    )),
    BuilderGroup(R.string.inline_line_and_actions_after_sendi_9e9c5b1f, ITEM, false, listOf(
        BuilderField("line_visible", R.string.inline_show_line_475147c5, BuilderFieldType.BOOL, R.string.inline_the_line_is_a_short_wider_in_577abd02),
        BuilderField("line_tone", R.string.inline_line_icon_tint_f7744260, BuilderFieldType.CHOICE, R.string.inline_change_the_icon_tint_in_the_fa6812a9, TONES),
        BuilderField("line_emoji", R.string.inline_line_emoji_abc35213, BuilderFieldType.TEXT, R.string.inline_separate_emoji_on_the_line_l_a67b1df6),
        BuilderField("line_icon_b64", R.string.inline_base64_line_icon_186da059, BuilderFieldType.MULTI, R.string.inline_a_custom_base64_png_replaces_18e0b20c),
        BuilderField("line_start", R.string.inline_line_start_34fe97da, BuilderFieldType.TEXT, R.string.inline_text_on_the_left_of_the_line_11b98c47),
        BuilderField("line_end", R.string.inline_line_end_1df16211, BuilderFieldType.TEXT, R.string.inline_extra_information_on_the_rig_77f09187),
        BuilderField("peek", R.string.inline_peek_after_sending_e2133952, BuilderFieldType.BOOL, R.string.inline_request_a_brief_line_display_b5f31c09),
        BuilderField("peek_ms", R.string.inline_line_duration_ms_ab1c9a18, BuilderFieldType.INT, R.string.inline_1000_8000_ms_1_8_seconds_ent_2b831722),
    )),
    BuilderGroup(R.string.builder_shared_colors, ITEM, false, listOf(
        BuilderField("tone", R.string.inline_default_icon_tint_ae20abe1, BuilderFieldType.CHOICE, R.string.inline_set_the_default_icon_tint_ov_0569cecf, TONES),
        BuilderField("accent", R.string.inline_accent_color_6860f97f, BuilderFieldType.COLOR, R.string.inline_item_progress_and_button_col_deee680d),
    )),
    BuilderGroup(R.string.inline_brief_card_ad60bbee, setOf("brief"), true, listOf(
        BuilderField("title", R.string.inline_card_title_a29b34d2, BuilderFieldType.TEXT, R.string.inline_up_to_32_characters_in_the_c_e6ff7677),
        BuilderField("subtitle", R.string.inline_subtitle_34dc44cc, BuilderFieldType.TEXT, R.string.inline_up_to_120_characters_in_the_ca0917e4),
    )),
    BuilderGroup(R.string.inline_brief_row_appearance_97c7870d, setOf("brief"), false, listOf(
        BuilderField("emoji", R.string.inline_emoji_icon_85c7ffb2, BuilderFieldType.TEXT, R.string.inline_emoji_on_the_left_of_the_car_1ad4f821),
        BuilderField("icon_b64", R.string.inline_custom_icon_base64_9c5da66f, BuilderFieldType.MULTI, R.string.inline_paste_a_base64_encoded_png_t_6ae16077),
        BuilderField("shape", R.string.inline_card_shape_sdk, BuilderFieldType.CHOICE, R.string.inline_card_shape_help_sdk, listOf("wide", "square")),
        BuilderField("draws_content", R.string.inline_draw_card_content, BuilderFieldType.BOOL, R.string.inline_draw_card_content_help),
        BuilderField("trailing_text", R.string.inline_right_side_text_f1472daa, BuilderFieldType.TEXT, R.string.inline_right_text_up_to_16_characte_3c36940f),
        BuilderField("trailing_emoji", R.string.inline_right_side_emoji_icon_5a0b52f8, BuilderFieldType.TEXT, R.string.inline_right_icon_9b3054f4),
        BuilderField("trailing_icon_b64", R.string.inline_custom_right_icon_base64_e9569114, BuilderFieldType.MULTI, R.string.inline_base64_right_icon_fcae7c82),
        BuilderField("tone", R.string.inline_left_icon_tint_bc70d84d, BuilderFieldType.CHOICE, R.string.inline_change_the_tint_of_the_card_34e30201, TONES),
        BuilderField("trailing_tone", R.string.inline_right_icon_tint_2d0540cc, BuilderFieldType.CHOICE, R.string.inline_right_icon_tint_text_uses_es_b2fd29b7, TONES),
        BuilderField("text", R.string.inline_fallback_title_a5040ebe, BuilderFieldType.TEXT, R.string.inline_shown_when_the_card_title_is_e46047f0),
    )),
    BuilderGroup(R.string.inline_brief_tap_and_page_e1639034, setOf("brief"), true, listOf(
        BuilderField("page", R.string.inline_enable_card_page_f5236807, BuilderFieldType.BOOL, R.string.inline_enable_to_open_the_brief_car_ab32ca6e),
        gesture("brief_tap", R.string.inline_on_card_tap_20bf2d80, R.string.inline_choose_what_happens_after_th_fd3d32e2),
        gesture("card_tap", R.string.inline_card_tap_action_sdk, R.string.inline_card_tap_action_help_sdk),
    )),
    BuilderGroup(R.string.builder_brief_page, setOf("brief"), false, listOf(
        BuilderField("page_header", R.string.inline_use_card_header_6f6bc2ae, BuilderFieldType.BOOL, R.string.inline_fill_a_missing_page_title_or_12930668),
        BuilderField("page_height", R.string.inline_initial_page_height_6063e6cf, BuilderFieldType.INT, R.string.inline_80_640_dp_essentials_adjusts_5f63a9e2),
    )),
    BuilderGroup(R.string.inline_attachment_below_player_aa9133c0, setOf("attach"), true, listOf(
        BuilderField("match_title", R.string.inline_track_title_710fdcc4, BuilderFieldType.TEXT, R.string.inline_enter_the_track_title_this_p_d37e1ca3),
        BuilderField("beat_ms", R.string.inline_glow_period_ms_961be7f2, BuilderFieldType.DECIMAL, R.string.inline_glow_cycle_duration_250_2000_7bb0c50e),
        BuilderField("beat_offset_ms", R.string.inline_glow_beat_offset_ms_5158d448, BuilderFieldType.DECIMAL, R.string.inline_shift_the_timing_of_the_puls_4043ddc9),
        BuilderField("moving_lights", R.string.inline_moving_lights_4ef8d08f, BuilderFieldType.BOOL, R.string.inline_turn_off_to_keep_the_glow_st_6a1b5c50),
    )),
    BuilderGroup(R.string.inline_option_16dc3084, setOf("option"), true, listOf(
        BuilderField("title", R.string.inline_switch_label_9130c3fb, BuilderFieldType.TEXT, R.string.inline_switch_label_up_to_48_charac_b2559b2e),
        BuilderField("text", R.string.inline_fallback_title_6b7d6ad9, BuilderFieldType.TEXT, R.string.inline_shown_when_the_switch_label_816bd54d),
        BuilderField("checked", R.string.inline_initial_state_bcc18ca8, BuilderFieldType.BOOL, R.string.inline_choose_whether_the_switch_st_6bcf316e),
    )),
    BuilderGroup(R.string.inline_item_view_b3582fa1, ITEM, false, listOf(
        BuilderField("expanded", R.string.inline_expanded_view_ef24362a, BuilderFieldType.BOOL, R.string.inline_enable_a_larger_panel_that_c_707d4205),
        BuilderField("expand", R.string.inline_expand_after_sending_d5e1ef95, BuilderFieldType.BOOL, R.string.inline_request_the_expanded_view_im_502fbc82),
    )),
    BuilderGroup(R.string.inline_expansion_timer_23431f0c, ITEM, false, listOf(
        BuilderField("expanded_timeout_s", R.string.inline_expanded_duration_s_ad7ba371, BuilderFieldType.INT,
            R.string.inline_after_this_many_seconds_from_f4433e81),
        gesture("on_timeout", R.string.inline_on_timeout_3ffa7150, R.string.inline_choose_what_happens_when_the_e363762b),
    )),
    BuilderGroup(R.string.inline_view_content_13abc8d5, VIEW, false, listOf(
        BuilderField("exp_emoji", R.string.inline_large_emoji_icon_7f0e846f, BuilderFieldType.TEXT, R.string.inline_large_emoji_at_the_top_e4bcfc94),
        BuilderField("exp_icon_b64", R.string.inline_large_emoji_icon_7f0e846f, BuilderFieldType.TEXT),
        BuilderField("exp_title", R.string.inline_view_title_d7efa07f, BuilderFieldType.TEXT, R.string.inline_bold_heading_in_the_larger_p_4b9d2e8b),
        BuilderField("exp_body", R.string.inline_view_description_91892d02, BuilderFieldType.MULTI, R.string.inline_main_panel_content_enter_a_l_f82f7981),
        BuilderField("exp_image_b64", R.string.inline_view_image_base64_abfd3d55, BuilderFieldType.MULTI, R.string.inline_base64_image_up_to_180_dp_hi_32e1fdce),
        BuilderField("exp_progress", R.string.inline_progress_118079a6, BuilderFieldType.INT, R.string.inline_progress_bar_value_from_0_to_7621c58a),
        BuilderField("exp_progress_label", R.string.inline_progress_label_a36c45bf, BuilderFieldType.TEXT, R.string.inline_label_above_the_bar_requires_4c476414),
        BuilderField("exp_rows", R.string.inline_information_rows_4ab5aef4, BuilderFieldType.ROWS, R.string.inline_add_label_value_pairs_e_g_te_cb3c65b2),
    )),
    BuilderGroup(R.string.builder_view_pages, VIEW, false, listOf(
        BuilderField("exp_pages", R.string.inline_content_pages_53b5dc3e, BuilderFieldType.MULTI, R.string.inline_add_up_to_eight_pages_naviga_21b619ee),
        gesture("on_page", R.string.inline_on_page_change_7379ea04, R.string.inline_choose_an_action_after_navig_43ecda10),
    )),
    BuilderGroup(R.string.builder_view_input, VIEW, false, listOf(
        BuilderField("exp_input", R.string.inline_text_input_hint_a53d35df, BuilderFieldType.TEXT, R.string.inline_enter_e_g_add_a_note_to_add_efe524e6),
        BuilderField("exp_input_button", R.string.inline_text_input_button_label_84b9995c, BuilderFieldType.TEXT, R.string.inline_input_button_label_defaults_9395f8b7),
        BuilderField("input_clear", R.string.inline_clear_after_sending_8c515041, BuilderFieldType.BOOL, R.string.inline_the_input_is_cleared_after_s_072ed98b),
        gesture("input_action", R.string.inline_on_text_submission_6d936e18, R.string.inline_choose_what_happens_when_inp_438d5513),
    )),
    BuilderGroup(R.string.inline_buttons_b1d42693, VIEW, false, listOf(
        BuilderField("exp_buttons", R.string.inline_view_buttons_1f4ed7db, BuilderFieldType.BUTTONS),
        BuilderField("exp_button_columns", R.string.inline_buttons_per_row_ac89fb42, BuilderFieldType.CHOICE, R.string.inline_defaults_to_2_on_brief_pages_2e7d66f2, listOf("1", "2", "3", "4")),
    )),
    BuilderGroup(R.string.inline_appearance_and_size_aecf0745, ITEM, false, listOf(
        BuilderField("exp_height", R.string.inline_height_dp_84464c55, BuilderFieldType.INT, R.string.inline_initial_view_height_80_640_d_b38c6afc),
        BuilderField("exp_bg", R.string.inline_view_background_color_ede0b3f6, BuilderFieldType.COLOR, R.string.inline_enter_a_color_such_as_101820_f4aa76c7),
        BuilderField("exp_text_color", R.string.inline_view_text_color_13568e9e, BuilderFieldType.COLOR, R.string.inline_enter_a_text_color_e_g_fffff_7c2d3001),
    )),
    BuilderGroup(R.string.inline_appearance_and_size_aecf0745, setOf("brief", "attach"), false, listOf(
        BuilderField("exp_height", R.string.inline_height_dp_84464c55, BuilderFieldType.INT, R.string.inline_initial_view_height_80_640_d_b38c6afc),
        BuilderField("exp_bg", R.string.inline_view_background_color_ede0b3f6, BuilderFieldType.COLOR, R.string.inline_enter_a_color_such_as_101820_f4aa76c7),
        BuilderField("exp_text_color", R.string.inline_view_text_color_13568e9e, BuilderFieldType.COLOR, R.string.inline_enter_a_text_color_e_g_fffff_7c2d3001),
        BuilderField("accent", R.string.inline_accent_color_6860f97f, BuilderFieldType.COLOR, R.string.inline_item_progress_and_button_col_deee680d),
    )),
    BuilderGroup(R.string.inline_gestures_fb680a14, ITEM, false, listOf(
        gesture("tap", R.string.inline_tap_1b5e4516, R.string.inline_choose_what_happens_on_tap_b_220c63d0),
        gesture("long_press", R.string.inline_long_press_ce20c8c4, R.string.inline_action_when_holding_the_item_7aa0610b),
        gesture("on_open", R.string.inline_on_open_f551468d, R.string.inline_action_when_essentials_deleg_5265c3e8),
    )),
    BuilderGroup(R.string.builder_panel_gestures, ITEM, false, listOf(
        gesture("expanded_tap", R.string.inline_background_tap_00675d1c, R.string.inline_action_on_tapping_the_expand_0ab620cc),
        BuilderField("dismissible", R.string.inline_allow_swipe_dismissal_777a228b, BuilderFieldType.BOOL, R.string.inline_allow_swiping_away_the_expan_b3eab170),
        gesture("on_dismiss", R.string.inline_on_swipe_dismissal_6808316f, R.string.inline_choose_what_happens_after_th_024927e0),
    )),
    BuilderGroup(R.string.builder_view_events, ITEM, false, listOf(
        gesture("on_shown", R.string.inline_on_shown_f06d50ae, R.string.inline_run_an_action_when_the_expan_9cde9b7d),
        gesture("on_hidden", R.string.inline_on_hidden_f8a79b7e, R.string.inline_run_an_action_when_the_expan_0c7310b3),
    )),
    BuilderGroup(R.string.builder_panel_gestures, setOf("brief", "attach"), false, listOf(
        gesture("expanded_tap", R.string.inline_background_tap_00675d1c, R.string.inline_action_on_tapping_the_panel_811fb927),
    )),
    BuilderGroup(R.string.builder_view_events, setOf("brief", "attach"), false, listOf(
        gesture("on_shown", R.string.inline_on_shown_f06d50ae, R.string.inline_run_an_action_when_the_panel_9e2026cf),
        gesture("on_hidden", R.string.inline_on_hidden_f8a79b7e, R.string.inline_run_an_action_when_the_panel_a6dfb0b0),
    )),
)

internal fun modeLabelResource(mode: String): Int? = MODES.firstOrNull { it.first == mode }?.second

private val BASIC_FIELDS = mapOf(
    "item" to setOf("key", "text", "emoji"),
    "brief" to setOf("key", "title", "subtitle", "emoji", "brief_tap"),
    "attach" to setOf("key", "match_title", "exp_title", "exp_body"),
    "option" to setOf("key", "title", "checked"),
    "action" to setOf("action", "kind", "key", "peek_ms", "entries", "token"),
)

// Index only static metadata. Draft values and visibility belong to each BuilderRules instance.
internal class ModeSchema(mode: String) {
    val groups = GROUPS.filter { mode in it.kinds }
    private val ordered = groups.flatMap { it.fields }
    val fields = ordered.associateBy { it.key }
    private val basicKeys = BASIC_FIELDS[mode].orEmpty()
    val basic = ordered.filter { it.key in basicKeys }
    val advanced = fields.keys - basicKeys
}

private val schemas = MODES.associate { (mode, _) -> mode to ModeSchema(mode) }

internal fun modeSchema(mode: String): ModeSchema = schemas[mode] ?: ModeSchema(mode)

internal fun actionLabelResource(value: String): Int? = when (value) {
    "callback" -> R.string.builder_action_callback
    "collapse" -> R.string.builder_action_collapse
    "ignore" -> R.string.builder_action_ignore
    "default" -> R.string.builder_action_default
    "expand" -> R.string.builder_action_expand
    "dismiss" -> R.string.builder_action_dismiss
    "remove" -> R.string.builder_action_remove
    "peek" -> R.string.builder_action_peek
    "keep_alive" -> R.string.builder_action_keep_alive
    "clear" -> R.string.builder_action_clear
    "open_app" -> R.string.builder_action_open_app
    "republish" -> R.string.builder_action_republish
    "batch" -> R.string.builder_action_batch
    else -> null
}
