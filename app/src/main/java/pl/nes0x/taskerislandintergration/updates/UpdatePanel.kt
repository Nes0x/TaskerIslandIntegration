package pl.nes0x.taskerislandintergration

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun UpdatePanel(initiallyExpanded: Boolean = false) {
    val context = LocalContext.current
    val installed = remember { context.installedVersion() }
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var available by rememberSaveable { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    var scheduled by remember { mutableStateOf(UpdateNotifications.scheduled(context)) }
    var allowed by remember { mutableStateOf(UpdateNotifications.allowed(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        allowed = UpdateNotifications.allowed(context)
        onPauseOrDispose { }
    }

    fun enableChecks() {
        scheduled = UpdateNotifications.schedule(context)
        denied = !scheduled
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = UpdateNotifications.allowed(context)
        if (granted) enableChecks() else denied = true
    }

    ExpandablePanel(stringResource(R.string.updates_heading, installed), initiallyExpanded = initiallyExpanded) {
        Text(stringResource(R.string.updates_description))
        val label = stringResource(R.string.updates_notification_switch)
        Switch(modifier = Modifier.semantics { contentDescription = label }, checked = scheduled, onCheckedChange = { enabled ->
            if (!enabled) {
                UpdateNotifications.cancel(context)
                scheduled = false
                denied = false
            } else if (Build.VERSION.SDK_INT >= 33 && !allowed) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else enableChecks()
        })
        if (!allowed && (scheduled || denied)) {
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text(stringResource(R.string.updates_allow_notifications)) }
        } else if (denied && !scheduled) {
            Text(stringResource(R.string.updates_enable_again))
        }
        Button(enabled = !checking, onClick = {
            checking = true
            status = ""
            available = null
            scope.launch {
                val result = withContext(Dispatchers.IO) { checkForUpdate(installed) }
                available = result.getOrNull()
                status = when {
                    result.isFailure -> context.getString(R.string.updates_check_failed)
                    available == null -> context.getString(R.string.updates_current)
                    else -> ""
                }
                checking = false
            }
        }) {
            Text(stringResource(if (checking) R.string.updates_checking else R.string.updates_check))
        }
        if (status.isNotEmpty()) Text(status)
        available?.let { version ->
            OutlinedButton(onClick = {
                runCatching { context.startActivity(releaseIntent(version)) }.onFailure {
                    status = context.getString(R.string.updates_no_browser)
                }
            }) { Text(stringResource(R.string.updates_download, version)) }
        }
    }
}
