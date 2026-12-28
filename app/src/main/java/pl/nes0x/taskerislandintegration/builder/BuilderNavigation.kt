package pl.nes0x.taskerislandintegration.builder

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.ScrollState
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewRenderer
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedback
import pl.nes0x.taskerislandintegration.builder.preview.BuilderPreviewDetails
import pl.nes0x.taskerislandintegration.storage.IslandStore

@Composable
internal fun TaskerPreviewPanel(
    builderState: BuilderState,
    configuration: IslandConfiguration,
    hasSurface: Boolean,
    feedback: BuilderFeedback,
    previewRenderer: IslandPreviewRenderer,
    modifier: Modifier,
    detailsMaxHeight: Dp,
    scroll: ScrollState,
    canExport: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onReview: () -> Unit,
) {
    val context = LocalContext.current
    var capsules by rememberSaveable { mutableStateOf(IslandStore.previewCapsules(context)) }
    BuilderPreviewSurface(
        modifier = modifier,
        hasPreview = builderState.mode != CardCommand.MODE,
        expanded = expanded,
        onToggle = onToggle,
        feedback = feedback,
        onFeedback = { builderState.activeDialog = BuilderDialog.Feedback },
        compact = { slot ->
            Box(slot.heightIn(max = 47.dp).clip(MaterialTheme.shapes.small), contentAlignment = Alignment.CenterStart) {
                previewRenderer.Component(
                    builderState.mode, configuration, includeSurface = false, showCaption = false,
                    compact = true, capsulePreview = capsules, onCompactGesture = null, onAction = null,
                )
            }
        },
        command = { slot -> ReviewBeforeAddingButton(enabled = canExport, modifier = slot, onClick = onReview) },
    ) {
        BuilderPreviewDetails(
            builderState.mode, configuration, hasSurface, detailsMaxHeight, scroll,
            canTest = canExport, capsulePreview = capsules,
            onCapsulePreviewChange = {
                capsules = it
                IslandStore.setPreviewCapsules(context, it)
            },
            previewRenderer = previewRenderer,
            onTest = onReview,
        )
    }
}

@Composable
internal fun ReviewBeforeAddingButton(enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        HostTranslatableText(R.string.review_test, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
    }
}
