package pl.nes0x.taskerislandintegration.builder.preview

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.ReviewBeforeAddingButton
import pl.nes0x.taskerislandintegration.builder.actionSummary
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.Gestures
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.host.surfaceKey
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.surface.SurfaceBody
import pl.nes0x.taskerislandintegration.events.IslandEventFilter
import pl.nes0x.taskerislandintegration.design.appExpansionMotion
import pl.nes0x.taskerislandintegration.design.appPageMotion
import pl.nes0x.taskerislandintegration.design.appTabSelection
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewRenderer

@Composable
internal fun BuilderPreviewRow(
    mode: String,
    configuration: IslandConfiguration,
    expanded: Boolean,
    capsulePreview: Boolean,
    previewRenderer: IslandPreviewRenderer,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(if (expanded) R.string.builder_collapse_preview else R.string.builder_expand_preview)
    val state = stringResource(if (expanded) R.string.builder_preview_expanded else R.string.builder_preview_collapsed)
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val expansion = appTabSelection(expanded)
    BoxWithConstraints(
        modifier.heightIn(min = 48.dp)
            .testTag("builder_inline_preview")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state }
            .padding(start = 8.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
    ) {
        // Keep the label and affordance usable at large font sizes; trim the artwork first.
        val showThumbnail = !expanded && maxWidth >= 148.dp && LocalDensity.current.fontScale <= 1.3f
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(if (showThumbnail) R.string.export_preview_section else R.string.preview_approximate),
                modifier = if (showThumbnail) Modifier else Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelLarge,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showThumbnail) {
                Box(Modifier.weight(1f).heightIn(max = 47.dp).clip(MaterialTheme.shapes.small)) {
                    previewRenderer.Component(
                        mode, configuration, includeSurface = false, showCaption = false,
                        compact = true, capsulePreview = capsulePreview,
                        onCompactGesture = null, onAction = null,
                    )
                }
            }
            Canvas(Modifier.size(16.dp)) {
                val point = 0.65f - 0.30f * expansion
                val side = 1f - point
                val middle = Offset(size.width * 0.5f, size.height * point)
                val width = 2.dp.toPx()
                drawLine(color, Offset(size.width * 0.25f, size.height * side), middle, width, StrokeCap.Round)
                drawLine(color, middle, Offset(size.width * 0.75f, size.height * side), width, StrokeCap.Round)
            }
        }
    }
}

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
            val note = if (mode == "item") R.string.preview_interaction_note else R.string.preview_controls_note
            if (mode == "item" && !configuration.isDisabled("compact_visible")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.preview_interaction_short_note), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(
                        selected = capsulePreview,
                        onClick = { onCapsulePreviewChange(!capsulePreview) },
                        label = { Text(stringResource(R.string.preview_capsule_toggle)) },
                        modifier = Modifier.testTag("builder_preview_capsule_toggle"),
                    )
                }
            } else {
                Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        val event = if (mode == "brief" && gesture == "tap") "sample_brief_open" else gesture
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
    if (mode == "attach" && hasSurface) {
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
    val attachmentMotion = if (mode == "attach") Modifier.appPageMotion(if (attachmentVisible) 1 else 0) else Modifier
    if (hasSurface && (mode == "item" || mode == "attach" && attachmentVisible)) {
        Column(attachmentMotion, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.inline_view_preview_29c42fe5), style = MaterialTheme.typography.labelLarge)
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
        "option" -> return context.getString(if (value == "true") R.string.preview_option_on else R.string.preview_option_off)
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
        context.getString(if (BuilderRules("item", configuration).surface) R.string.preview_line_opens_view else R.string.preview_line_no_view)
    } else previewActionList(context, pill.action(gesture).orEmpty())
    val gestureLabel = if (gesture == Gesture.LONG_PRESS) R.string.preview_interaction_held else R.string.preview_interaction_tapped
    return context.getString(R.string.preview_interaction_summary, context.getString(target.labelResource), context.getString(gestureLabel), summary)
}
