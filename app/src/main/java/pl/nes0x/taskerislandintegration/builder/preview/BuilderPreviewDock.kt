package pl.nes0x.taskerislandintegration.builder.preview

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.configuration.CardEvent
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.Gestures
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewRenderer
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.ReviewBeforeAddingButton
import pl.nes0x.taskerislandintegration.builder.actionSummary
import pl.nes0x.taskerislandintegration.design.appExpansionMotion
import pl.nes0x.taskerislandintegration.design.appPageMotion
import pl.nes0x.taskerislandintegration.events.IslandEventFilter
import pl.nes0x.taskerislandintegration.host.surfaceKey
import pl.nes0x.taskerislandintegration.storage.IslandStore

@Composable
internal fun BuilderPreviewDetails(
    mode: String,
    configuration: IslandConfiguration,
    hasSurface: Boolean,
    detailsMaxHeight: Dp,
    scroll: ScrollState,
    canTest: Boolean,
    capsulePreview: Boolean,
    onCapsulePreviewChange: (Boolean) -> Unit,
    previewRenderer: IslandPreviewRenderer,
    onTest: () -> Unit,
) {
    val context = LocalContext.current
    var previewEvent by remember(mode, configuration) { mutableStateOf("") }
    Column(
        Modifier.fillMaxWidth().testTag("builder_preview_details").padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = detailsMaxHeight).testTag("builder_preview_scroll")
                .verticalScroll(scroll).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val note = if (mode == CardKind.ITEM.wire) R.string.preview_interaction_note else R.string.preview_controls_note
            if (mode == CardKind.ITEM.wire && !configuration.isDisabled("compact_visible")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HostTranslatableText(R.string.preview_interaction_short_note, Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(
                        selected = capsulePreview,
                        onClick = { onCapsulePreviewChange(!capsulePreview) },
                        label = { HostTranslatableText(R.string.preview_capsule_toggle) },
                        modifier = Modifier.testTag("builder_preview_capsule_toggle"),
                    )
                }
            } else {
                HostTranslatableText(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BuilderLocalContent(mode, configuration, hasSurface, capsulePreview, previewRenderer) { previewEvent = it }
        }
        BuilderLocalPreviewFeedback(previewEvent)
        ReviewBeforeAddingButton(enabled = canTest, onClick = onTest)
    }
}

@Composable
internal fun BuilderLocalPreview(
    mode: String,
    configuration: IslandConfiguration,
    hasSurface: Boolean,
    capsulePreview: Boolean = false,
    previewRenderer: IslandPreviewRenderer = TaskerIslandPreviewRenderer,
) {
    var feedback by remember(mode, configuration) { mutableStateOf("") }
    Column(Modifier.appExpansionMotion(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BuilderLocalContent(mode, configuration, hasSurface, capsulePreview, previewRenderer) { feedback = it }
        BuilderLocalPreviewFeedback(feedback)
    }
}

@Composable
private fun BuilderLocalContent(
    mode: String,
    configuration: IslandConfiguration,
    hasSurface: Boolean,
    capsulePreview: Boolean,
    previewRenderer: IslandPreviewRenderer,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val onAction: (String, String, String, String) -> Unit = { gesture, actions, identifier, value ->
        val event = if (mode == CardKind.BRIEF.wire && gesture == "tap") "sample_brief_open" else gesture
        onFeedback(localActionSummary(context, event, actions, identifier, value))
    }
    var attachmentVisible by remember(mode, configuration) { mutableStateOf(true) }
    previewRenderer.Component(
        mode, configuration, includeSurface = false, showCaption = false, compact = false,
        capsulePreview = capsulePreview,
        onCompactGesture = { target, gesture ->
            onFeedback(compactPreviewSummary(context, configuration, target, gesture))
        },
        onAction = onAction,
    )
    if (mode == CardKind.ATTACH.wire && hasSurface) {
        TextButton(
            onClick = {
                attachmentVisible = !attachmentVisible
                onAction(if (attachmentVisible) "sample_attachment_shown" else "sample_attachment_hidden", "", "", "")
            },
            modifier = Modifier.testTag("builder_preview_attachment_visibility"),
        ) {
            Text(stringResource(if (attachmentVisible) R.string.preview_attachment_hide else R.string.preview_attachment_show))
        }
    }
    // A Brief card opens its local page inside ComponentPreview. Do not render a second page here.
    val attachmentMotion = if (mode == CardKind.ATTACH.wire) Modifier.appPageMotion(if (attachmentVisible) 1 else 0) else Modifier
    if (hasSurface && (mode == CardKind.ITEM.wire || mode == CardKind.ATTACH.wire && attachmentVisible)) {
        Column(attachmentMotion, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HostTranslatableText(R.string.inline_view_preview_29c42fe5, style = MaterialTheme.typography.labelLarge)
            previewRenderer.Surface(configuration.surfaceKey(mode), mode, configuration, onAction)
        }
    }
}

@Composable
private fun BuilderLocalPreviewFeedback(event: String) {
    if (event.isNotBlank()) {
        Text(
            event,
            Modifier.testTag("builder_compact_preview_result").semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun localActionSummary(context: Context, gesture: String, actions: String, identifier: String, value: String): String {
    when (gesture) {
        CardEvent.OPTION.wire -> return context.getString(if (value == "true") R.string.preview_option_on else R.string.preview_option_off)
        "sample_attachment_shown" -> return context.getString(R.string.preview_attachment_shown)
        "sample_attachment_hidden" -> return context.getString(R.string.preview_attachment_hidden)
    }
    val label = when (gesture) {
        "card_tap" -> context.getString(R.string.preview_brief_tapped)
        "sample_brief_open" -> context.getString(R.string.preview_brief_opened)
        "expanded_tap" -> context.getString(R.string.preview_panel_tapped)
        else -> IslandEventFilter.fromGesture(gesture)?.let { context.getString(it.label) } ?: gesture
    }
    return listOfNotNull(
        label,
        identifier.takeIf { it.isNotBlank() },
        value.takeIf { it.isNotBlank() },
        actions.takeIf { it.isNotBlank() }?.let { previewActionList(context, it) },
    ).joinToString(" · ")
}

private fun previewActionList(context: Context, action: String): String {
    if (action.dynamic()) return context.getString(R.string.preview_interaction_variable)
    val tokens = Gestures.tokens(action, IslandStore.allowOpen(context))
    return when {
        tokens.isEmpty() -> actionSummary(context, "ignore")
        tokens == listOf("default") -> context.getString(R.string.preview_interaction_host_default)
        else -> actionSummary(context, tokens.joinToString("+"))
    }
}

private fun compactPreviewSummary(
    context: Context,
    configuration: IslandConfiguration,
    target: PreviewCompactTarget,
    gesture: Gesture,
): String {
    val pill = Pill.Builder(configuration).build()
    val summary = if (target == PreviewCompactTarget.LINE && gesture == Gesture.TAP) {
        context.getString(if (BuilderRules(CardKind.ITEM.wire, configuration).surface) R.string.preview_line_opens_view else R.string.preview_line_no_view)
    } else previewActionList(context, pill.action(gesture).orEmpty())
    val gestureLabel = if (gesture == Gesture.LONG_PRESS) R.string.preview_interaction_held else R.string.preview_interaction_tapped
    return context.getString(R.string.preview_interaction_summary, context.getString(target.labelResource), context.getString(gestureLabel), summary)
}
