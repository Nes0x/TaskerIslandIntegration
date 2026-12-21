package pl.nes0x.taskerislandintegration.builder.feedback

import android.content.Context
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.afterSendLineHint
import pl.nes0x.taskerislandintegration.builder.groupConflicts
import pl.nes0x.taskerislandintegration.builder.visibilityConflict
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.builderAliasTarget
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.normalizedKind
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.configuration.validation.TONES
import pl.nes0x.taskerislandintegration.configuration.validation.modeLabelResource
import pl.nes0x.taskerislandintegration.island.Delivery
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.ui.reviewMessages

internal enum class BuilderOperation { COPY, PROFILE, IMPORT, DOCUMENT, LIBRARY, SAVE, TEST }

internal data class BuilderOperationFeedback(
    val sequence: Long,
    val messages: List<String>,
    val attention: Boolean,
)

internal data class BuilderHighlight(val text: String, val attention: Boolean, val sequence: Long = 0)

internal data class BuilderFeedback(
    val problems: List<String>,
    val display: List<String>,
    val tips: List<String>,
    val results: List<BuilderOperationFeedback> = emptyList(),
    val importantDisplay: List<String> = emptyList(),
    val topics: Map<String, String> = emptyMap(),
) {
    val count get() = problems.size + display.size + tips.size + results.size
    private val importantMessages get() = problems + importantDisplay
    private val latestResult get() = results.maxByOrNull { it.sequence }

    fun hasNewEntriesSince(previous: BuilderFeedback): Boolean =
        problems.any { it !in previous.problems } || display.any { it !in previous.display } ||
            tips.any { it !in previous.tips } || results.any { it !in previous.results }

    fun newHighlight(previous: BuilderFeedback): BuilderHighlight? {
        val latest = latestResult
        if (latest != null && latest !in previous.results) {
            latest.messages.firstOrNull()?.let { return BuilderHighlight(it, latest.attention, latest.sequence) }
        }
        return importantMessages.firstOrNull { it !in previous.importantMessages }?.let { BuilderHighlight(it, true) }
    }

    fun contains(highlight: BuilderHighlight): Boolean =
        if (highlight.sequence == 0L) highlight.text in importantMessages
        else results.any { it.sequence == highlight.sequence && it.messages.firstOrNull() == highlight.text }
}

