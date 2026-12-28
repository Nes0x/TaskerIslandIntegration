package pl.nes0x.taskerislandintegration.updates

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import pl.nes0x.taskerislandintegration.design.HostActionTarget
import pl.nes0x.taskerislandintegration.design.HostTextButton
import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.design.FieldTitle
import pl.nes0x.taskerislandintegration.design.SwitchRow
import pl.nes0x.taskerislandintegration.design.appExpansionMotion

@Composable
internal fun UpdatePanel() {
    val context = LocalContext.current
    val installed = remember { context.installedVersion() }
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var available by rememberSaveable { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<Int?>(null) }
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

    Column {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FieldTitle(
                stringResource(R.string.updates_heading, installed), stringResource(R.string.updates_description),
                labelRes = R.string.updates_heading, helpRes = R.string.updates_description,
            )
            SwitchRow(R.string.updates_notification_switch, scheduled) { enabled ->
                if (!enabled) {
                    UpdateNotifications.cancel(context)
                    scheduled = false
                    denied = false
                } else if (Build.VERSION.SDK_INT >= 33 && !allowed) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else enableChecks()
            }
            if (!allowed && (scheduled || denied)) {
                HostTextButton(R.string.updates_allow_notifications, onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    }.onFailure { status = R.string.updates_settings_unavailable }
                })
            } else if (denied && !scheduled) {
                HostTranslatableText(R.string.updates_enable_again)
            }
            val checkLabel = if (checking) R.string.updates_checking else R.string.updates_check
            HostActionTarget(checkLabel) { target ->
                Button(modifier = target, enabled = !checking, onClick = {
                    checking = true
                    status = null
                    available = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { checkForUpdate(installed) }
                        available = result.getOrNull()
                        status = when {
                            result.isFailure -> R.string.updates_check_failed
                            available == null -> R.string.updates_current
                            else -> null
                        }
                        checking = false
                    }
                }) { Text(stringResource(checkLabel)) }
            }
        }
        Box(Modifier.appExpansionMotion()) {
            if (status != null || available != null) {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    status?.let { HostTranslatableText(it) }
                    available?.let { version ->
                        HostActionTarget(R.string.updates_download) { target ->
                            OutlinedButton(modifier = target, onClick = {
                                runCatching { context.startActivity(releaseIntent(version)) }.onFailure {
                                    status = R.string.updates_no_browser
                                }
                            }) { Text(stringResource(R.string.updates_download, version)) }
                        }
                    }
                }
            }
        }
    }
}
