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

    ExpandablePanel(localizedText("Aktualizacje", "Updates") + " · $installed", initiallyExpanded = initiallyExpanded) {
        Text(localizedText("Raz dziennie sprawdzaj GitHub i powiadamiaj o nowych stabilnych wersjach.",
            "Check GitHub daily and notify me about new stable releases."))
        val label = localizedText("Powiadomienia o aktualizacjach", "Update notifications")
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
            }) { Text(localizedText("Odblokuj powiadomienia w systemie", "Allow notifications in system settings")) }
        } else if (denied && !scheduled) {
            Text(localizedText("Włącz ponownie, aby zaplanować sprawdzanie.", "Switch on again to schedule checks."))
        }
        Button(enabled = !checking, onClick = {
            checking = true
            status = ""
            available = null
            scope.launch {
                val result = withContext(Dispatchers.IO) { checkForUpdate(installed) }
                available = result.getOrNull()
                status = when {
                    result.isFailure -> localizedText("Nie udało się sprawdzić wersji. Spróbuj później.",
                        "Could not check for updates. Try again later.")
                    available == null -> localizedText("Masz aktualną wersję.", "You are up to date.")
                    else -> ""
                }
                checking = false
            }
        }) {
            Text(if (checking) localizedText("Sprawdzanie…", "Checking…")
                else localizedText("Sprawdź aktualizacje", "Check for updates"))
        }
        if (status.isNotEmpty()) Text(status)
        available?.let { version ->
            OutlinedButton(onClick = {
                runCatching { context.startActivity(releaseIntent(version)) }.onFailure {
                    status = localizedText("Brak przeglądarki.", "No browser available.")
                }
            }) { Text(localizedText("Pobierz $version z GitHuba", "Get $version on GitHub")) }
        }
    }
}
