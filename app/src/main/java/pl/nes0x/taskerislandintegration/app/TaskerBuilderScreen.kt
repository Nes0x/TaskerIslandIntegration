package pl.nes0x.taskerislandintegration.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.builder.BuilderScreen
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperation
import pl.nes0x.taskerislandintegration.tasker.TaskerBuilderExport
import pl.nes0x.taskerislandintegration.tasker.TaskerProfile
import pl.nes0x.taskerislandintegration.tasker.TaskerProfileList
import pl.nes0x.taskerislandintegration.tasker.TaskerProfileSaveDialog

@Composable
internal fun TaskerBuilderScreen(
    state: BuilderState,
    onExit: () -> Unit,
    onBoundary: ((Int) -> Unit)? = null,
    onSave: ((IslandConfiguration) -> Unit)? = null,
) {
    val context = LocalContext.current
    var profileOffer by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    var exportProfile by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    BuilderScreen(
        state,
        onExit = onExit,
        onBoundary = onBoundary,
        onSave = onSave,
        profileContent = { TaskerProfileList() },
        onTemplateLoaded = { json -> profileOffer = TaskerProfile.entries.firstOrNull { context.getString(it.templateJson) == json } },
        taskerExport = { builder, rules, plugin -> TaskerBuilderExport(builder, rules, plugin) },
    )
    profileOffer?.let { profile ->
        AlertDialog(
            onDismissRequest = { profileOffer = null },
            title = { Text(stringResource(R.string.profile_offer_title)) },
            text = { Text(stringResource(R.string.profile_offer_description)) },
            confirmButton = {
                TextButton(onClick = { profileOffer = null; exportProfile = profile }) {
                    Text(stringResource(R.string.profile_offer_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { profileOffer = null }) {
                    Text(stringResource(R.string.profile_offer_skip))
                }
            },
        )
    }
    exportProfile?.let { profile ->
        TaskerProfileSaveDialog(profile, close = { exportProfile = null }, onResult = {
            state.report(
                BuilderOperation.PROFILE, listOf(context.getString(it)),
                attention = it != R.string.profile_saved && it != R.string.profile_private_saved,
            )
        })
    }
}