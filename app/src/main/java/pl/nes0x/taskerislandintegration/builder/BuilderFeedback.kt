package pl.nes0x.taskerislandintegration

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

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
) {
    val count get() = problems.size + display.size + tips.size + results.size
    private val importantMessages get() = problems + importantDisplay
    private val latestResult get() = results.maxByOrNull { it.sequence }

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
    return BuilderFeedback(problems, display, tips, results, importantDisplay)
}

@Composable
internal fun BuilderToolsRow(feedback: BuilderFeedback, hasPreview: Boolean, onFeedback: () -> Unit, onPreview: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasPreview) {
            FilledTonalButton(
                onClick = onPreview,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                PluginIcon("peek", Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.export_preview_section))
            }
        }
        OutlinedButton(
            onClick = onFeedback,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Text(stringResource(R.string.builder_feedback_count, feedback.count))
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
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.builder_feedback_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (feedback.count == 0) Text(stringResource(R.string.builder_feedback_none))
                if (feedback.problems.isNotEmpty()) {
                    FeedbackGroup(R.string.builder_feedback_fix, "warning", blocking = true) {
                        feedback.problems.forEach { FeedbackLine(it) }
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
                        feedback.results.forEachIndexed { index, result ->
                            if (index != 0) HorizontalDivider()
                            result.messages.forEach { message ->
                                FeedbackLine(message, attention = result.attention)
                            }
                        }
                        val command = builderState.testCommand
                        val result = builderState.testResult
                        if (command != null && result != null) CommandResultHelp(command, result)
                    }
                }
                if (feedback.display.isNotEmpty()) {
                    FeedbackGroup(R.string.builder_feedback_display, "peek") {
                        feedback.display.forEach { FeedbackLine(it) }
                        if (connectionHelp) EssentialsButton()
                        if (integrationHelp) IntegrationButton()
                    }
                }
                if (feedback.tips.isNotEmpty()) {
                    FeedbackGroup(R.string.builder_feedback_tips, "query") {
                        feedback.tips.forEach { FeedbackLine(it) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.inline_close_573daf18)) } },
    )
}

@Composable
private fun FeedbackLine(message: String, attention: Boolean = false) {
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = if (attention) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun FeedbackGroup(title: Int, icon: String, blocking: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tint = if (blocking) colors.error else colors.primary
                PluginIcon(icon, Modifier.size(18.dp), tint = tint)
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = tint)
            }
            content()
        }
    }
}
