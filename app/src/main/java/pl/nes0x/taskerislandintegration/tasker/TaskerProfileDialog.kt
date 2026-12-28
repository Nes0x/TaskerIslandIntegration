package pl.nes0x.taskerislandintegration.tasker

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.TemplateCaption
import pl.nes0x.taskerislandintegration.builder.TemplateRow
import pl.nes0x.taskerislandintegration.builder.tryOpen
import pl.nes0x.taskerislandintegration.design.ExpandablePanel
import pl.nes0x.taskerislandintegration.storage.IslandStore

internal class CreateLocalTaskerProfile : ActivityResultContracts.CreateDocument("text/xml") {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

internal fun isLocalTaskerProfileDestination(uri: Uri): Boolean =
    uri.scheme == ContentResolver.SCHEME_CONTENT && uri.authority in setOf(
        "com.android.externalstorage.documents",
        "com.android.providers.downloads.documents",
        "com.android.providers.media.documents",
    )

@Composable
internal fun TaskerProfileSaveDialog(profile: TaskerProfile, close: () -> Unit, onResult: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var waitingForFile by rememberSaveable { mutableStateOf(false) }
    var pendingPrivate by rememberSaveable { mutableStateOf(false) }

    fun finished(uri: Uri?, withCredential: Boolean) {
        if (!waitingForFile || pendingPrivate != withCredential) return
        if (uri == null) {
            close()
            return
        }
        if (withCredential && !isLocalTaskerProfileDestination(uri)) {
            onResult(R.string.profile_private_local_only)
            close()
            return
        }

        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use {
                        val credential = if (withCredential) IslandStore.token(context) else null
                        it.write(profile.document(context, credential))
                    }
                }
                if (withCredential) R.string.profile_private_saved else R.string.profile_saved
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                R.string.profile_save_failed
            }
            onResult(result)
            close()
        }
    }

    val writeShareable = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) {
        finished(it, withCredential = false)
    }
    val writePrivate = rememberLauncherForActivityResult(CreateLocalTaskerProfile()) {
        finished(it, withCredential = true)
    }

    fun save(withCredential: Boolean) {
        if (waitingForFile) return
        waitingForFile = true
        pendingPrivate = withCredential
        try {
            if (withCredential) writePrivate.launch(profile.file.removeSuffix(".prf.xml") + "-private.prf.xml")
            else writeShareable.launch(profile.file)
        } catch (_: ActivityNotFoundException) {
            onResult(R.string.profile_save_failed)
            close()
        }
    }

    if (!waitingForFile) AlertDialog(
        onDismissRequest = close,
        title = { HostTranslatableText(profile.templateTitle) },
        text = { HostTranslatableText(R.string.profile_private_warning) },
        confirmButton = {
            TextButton(onClick = { save(withCredential = true) }) { HostTranslatableText(R.string.profile_save_private) }
        },
        dismissButton = {
            TextButton(onClick = { save(withCredential = false) }) { HostTranslatableText(R.string.profile_save_shareable) }
        },
    )
}

@Composable
internal fun TaskerProfileList() {
    val context = LocalContext.current
    var choice by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    var status by rememberSaveable { mutableIntStateOf(0) }

    TemplateCaption(R.string.profile_intro)
    for (profile in TaskerProfile.entries) {
        TemplateRow(profile.templateTitle, profile.description, profile.icon) {
            status = 0
            choice = profile
        }
    }
    choice?.let { profile ->
        TaskerProfileSaveDialog(profile, close = { choice = null }, onResult = { status = it })
    }
    if (status != 0) HostTranslatableText(status, style = MaterialTheme.typography.bodyMedium,
        color = if (status in setOf(R.string.profile_save_failed, R.string.profile_private_local_only))
            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
    ExpandablePanel(stringResource(R.string.profile_help), icon = "info", card = true) {
        HostTranslatableText(R.string.profile_import_step)
        HostTranslatableText(R.string.profile_setup_step)
        val launch = remember(context) { context.packageManager.getLaunchIntentForPackage(TASKER_PACKAGE) }
        if (launch != null) TextButton(onClick = { context.tryOpen(launch) }) {
            HostTranslatableText(R.string.profile_open_tasker)
        }
    }
}