internal fun collectBuilderFeedback(
    context: Context,
    builderState: BuilderState,
    rules: BuilderRules,
    configuration: IslandConfiguration,
    allowOpen: Boolean,
    errors: List<String>,
    overlongFields: Set<String>,
    isPluginEditor: Boolean,
    attachmentNotice: String?,
    skipsExtendedFields: Boolean,
): BuilderFeedback {
    val draft = builderState.values
    val unsupported = builderState.unsupported
    val problems = buildList {
        if (unsupported.isNotEmpty()) {
            add(context.getString(R.string.inline_unsupported_fields_8f387403) + " · " + unsupported.joinToString())
        }
        errors.forEach { error ->
            val field = rules.fields.values.firstOrNull {
                error == context.getString(R.string.inline_check_field_1_s_7c59a4e9, it.key)
            }
            if (field == null) {
                add(error)
            } else {
                val visibleKey = builderAliasTarget(builderState.mode, field.key) ?: field.key
                val visibleField = rules.fields.getValue(visibleKey)
                val basic = visibleField in rules.schema.basic
                val group = if (basic) R.string.inline_basics_779f6fda else rules.schema.groups.first { visibleField in it.fields }.title
                val label = context.getString(visibleField.label)
                val limit = rules.characterLimit(field.key)?.takeIf { field.key in overlongFields }
                val target = draft.normalizedKind()
                val reason = when {
                    limit != null -> "$label · " + context.getString(R.string.inline_field_too_long, limit)
                    builderState.mode == "action" && field.key == "kind" && target in setOf("option", "attach") &&
                        configuration.stringValue("action") in setOf("collapse", "dismiss", "keep_alive") ->
                        context.getString(R.string.unsupported_target, modeLabelResource(target)?.let(context::getString) ?: target)
                    else -> context.getString(R.string.inline_check_field_1_s_7c59a4e9, label)
                }
                add("${context.getString(group)} · $reason")
            }
        }
    }.filter(String::isNotBlank).distinct()
    val lineHint = if (builderState.mode == "item") afterSendLineHint(draft, rules) else null
    val imageWarning = context.getString(R.string.image_size_field_warning)
    val warnings = builderState.warnings(context, allowOpen, rules, includeVariableNote = false)
    val importantDisplay = buildList {
        attachmentNotice?.let { add(it) }
        visibilityConflict(builderState.mode, draft)?.let { add(context.getString(it)) }
        if (imageWarning in warnings) add(imageWarning)
    }.filterNot { it in problems }.distinct()
    val display = buildList {
        addAll(importantDisplay)
        if (skipsExtendedFields) add(context.getString(R.string.inline_export_and_test_skip_unsuppo_911281cb))
        lineHint?.takeIf {
            it in setOf(R.string.line_hint_add_content, R.string.line_hint_disabled, R.string.warn_expand_priority, R.string.after_send_variable_conflict)
        }?.let { add(context.getString(it)) }
        rules.schema.groups.forEach { group -> groupConflicts(group.title, draft, rules).forEach { add(context.getString(it)) } }
        if (!allowOpen && builderState.requestsAppOpening(configuration)) {
            add(if (builderState.mode == "action") Delivery.BLOCKED.message(context)
                else context.getString(R.string.inline_open_app_falls_back_to_callb_cbf1e6f1))
        }
    }.filterNot { it in problems }.distinct()
    val tips = buildList {
        if (lineHint == R.string.line_hint_host_controls || lineHint == R.string.line_hint_enable_after_send) {
            add(context.getString(lineHint))
        }
        if (builderState.mode == "item" && !draft.isDisabled("line_visible") &&
            (draft.keys.any { it.startsWith("line_") } || draft.booleanValue("peek"))
        ) {
            if (rules.surface) add(context.getString(R.string.after_send_choose_one))
            add(context.getString(R.string.builder_line_tap_note))
        }
        if (builderState.mode == "item" && !draft.isDisabled("compact_visible")) {
            if (configuration.stringValue("icon_tone") in setOf("", "accent") &&
                listOf("emoji", "icon_b64").any { configuration.stringValue(it).isNotBlank() }
            ) add(context.getString(R.string.pill_icon_chip_hint))
            if (listOf("emoji", "icon_b64", "icon_tone", "text").any { configuration.stringValue(it).isNotBlank() }) {
                add(context.getString(R.string.pill_text_colors_from_essentials))
            }
        }
        if (rules.fields.values.any { it.options == TONES && it.key != "icon_tone" && configuration[it.key] == "accent" }) {
            add(context.getString(R.string.tone_follows_essentials))
        }
        if (configuration.values.any { it.dynamic() }) add(context.getString(R.string.export_preview_tasker_values))
        if (builderState.mode == "brief" && configuration.stringValue("shape") == "square" &&
            IslandBridge.previewHostInfo?.supportsCardShapes != false
        ) {
            add(context.getString(R.string.brief_shape_pair_hint))
        }
        val handled = buildSet {
            if (lineHint == R.string.line_hint_disabled) add(Delivery.NO_LINE.message(context))
        }
        addAll(warnings.filterNot { it in handled })
        if (builderState.step == 2) add(context.getString(if (isPluginEditor) R.string.export_save_does_not_run else R.string.export_copy_does_not_send))
    }.filter { it.isNotBlank() && it !in problems && it !in display }.distinct()
    val results = buildList {
        addAll(builderState.operationFeedback.values)
        builderState.testResult?.let { test ->
            add(BuilderOperationFeedback(
                builderState.testSequence,
                test.reviewMessages(context),
                test.deliveryCode() != "sent" || test.followUp?.delivery?.let { it != Delivery.SENT } == true,
            ))
        }
    }.sortedByDescending { it.sequence }.distinctBy { it.messages }
    val topics = buildMap {
        fun topic(title: Int, vararg messages: Int) {
            messages.forEach { put(context.getString(it), context.getString(title)) }
        }
        topic(R.string.builder_feedback_topic_line, R.string.line_hint_enable_after_send, R.string.line_hint_host_controls,
            R.string.line_hint_add_content, R.string.line_hint_disabled, R.string.after_send_choose_one, R.string.builder_line_tap_note)
        topic(R.string.builder_feedback_topic_colors, R.string.tone_follows_essentials, R.string.pill_icon_chip_hint,
            R.string.pill_text_colors_from_essentials, R.string.warn_tone)
        topic(R.string.builder_feedback_topic_gestures, R.string.warn_long_press, R.string.warn_swipe,
            R.string.warn_brief_card_tap_replaces_page, R.string.warn_brief_card_tap_unsupported)
        topic(R.string.builder_feedback_topic_id, R.string.inline_missing_key_each_new_item_wi_05645e4d,
            R.string.inline_without_key_the_action_targe_ecd5e264)
        topic(R.string.builder_feedback_topic_tasker, R.string.export_preview_tasker_values)
        topic(R.string.builder_feedback_topic_export, R.string.export_copy_does_not_send, R.string.export_save_does_not_run,
            R.string.inline_export_and_test_skip_unsuppo_911281cb)
        topic(R.string.builder_feedback_topic_brief, R.string.brief_shape_pair_hint, R.string.brief_shape_unsupported, R.string.warn_page)
        topic(R.string.builder_feedback_topic_image, R.string.image_size_field_warning, R.string.help_unsupported)
        val fieldLabels = rules.fields.values.map { context.getString(it.label) }.toSet() +
            context.getString(R.string.inline_buttons_b1d42693)
        (tips + display).forEach { message ->
            val field = message.substringBefore(" · ", missingDelimiterValue = "")
            if (field in fieldLabels) put(message, field)
        }
    }
    return BuilderFeedback(problems, display, tips, results, importantDisplay, topics)
}
