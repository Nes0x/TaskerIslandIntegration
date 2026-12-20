package pl.nes0x.taskerislandintegration

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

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

@Composable
internal fun BuilderToolsRow(
    feedback: BuilderFeedback,
    hasPreview: Boolean,
    showInlinePreview: Boolean,
    onFeedback: () -> Unit,
    onPreview: () -> Unit,
    onToggleInlinePreview: () -> Unit,
) {
    val pulse = remember { Animatable(0f) }
    var previous by remember { mutableStateOf(feedback) }
    LaunchedEffect(feedback) {
        val added = feedback.hasNewEntriesSince(previous)
        previous = feedback
        if (added) {
            pulse.animateTo(1f, tween(150))
            pulse.animateTo(0f, tween(450))
        } else if (pulse.value != 0f) {
            pulse.animateTo(0f, tween(180))
        }
    }
    val highlight = if (feedback.problems.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasPreview) {
            FilledTonalButton(
                onClick = onPreview,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                PluginIcon("peek", Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.export_preview_section), textAlign = TextAlign.Center)
            }
            val toggleLabel = stringResource(
                if (showInlinePreview) R.string.builder_hide_inline_preview else R.string.builder_show_inline_preview,
            )
            IconButton(
                onClick = onToggleInlinePreview,
                modifier = Modifier.size(48.dp).semantics { contentDescription = toggleLabel },
            ) {
                val color = MaterialTheme.colorScheme.onSurfaceVariant
                Canvas(Modifier.size(20.dp)) {
                    val middle = if (showInlinePreview) 0.35f else 0.65f
                    val sides = 1f - middle
                    val tip = Offset(size.width * 0.5f, size.height * middle)
                    val stroke = 2.dp.toPx()
                    drawLine(color, Offset(size.width * 0.25f, size.height * sides), tip, stroke, StrokeCap.Round)
                    drawLine(color, tip, Offset(size.width * 0.75f, size.height * sides), stroke, StrokeCap.Round)
                }
            }
        }
        OutlinedButton(
            onClick = onFeedback,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = highlight.copy(alpha = pulse.value * 0.30f)),
        ) {
            Text(stringResource(R.string.builder_feedback_count, feedback.count), textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun BuilderFeedbackHighlight(feedback: BuilderFeedback, enabled: Boolean, onOpen: () -> Unit) {
    var previous by remember { mutableStateOf(feedback) }
    var highlight by remember { mutableStateOf<BuilderHighlight?>(null) }
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(feedback) {
        if (highlight?.let(feedback::contains) == false) highlight = null
        feedback.newHighlight(previous)?.let { highlight = it }
        previous = feedback
    }
    LaunchedEffect(highlight) {
        if (highlight != null) {
            delay(accessibility?.calculateRecommendedTimeoutMillis(
                5_000L, containsIcons = true, containsText = true, containsControls = true,
            ) ?: 5_000L)
            highlight = null
        }
    }
    val current = highlight ?: return
    if (!enabled) return
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = { highlight = null; onOpen() },
        modifier = Modifier.fillMaxWidth().testTag("builder_feedback_highlight")
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (current.attention) scheme.errorContainer else scheme.secondaryContainer,
        contentColor = if (current.attention) scheme.onErrorContainer else scheme.onSecondaryContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PluginIcon(if (current.attention) "warning" else "installed", Modifier.size(18.dp), tint = LocalContentColor.current)
            Text(current.text, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.builder_feedback_title), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun BuilderFeedbackDialog(
    feedback: BuilderFeedback,
    builderState: BuilderState,
    connectionHelp: Boolean,
    integrationHelp: Boolean,
    onCorrectJson: () -> Unit,
    close: () -> Unit,
) {
    val maximumHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = colors.surface,
        ) {
            Column(Modifier.heightIn(max = maximumHeight)) {
                Text(
                    stringResource(R.string.builder_feedback_title),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                HorizontalDivider()
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (feedback.count == 0) Text(stringResource(R.string.builder_feedback_none))
                    if (feedback.problems.isNotEmpty()) {
                        FeedbackGroup(R.string.builder_feedback_fix, "warning", blocking = true) {
                            feedback.problems.forEach { FeedbackEntry(it, attention = true) }
                            if (builderState.unsupported.isNotEmpty()) {
                                if (builderState.rejectedSource != null) {
                                    TextButton(onClick = onCorrectJson) { Text(stringResource(R.string.inline_correct_json_03f12043)) }
                                } else {
                                    TextButton(onClick = builderState::acknowledgeUnknown) { Text(stringResource(R.string.inline_skip_these_fields_46bfbaba)) }
                                }
                            }
                        }
                    }
                    if (feedback.results.isNotEmpty()) {
                        FeedbackGroup(R.string.builder_feedback_results, "event") {
                            feedback.results.forEach { result ->
                                FeedbackEntry(result.messages.firstOrNull().orEmpty(), attention = result.attention,
                                    details = result.messages.drop(1))
                            }
                            val command = builderState.testCommand
                            val result = builderState.testResult
                            if (command != null && result != null) CommandResultHelp(command, result)
                        }
                    }
                    if (feedback.display.isNotEmpty()) {
                        FeedbackGroup(R.string.builder_feedback_display, "peek") {
                            feedback.display.forEach { FeedbackEntry(it, feedback.topics[it]) }
                            if (connectionHelp) EssentialsButton()
                            if (integrationHelp) IntegrationButton()
                        }
                    }
                    if (feedback.tips.isNotEmpty()) {
                        FeedbackGroup(R.string.builder_feedback_tips, "query") {
                            feedback.tips.forEach { FeedbackEntry(it, feedback.topics[it]) }
                        }
                    }
                }
                HorizontalDivider()
                TextButton(onClick = close, modifier = Modifier.align(Alignment.End).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(stringResource(R.string.inline_close_573daf18))
                }
            }
        }
    }
}

@Composable
private fun FeedbackEntry(
    message: String,
    title: String? = null,
    attention: Boolean = false,
    details: List<String> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (attention) colors.errorContainer else colors.surfaceContainerHigh,
        contentColor = if (attention) colors.onErrorContainer else colors.onSurface,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            Text(message, style = MaterialTheme.typography.bodyMedium)
            details.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun FeedbackGroup(title: Int, icon: String, blocking: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val tint = if (blocking) colors.error else colors.primary
            PluginIcon(icon, Modifier.size(18.dp), tint = tint)
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = tint)
        }
        content()
    }
}
