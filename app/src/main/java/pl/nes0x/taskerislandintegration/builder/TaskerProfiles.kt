package pl.nes0x.taskerislandintegration

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import org.json.JSONObject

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

internal const val PROFILE_TOKEN_VARIABLE = "%TI_ISLAND_TOKEN"
private const val RECEIVER_PACKAGE = "pl.nes0x.taskerislandintergration"

private fun String.xmlText(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

/**
 * Generate an individual Tasker profile, never a backup or restore file.
 * The Tasker variable refers to a credential stored by the user inside Tasker, not in this export.
 */
internal fun TaskerProfile.document(context: Context): String {
    val profileName = "Tasker Island - " + context.getString(title)
    val profileId = if (this == TaskerProfile.BATTERY) 3401 else 3411
    val enterId = profileId + 1
    val exitId = profileId + 2
    val charging = this == TaskerProfile.CHARGING
    val key = if (charging) "tasker_starter_charging" else "tasker_starter_battery"
    val show = JSONObject().put("kind", "item").put("key", key)
        .put("text", if (charging) context.getString(R.string.profile_charging_text) else "%BATT%")
    val remove = JSONObject().put("action", "remove").put("kind", "item").put("key", key)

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
        appendTask(enterId, "$profileName - Show", show)
        if (charging) appendTask(exitId, "$profileName - Remove", remove)
        appendLine("</TaskerData>")
    }
}

private fun StringBuilder.appendTask(id: Int, name: String, payload: JSONObject) {
    appendLine("""  <Task sr="task$id">""")
    appendLine("    <cdate>1764547200000</cdate><edate>1764547200000</edate>")
    appendLine("    <id>$id</id><nme>${name.xmlText()}</nme><pri>100</pri>")
    appendLine("""    <Action sr="act0" ve="7">""")
    appendLine("      <code>877</code>") // System > Send Intent
    appendLine("""      <Str sr="arg0" ve="3">$SEND_ACTION</Str>""")
    appendLine("""      <Int sr="arg1" val="0"/>""")
    appendLine("""      <Str sr="arg2" ve="3"/><Str sr="arg3" ve="3"/>""")
    appendLine("""      <Str sr="arg4" ve="3">json:${payload.toString().xmlText()}</Str>""")
    appendLine("""      <Str sr="arg5" ve="3">token:$PROFILE_TOKEN_VARIABLE</Str><Str sr="arg6" ve="3"/>""")
    appendLine("""      <Str sr="arg7" ve="3">$RECEIVER_PACKAGE</Str>""")
    appendLine("""      <Str sr="arg8" ve="3">$RECEIVER_PACKAGE.SendReceiver</Str>""")
    appendLine("""      <Int sr="arg9" val="0"/>""") // Broadcast Receiver
    appendLine("    </Action>")
    appendLine("  </Task>")
}

@Composable
internal fun TaskerProfileList() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    var status by rememberSaveable { mutableIntStateOf(0) }
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri ->
        val profile = pending
        pending = null
        if (uri != null && profile != null) scope.launch {
            status = try {
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use {
                        it.write(profile.document(context))
                    }
                }
                R.string.profile_saved
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                R.string.profile_save_failed
            }
        }
    }

    TemplateCaption(R.string.profile_intro)
    for (profile in TaskerProfile.entries) {
        TemplateRow(profile.title, profile.description, profile.icon) {
            pending = profile
            status = 0
            try {
                write.launch(profile.file)
            } catch (_: android.content.ActivityNotFoundException) {
                pending = null
                status = R.string.profile_save_failed
            }
        }
    }
    if (status != 0) Text(
        stringResource(status), style = MaterialTheme.typography.bodyMedium,
        color = if (status == R.string.profile_save_failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
    ExpandablePanel(stringResource(R.string.profile_help), icon = "info", card = true) {
        Text(stringResource(R.string.profile_import_step))
        Text(stringResource(R.string.profile_setup_step, PROFILE_TOKEN_VARIABLE))
        val launch = remember(context) { context.packageManager.getLaunchIntentForPackage(TASKER_PACKAGE) }
        if (launch != null) TextButton(onClick = { context.tryOpen(launch) }) {
            Text(stringResource(R.string.profile_open_tasker))
        }
    }
}
