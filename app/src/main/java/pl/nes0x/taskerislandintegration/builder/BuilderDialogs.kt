package pl.nes0x.taskerislandintegration.builder

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.configurationMessage
import pl.nes0x.taskerislandintegration.design.ConfirmationDialog
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedback
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedbackDialog
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperation
import pl.nes0x.taskerislandintegration.builder.feedback.requestsAppOpening
import pl.nes0x.taskerislandintegration.island.IslandBridge

@Composable
internal fun BuilderDialogs(
    builderState: BuilderState,
    feedback: BuilderFeedback,
    supportsCurrentItem: Boolean,
    allowOpen: Boolean,
    configuration: IslandConfiguration,
    goTo: (Int) -> Unit,
    profileContent: (@Composable () -> Unit)? = null,
    onTemplateLoaded: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var dialog by builderState::activeDialog
    when (val current = dialog) {
        BuilderDialog.Closed, BuilderDialog.Preview, BuilderDialog.Save -> Unit
        is BuilderDialog.ChangeMode -> ConfirmationDialog(
            title = stringResource(R.string.inline_change_type_76b6f152),
            message = stringResource(R.string.inline_unsaved_changes_will_be_lost_b7b9e089),
            confirmLabel = stringResource(R.string.inline_change_de2d4f3d),
            onDismiss = { dialog = BuilderDialog.Closed },
            onConfirm = {
                builderState.reset(current.mode)
                dialog = BuilderDialog.Closed
            },
        )
        BuilderDialog.Feedback -> BuilderFeedbackDialog(
            feedback,
            unsupportedFields = builderState.unsupported,
            hasRejectedSource = builderState.rejectedSource != null,
            connectionHelp = !supportsCurrentItem && !IslandBridge.connected,
            integrationHelp = !allowOpen && builderState.requestsAppOpening(configuration),
            onCorrectJson = { dialog = BuilderDialog.Import },
            onAcknowledgeUnknown = builderState::acknowledgeUnknown,
            testResultHelp = {
                (builderState as? TaskerBuilderState)?.let { state ->
                    state.testCommand?.let { command -> state.commandResult?.let { CommandResultHelp(command, it) } }
                }
            },
            connectionHelpContent = { EssentialsButton() },
            integrationHelpContent = { IntegrationButton() },
            close = { dialog = BuilderDialog.Closed },
        )
        BuilderDialog.Library -> LibraryDialog(builderState) { dialog = BuilderDialog.Closed }
        BuilderDialog.Import -> JsonDialog(builderState) { builderState.editingJson = null; dialog = BuilderDialog.Closed }
        BuilderDialog.Templates -> TemplateDialog(
            mode = builderState.mode,
            onDismiss = { dialog = BuilderDialog.Closed },
            onLoad = { json ->
                val failure = runCatching { builderState.importJson(context, json, acceptUnknown = true) }.exceptionOrNull()
                dialog = BuilderDialog.Closed
                if (failure != null) {
                    val message = failure.configurationMessage(context, KitR.string.builder_invalid_document)
                    builderState.report(BuilderOperation.IMPORT, listOf(message), attention = true)
                } else {
                    builderState.clearFeedback(BuilderOperation.IMPORT)
                    goTo(0)
                    if (builderState.unsupported.isEmpty()) onTemplateLoaded(json)
                }
            },
            profileContent = profileContent,
        )
        BuilderDialog.Reset -> ConfirmationDialog(
            title = stringResource(R.string.inline_clear_the_form_a14da88f),
            message = stringResource(R.string.inline_this_will_discard_the_values_00fc9f66),
            confirmLabel = stringResource(R.string.inline_clear_7c4091b8),
            onDismiss = { dialog = BuilderDialog.Closed },
        ) {
            builderState.reset(builderState.mode)
            dialog = BuilderDialog.Closed
            goTo(0)
        }
    }
}
