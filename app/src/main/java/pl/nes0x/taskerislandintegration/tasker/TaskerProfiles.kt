package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R

internal enum class TaskerProfile(
    val file: String,
    @StringRes val title: Int,
    @StringRes val description: Int,
    @DrawableRes val icon: Int,
    @StringRes val templateTitle: Int,
    @StringRes val templateJson: Int,
) {
    BATTERY(
        "tasker-island-battery.prf.xml", R.string.profile_battery, R.string.profile_battery_desc,
        KitR.drawable.ic_template_battery, KitR.string.template_live_battery, KitR.string.template_live_battery_json,
    ),
    CHARGING(
        "tasker-island-charging.prf.xml", KitR.string.profile_charging, R.string.profile_charging_desc,
        KitR.drawable.ic_plugin_action, KitR.string.profile_charging, KitR.string.template_charging_json,
    ),
}

private const val SUB_BUNDLE = "net.dinglisch.android.tasker.subbundled"
private val islandActionEditor = pl.nes0x.taskerislandintergration.EditIslandAction::class.java.name

// Tasker identifies an action plug-in by its registered package and edit activity.
internal fun taskerPluginActionCode(packageName: String, editActivity: String): Int =
    TaskerXmlRecord.ACTION.pluginCode(packageName, editActivity)

private fun String.xmlText(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

/**
 * Generate an individual Tasker profile, never a backup or restore file.
 * Shareable profiles never include credentials. Only the explicit private export supplies one.
 */
internal fun TaskerProfile.document(context: Context, credential: String? = null): String {
    val profileName = context.getString(R.string.profile_name, context.getString(title))
    val profileId = if (this == TaskerProfile.BATTERY) 3401 else 3411
    val enterId = profileId + 1
    val exitId = profileId + 2
    val charging = this == TaskerProfile.CHARGING
    val key = if (charging) "tasker_starter_charging" else "tasker_starter_battery"
    // Keep imported profiles on their established keys, but use the matching gallery example.
    val show = parseConfiguration(context, context.getString(templateJson)) +
        mapOf("kind" to CardKind.ITEM.wire, "key" to key)
    val remove = mapOf(CardCommand.FIELD to CardCommand.REMOVE.wire, "kind" to CardKind.ITEM.wire, "key" to key)

    return buildString {
        appendLine("""<TaskerData sr="" dvi="1" tv="6.5.11">""")
        appendLine("""  <${TaskerXmlDefinition.PROFILE.tag} sr="prof$profileId" ve="2">""")
        appendLine("    <cdate>1764547200000</cdate><edate>1764547200000</edate>")
        appendLine("    <flags>8</flags>")
        appendLine("    <id>$profileId</id><mid0>$enterId</mid0>")
        if (charging) appendLine("    <mid1>$exitId</mid1>")
        appendLine("    <nme>${profileName.xmlText()}</nme>")
        if (charging) {
            // Tasker's built-in Power (Any source) state.
            appendLine("""    <${TaskerXmlRecord.STATE.tag} sr="con0" ve="2"><code>10</code><Int sr="arg0" val="0"/></${TaskerXmlRecord.STATE.tag}>""")
        } else {
            // Tasker's built-in Battery Changed event.
            appendLine("""    <${TaskerXmlRecord.EVENT.tag} sr="con0" ve="2"><code>203</code></${TaskerXmlRecord.EVENT.tag}>""")
        }
        appendLine("  </${TaskerXmlDefinition.PROFILE.tag}>")
        appendTask(context, enterId, context.getString(R.string.profile_show, profileName), show, credential)
        if (charging) appendTask(context, exitId, context.getString(R.string.profile_remove, profileName), remove, credential)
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
    appendLine("""  <${TaskerXmlDefinition.TASK.tag} sr="task$id">""")
    appendLine("    <cdate>1764547200000</cdate><edate>1764547200000</edate>")
    appendLine("    <id>$id</id><nme>${name.xmlText()}</nme><pri>100</pri>")
    appendLine("""    <${block.type.record.tag} sr="act0" ve="7">""")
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
    appendLine("    </${block.type.record.tag}>")
    appendLine("  </${TaskerXmlDefinition.TASK.tag}>")
}
