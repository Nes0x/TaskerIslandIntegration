package pl.nes0x.taskerislandintegration.builder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedback
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedbackButton
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedbackHighlight
import pl.nes0x.taskerislandintegration.builder.preview.BuilderPreviewDetails
import pl.nes0x.taskerislandintegration.builder.preview.BuilderPreviewRow
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.design.FloatingNavigationMaxWidth
import pl.nes0x.taskerislandintegration.design.FloatingNavigationSurface
import pl.nes0x.taskerislandintegration.design.appExpansionMotion
import pl.nes0x.taskerislandintegration.design.appTabSelection
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewRenderer

private val builderSteps = listOf(R.string.inline_basics_779f6fda, R.string.inline_options_783f05fb, R.string.inline_export_b1c93ae4)
private val builderNavigationShape = RoundedCornerShape(24.dp)

@Composable
internal fun BuilderNavigation(
    builderState: BuilderState,
    rules: BuilderRules,
    feedback: BuilderFeedback,
    previewRenderer: IslandPreviewRenderer,
    steps: List<Int>,
    detailsMaxHeight: Dp,
    canExport: Boolean,
    previewExpanded: Boolean,
    onExpand: (Boolean) -> Unit,
    highlightEnabled: Boolean,
    onReview: () -> Unit,
    onStep: (Int) -> Unit,
) {
    val context = LocalContext.current
    val hasPreview = builderState.mode != "action"
    val configuration = rules.payload()
    val stepPosition = steps.indexOf(builderState.step).coerceAtLeast(0)
    var capsulePreview by rememberSaveable { mutableStateOf(IslandStore.previewCapsules(context)) }
    val previewScroll = if (hasPreview && previewExpanded) rememberScrollState() else null
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = FloatingNavigationMaxWidth).fillMaxWidth().testTag("builder_top_navigation"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FloatingNavigationSurface(Modifier.testTag("builder_step_navigation"), shape = builderNavigationShape) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp)) {
                    val progress = context.getString(
                        R.string.inline_step_1_s_of_2_s_3_s_fcf6c614,
                        stepPosition + 1, steps.size, context.getString(builderSteps[builderState.step]),
                    )
                    BuilderStepTabs(steps, builderState.step, progress, onSelect = onStep)
                }
            }
            val previewPanel = Modifier.testTag("builder_preview_panel").let {
                when {
                    previewScroll != null -> it.builderExpandedPreviewSwipe(previewScroll) { onExpand(false) }
                    hasPreview -> it.builderCollapsedPreviewSwipe { onExpand(true) }
                    else -> it
                }
            }
            FloatingNavigationSurface(previewPanel, shape = builderNavigationShape) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasPreview) {
                            BuilderPreviewRow(builderState.mode, configuration, previewExpanded, capsulePreview,
                                previewRenderer = previewRenderer,
                                onToggle = { onExpand(!previewExpanded) }, modifier = Modifier.weight(1f))
                        } else {
                            ReviewBeforeAddingButton(enabled = canExport, modifier = Modifier.weight(1f)) { onReview() }
                        }
                        BuilderFeedbackButton(feedback) { builderState.dialog = "feedback" }
                    }
                    Box(Modifier.fillMaxWidth().appExpansionMotion()) {
                        if (previewScroll != null) {
                            BuilderPreviewDetails(
                                builderState.mode, configuration, rules.surface, detailsMaxHeight, previewScroll,
                                canTest = canExport, capsulePreview = capsulePreview,
                                onCapsulePreviewChange = {
                                    capsulePreview = it
                                    IslandStore.setPreviewCapsules(context, it)
                                },
                                previewRenderer = previewRenderer,
                            ) { onReview() }
                        }
                    }
                }
            }
            BuilderFeedbackHighlight(feedback, enabled = highlightEnabled) {
                builderState.dialog = "feedback"
            }
        }
    }
}

@Composable
private fun BuilderStepTabs(steps: List<Int>, currentStep: Int, progress: String, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        steps.forEach { step ->
            val selected = currentStep == step
            val selection = appTabSelection(selected)
            Box(
                modifier = Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .selectable(selected = selected, onClick = { onSelect(step) }, role = Role.Tab)
                    .then(if (selected) Modifier.semantics { stateDescription = progress } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (selection > 0f) {
                    Box(
                        Modifier.matchParentSize().padding(vertical = 4.dp)
                            .clip(CircleShape)
                            .background(colors.secondaryContainer.copy(alpha = colors.secondaryContainer.alpha * selection)),
                    )
                }
                Text(
                    stringResource(builderSteps[step]),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = lerp(colors.onSurfaceVariant, colors.onSecondaryContainer, selection),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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
        Text(stringResource(R.string.review_test), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
    }
}
