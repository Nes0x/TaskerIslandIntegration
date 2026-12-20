package pl.nes0x.taskerislandintegration

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

internal data class BuilderFeedback(
    val problems: List<String>,
    val display: List<String>,
    val tips: List<String>,
) {
    val count get() = problems.size + display.size + tips.size

    fun hasNewEntriesSince(previous: BuilderFeedback?): Boolean =
        if (previous == null) count > 0 else
            problems.any { it !in previous.problems } ||
                display.any { it !in previous.display } ||
                tips.any { it !in previous.tips }
}

internal fun collectBuilderFeedback(
    context: Context,
    builderState: BuilderState,
    rules: BuilderRules,
    configuration: IslandConfiguration,
    allowOpen: Boolean,
    errors: List<String>,
    overlongFields: Set<String>,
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
                val reason = if (limit == null) context.getString(R.string.inline_check_field_1_s_7c59a4e9, label)
                    else "$label · " + context.getString(R.string.inline_field_too_long, limit)
                add("${context.getString(group)} · $reason")
            }
        }
    }.filter(String::isNotBlank).distinct()
    val lineHint = if (builderState.mode == "item") afterSendLineHint(draft, rules) else null
    val display = buildList {
        attachmentNotice?.let { add(it) }
        if (skipsExtendedFields) add(context.getString(R.string.inline_export_and_test_skip_unsuppo_911281cb))
        visibilityConflict(builderState.mode, draft)?.let { add(context.getString(it)) }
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
        if (lineHint == R.string.line_hint_host_controls) add(context.getString(R.string.line_hint_host_controls))
        if (configuration.values.any { it.dynamic() }) add(context.getString(R.string.export_preview_tasker_values))
        if (builderState.mode == "brief" && configuration.stringValue("shape") == "square") {
            add(context.getString(R.string.brief_shape_pair_hint))
        }
        val handled = buildSet {
            if (lineHint == R.string.line_hint_disabled) add(Delivery.NO_LINE.message(context))
        }
        addAll(builderState.warnings(context, allowOpen, rules, includeVariableNote = false).filterNot { it in handled })
    }.filter { it.isNotBlank() && it !in problems && it !in display }.distinct()
    return BuilderFeedback(problems, display, tips)
}

@Composable
internal fun BuilderToolsRow(feedback: BuilderFeedback, hasPreview: Boolean, onFeedback: () -> Unit, onPreview: () -> Unit) {
    var previousFeedback by remember { mutableStateOf<BuilderFeedback?>(null) }
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(feedback) {
        val hasNewFeedback = feedback.hasNewEntriesSince(previousFeedback)
        previousFeedback = feedback
        pulse.snapTo(0f)
        if (hasNewFeedback) {
            // Pulse the background only; keep the label readable and the tap target still.
            repeat(2) {
                pulse.animateTo(1f, tween(durationMillis = 200))
                pulse.animateTo(0f, tween(durationMillis = 360))
            }
        }
    }
    val highlight = if (feedback.problems.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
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
            colors = if (feedback.problems.isNotEmpty()) {
                ButtonDefaults.outlinedButtonColors(
                    containerColor = highlight.copy(alpha = pulse.value * 0.24f),
                    contentColor = highlight,
                )
            } else {
                ButtonDefaults.outlinedButtonColors(containerColor = highlight.copy(alpha = pulse.value * 0.24f))
            },
        ) {
            Text(stringResource(R.string.builder_feedback_count, feedback.count))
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
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (feedback.count == 0) Text(stringResource(R.string.builder_feedback_none), style = MaterialTheme.typography.bodyMedium)
                if (feedback.problems.isNotEmpty()) {
                    FeedbackGroup(R.string.builder_feedback_fix, feedback.problems, blocking = true)
                    if (builderState.unsupported.isNotEmpty()) {
                        if (builderState.rejectedSource != null) {
                            TextButton(onClick = onCorrectJson) { Text(stringResource(R.string.inline_correct_json_03f12043)) }
                        } else {
                            TextButton(onClick = builderState::acknowledgeUnknown) { Text(stringResource(R.string.inline_skip_these_fields_46bfbaba)) }
                        }
                    }
                }
                if (feedback.display.isNotEmpty()) {
                    if (feedback.problems.isNotEmpty()) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FeedbackGroup(R.string.builder_feedback_display, feedback.display)
                    if (connectionHelp) EssentialsButton()
                    if (integrationHelp) IntegrationButton()
                }
                if (feedback.tips.isNotEmpty()) {
                    if (feedback.problems.isNotEmpty() || feedback.display.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    FeedbackGroup(R.string.builder_feedback_tips, feedback.tips)
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.inline_close_573daf18)) } },
    )
}

@Composable
private fun FeedbackGroup(title: Int, messages: List<String>, blocking: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = if (blocking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        messages.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}
