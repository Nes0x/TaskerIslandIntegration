package pl.nes0x.taskerislandintegration

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants

internal enum class TaskerProfile(
    val file: String,
    @StringRes val title: Int,
    @StringRes val description: Int,
    @DrawableRes val icon: Int,
) {
    BATTERY(
        "tasker-island-battery.prf.xml", R.string.profile_battery, R.string.profile_battery_desc,
        R.drawable.ic_template_battery,
    ),
    CHARGING(
        "tasker-island-charging.prf.xml", R.string.profile_charging, R.string.profile_charging_desc,
        R.drawable.ic_plugin_action,
    ),
}

internal fun TaskerProfile.exportFilename(privateExport: Boolean): String =
    if (privateExport) file.removeSuffix(".prf.xml") + "-private.prj.xml" else file

private const val SUB_BUNDLE = "net.dinglisch.android.tasker.subbundled"
private val islandActionEditor = pl.nes0x.taskerislandintergration.EditIslandAction::class.java.name

// Tasker identifies an action plug-in by its registered package and edit activity.
internal fun taskerPluginActionCode(packageName: String, editActivity: String): Int =
    (kotlin.math.abs("A.$packageName.$editActivity".hashCode().toLong()) + 1000)
        .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

private fun String.xmlText(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

/**
 * Generate a shareable profile or a private Tasker project, never a backup or restore file.
 * Shareable profiles never include credentials. Only the explicit private export supplies one.
 */
internal fun TaskerProfile.document(context: Context, credential: String? = null): String {
    val profileName = "Tasker Island - " + context.getString(title)
    val profileId = if (this == TaskerProfile.BATTERY) 3401 else 3411
    val enterId = profileId + 1
    val exitId = profileId + 2
    val charging = this == TaskerProfile.CHARGING
    val key = if (charging) "tasker_starter_charging" else "tasker_starter_battery"
    val show = mapOf(
        "kind" to "item", "key" to key,
        "text" to if (charging) context.getString(R.string.profile_charging_text) else "%BATT%",
    )
    val remove = mapOf("action" to "remove", "kind" to "item", "key" to key)

    return buildString {
        appendLine("""<TaskerData sr="" dvi="1" tv="6.5.11">""")
        appendLine("""  <Profile sr="prof$profileId" ve="2">""")
        appendLine("    <cdate>1764547200000</cdate><edate>1764547200000</edate>")
        appendLine("    <flags>8</flags>")
        appendLine("    <id>$profileId</id><mid0>$enterId</mid0>")
        if (charging) appendLine("    <mid1>$exitId</mid1>")
        appendLine("    <nme>${profileName.xmlText()}</nme>")
        if (charging) {
            // Tasker's built-in Power (Any source) state.
            appendLine("""    <State sr="con0" ve="2"><code>10</code><Int sr="arg0" val="0"/></State>""")
        } else {
            // Tasker's built-in Battery Changed event.
            appendLine("""    <Event sr="con0" ve="2"><code>203</code></Event>""")
        }
        appendLine("  </Profile>")
        if (credential != null) {
            val taskIds = if (charging) "$enterId,$exitId" else enterId.toString()
            appendLine("""  <Project sr="proj0" ve="2">""")
            appendLine("    <cdate>1764547200000</cdate>")
            appendLine("    <name>${profileName.xmlText()}</name>")
            appendLine("    <pids>$profileId</pids><tids>$taskIds</tids>")
            appendLine("  </Project>")
        }
        appendTask(context, enterId, "$profileName - Show", show, credential)
        if (charging) appendTask(context, exitId, "$profileName - Remove", remove, credential)
        appendLine("</TaskerData>")
    }
}

private fun StringBuilder.appendTask(
    context: Context, id: Int, name: String, configuration: IslandConfiguration, credential: String?,
) {
    val block = TaskerBlock.IslandAction
    val safeValues = configuration - "token"
    val fields = if (credential == null) safeValues else safeValues + ("token" to credential)
    val bundle = PluginProtocol.configurationBundle(block, fields).apply {
        putBoolean(SUB_BUNDLE, true)
        putString(TaskerPluginConstants.EXTRA_STRING_BLURB, context.getString(block.label))
    }
    appendLine("""  <Task sr="task$id">""")
    appendLine("    <cdate>1764547200000</cdate><edate>1764547200000</edate>")
    appendLine("    <id>$id</id><nme>${name.xmlText()}</nme><pri>100</pri>")
    appendLine("""    <Action sr="act0" ve="7">""")
    val packageName = context.packageName
    appendLine("      <code>${taskerPluginActionCode(packageName, islandActionEditor)}</code>")
    appendLine("""      <Bundle sr="arg0"><Vals sr="val">""")
    for (key in bundle.keySet().sorted()) {
        @Suppress("DEPRECATION")
        val item = requireNotNull(bundle.get(key))
        require(item is String || item is Int || item is Boolean)
        appendLine("        <$key>${item.toString().xmlText()}</$key>")
        appendLine("        <$key-type>${item.javaClass.name}</$key-type>")
    }
    appendLine("      </Vals></Bundle>")
    appendLine("""      <Str sr="arg1" ve="3">$packageName</Str>""")
    appendLine("""      <Str sr="arg2" ve="3">$islandActionEditor</Str>""")
    appendLine("""      <Int sr="arg3" val="5"/>""")
    appendLine("    </Action>")
    appendLine("  </Task>")
}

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
internal fun TaskerProfileList() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choice by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    var pending by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    var pendingPrivate by rememberSaveable { mutableStateOf(false) }
    var status by rememberSaveable { mutableIntStateOf(0) }

    fun finished(uri: Uri?, withCredential: Boolean) {
        val profile = pending
        val matchingRequest = pendingPrivate == withCredential
        pending = null
        pendingPrivate = false
        if (uri == null || profile == null || !matchingRequest) return
        if (withCredential && !isLocalTaskerProfileDestination(uri)) {
            status = R.string.profile_private_local_only
            return
        }

        scope.launch {
            status = try {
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
        }
    }

    val writeShareable = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) {
        finished(it, withCredential = false)
    }
    val writePrivate = rememberLauncherForActivityResult(CreateLocalTaskerProfile()) {
        finished(it, withCredential = true)
    }

    fun save(profile: TaskerProfile, withCredential: Boolean) {
        pending = profile
        pendingPrivate = withCredential
        status = 0
        choice = null
        try {
            if (withCredential) writePrivate.launch(profile.exportFilename(privateExport = true))
            else writeShareable.launch(profile.exportFilename(privateExport = false))
        } catch (_: ActivityNotFoundException) {
            pending = null
            pendingPrivate = false
            status = R.string.profile_save_failed
        }
    }

    TemplateCaption(R.string.profile_intro)
    for (profile in TaskerProfile.entries) {
        TemplateRow(profile.title, profile.description, profile.icon) { choice = profile }
    }
    choice?.let { profile ->
        AlertDialog(
            onDismissRequest = { choice = null },
            title = { Text(stringResource(profile.title)) },
            text = { Text(stringResource(R.string.profile_private_warning)) },
            confirmButton = {
                TextButton(onClick = { save(profile, withCredential = true) }) {
                    Text(stringResource(R.string.profile_save_private))
                }
            },
            dismissButton = {
                TextButton(onClick = { save(profile, withCredential = false) }) {
                    Text(stringResource(R.string.profile_save_shareable))
                }
            },
        )
    }
    if (status != 0) Text(
        stringResource(status), style = MaterialTheme.typography.bodyMedium,
        color = if (status in setOf(R.string.profile_save_failed, R.string.profile_private_local_only))
            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
    ExpandablePanel(stringResource(R.string.profile_help), icon = "info", card = true) {
        Text(stringResource(R.string.profile_project_import_step))
        Text(stringResource(R.string.profile_import_step))
        Text(stringResource(R.string.profile_setup_step))
        val launch = remember(context) { context.packageManager.getLaunchIntentForPackage(TASKER_PACKAGE) }
        if (launch != null) TextButton(onClick = { context.tryOpen(launch) }) {
            Text(stringResource(R.string.profile_open_tasker))
        }
    }
}
