package pl.nes0x.taskerislandintegration.builder

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedback
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedbackDialog
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperation
import pl.nes0x.taskerislandintegration.builder.feedback.requestsAppOpening
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.tasker.TaskerProfile

@Composable
internal fun BuilderDialogs(
    builderState: BuilderState,
    feedback: BuilderFeedback,
    supportsCurrentItem: Boolean,
    allowOpen: Boolean,
    configuration: IslandConfiguration,
    goTo: (Int) -> Unit,
) {
    val context = LocalContext.current
    var dialog by builderState::dialog
    if (dialog.startsWith("mode/")) AlertDialog(
        onDismissRequest = { dialog = "" },
        title = { Text(context.getString(R.string.inline_change_type_76b6f152)) },
        text = { Text(context.getString(R.string.inline_unsaved_changes_will_be_lost_b7b9e089)) },
        confirmButton = { Button(onClick = { builderState.reset(dialog.substringAfter("/")); dialog = "" }) {
            Text(context.getString(R.string.inline_change_de2d4f3d))
        } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text(context.getString(R.string.inline_cancel_369629f8)) } },
    )
    var profileOffer by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    var exportProfile by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    profileOffer?.let { profile ->
        AlertDialog(
            onDismissRequest = { profileOffer = null },
            title = { Text(stringResource(R.string.profile_offer_title)) },
            text = { Text(stringResource(R.string.profile_offer_description)) },
            confirmButton = {
                TextButton(onClick = {
                    profileOffer = null
                    exportProfile = profile
                }) { Text(stringResource(R.string.profile_offer_save)) }
            },
            dismissButton = {
                TextButton(onClick = { profileOffer = null }) { Text(stringResource(R.string.profile_offer_skip)) }
            },
        )
    }
    exportProfile?.let { profile ->
        TaskerProfileSaveDialog(profile, close = { exportProfile = null }, onResult = {
            builderState.report(
                BuilderOperation.PROFILE, listOf(context.getString(it)),
                attention = it != R.string.profile_saved && it != R.string.profile_private_saved,
            )
        })
    }

    when (dialog) {
        "feedback" -> BuilderFeedbackDialog(
            feedback, builderState, connectionHelp = !supportsCurrentItem && !IslandBridge.connected,
            integrationHelp = !allowOpen && builderState.requestsAppOpening(configuration),
            onCorrectJson = { dialog = "import" }, close = { dialog = "" },
        )
        "library" -> LibraryDialog(builderState) { dialog = "" }
        "import" -> JsonDialog(builderState) { builderState.editingJson = null; dialog = "" }
        "templates" -> TemplateDialog(builderState.mode, onDismiss = { dialog = "" }) { json, profile ->
            val result = builderState.load(context, json)
            dialog = ""
            if (result.startsWith(context.getString(R.string.inline_invalid_json_959b6058))) {
                builderState.report(BuilderOperation.IMPORT, listOf(result), attention = true)
            } else {
                builderState.clearFeedback(BuilderOperation.IMPORT)
                goTo(0)
                if (builderState.unsupported.isEmpty()) profileOffer = profile
            }
        }
        "reset" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(stringResource(R.string.inline_clear_the_form_a14da88f)) },
            text = { Text(stringResource(R.string.inline_this_will_discard_the_values_00fc9f66)) },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text(stringResource(R.string.main_cancel)) } },
            confirmButton = {
                Button(onClick = {
                    builderState.reset(builderState.mode)
                    dialog = ""
                    goTo(0)
                }) { Text(stringResource(R.string.inline_clear_7c4091b8)) }
            },
        )
    }
}
