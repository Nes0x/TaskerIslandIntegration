package pl.nes0x.taskerislandintegration.builder.feedback

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.CommandResultHelp
import pl.nes0x.taskerislandintegration.builder.EssentialsButton
import pl.nes0x.taskerislandintegration.builder.IntegrationButton
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.design.DesignIcon
import pl.nes0x.taskerislandintegration.design.LocalAppMotionEnabled

@Composable
internal fun BuilderFeedbackButton(feedback: BuilderFeedback, onFeedback: () -> Unit) {
    val animate = LocalAppMotionEnabled.current
    val pulse = remember { Animatable(0f) }
    var previous by remember { mutableStateOf(feedback) }
    LaunchedEffect(feedback, animate) {
        val added = feedback.hasNewEntriesSince(previous)
        previous = feedback
        if (!animate) {
            pulse.snapTo(0f)
        } else if (added) {
            pulse.animateTo(1f, tween(150))
            pulse.animateTo(0f, tween(450))
        } else if (pulse.value != 0f) {
            pulse.animateTo(0f, tween(180))
        }
    }
    val highlight = if (feedback.problems.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val label = stringResource(R.string.builder_feedback_count, feedback.count)
    val symbol = when {
        feedback.problems.isNotEmpty() || feedback.results.any { it.attention } -> "warning"
        feedback.display.isNotEmpty() || feedback.tips.isNotEmpty() -> "info"
        feedback.results.isNotEmpty() -> "installed"
        else -> "info"
    }
    IconButton(
        onClick = onFeedback,
        modifier = Modifier.semantics { text = AnnotatedString(label) },
        colors = IconButtonDefaults.iconButtonColors(containerColor = highlight.copy(alpha = if (animate) pulse.value * 0.22f else 0f)),
    ) {
        BadgedBox(badge = {
            if (feedback.count > 0) Badge(Modifier.clearAndSetSemantics {}, containerColor = highlight) {
                Text(feedback.count.toString())
            }
        }) {
            DesignIcon(symbol, Modifier.size(21.dp), tint = if (feedback.count > 0) highlight else MaterialTheme.colorScheme.onSurfaceVariant)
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
            DesignIcon(if (current.attention) "warning" else "installed", Modifier.size(18.dp), tint = LocalContentColor.current)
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
            DesignIcon(icon, Modifier.size(18.dp), tint = tint)
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = tint)
        }
        content()
    }
}
