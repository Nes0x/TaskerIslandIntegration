package pl.nes0x.taskerislandintegration.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.island.sdk.HostGrantStore
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.ExpandablePanel
import pl.nes0x.taskerislandintegration.builder.hasLineContent
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.hasBriefPage
import pl.nes0x.taskerislandintegration.configuration.hasExpanded
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.host.ESSENTIALS
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.Publisher
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.MainActivity

internal enum class Connection { MISSING, APPROVAL, VERIFY_ACCESS, DISCONNECTED, CONNECTED }

internal fun connectionState(host: EssentialsHost, connected: Boolean, granted: Boolean, authorized: Boolean) = when {
    connected -> Connection.CONNECTED
    host.publisher == Publisher.ABSENT -> Connection.MISSING
    !granted -> Connection.APPROVAL
    !authorized -> Connection.VERIFY_ACCESS
    else -> Connection.DISCONNECTED
}

@Composable
internal fun currentConnection(): Connection {
    val context = LocalContext.current
    val host = IslandBridge.essentials
    val connected = IslandBridge.connected
    fun read(): Connection {
        if (connected) return Connection.CONNECTED
        val store = HostGrantStore(context)
        return connectionState(host, connected, ESSENTIALS in store.granted(), store.isAuthorized(ESSENTIALS))
    }
    var state by remember(context, host, connected) { mutableStateOf(read()) }
    LifecycleResumeEffect(host, connected) {
        state = read()
        onPauseOrDispose {}
    }
    return state
}

internal fun Connection.instructions(context: Context) = when (this) {
    Connection.MISSING -> context.getString(R.string.essentials_not_found)
    Connection.APPROVAL -> context.getString(R.string.connection_approval)
    Connection.VERIFY_ACCESS -> context.getString(R.string.connection_verify)
    Connection.DISCONNECTED -> context.getString(R.string.connection_disconnected)
    Connection.CONNECTED -> ""
}

internal fun islandSettingsIntent(kind: String): Intent {
    // DeepLinks.parse and the highlight keys in the pinned Essentials settings UI.
    val path = when (kind) {
        "brief" -> "island/island_brief_enabled"
        "attach" -> "island-placement/island_attachments"
        else -> "island"
    }
    return Intent(Intent.ACTION_VIEW, Uri.parse("essentials://open/$path")).setPackage(ESSENTIALS)
}

internal fun Context.tryOpen(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

@Composable
internal fun EssentialsButton(kind: String = "") {
    val context = LocalContext.current
    val missing = IslandBridge.essentials.publisher == Publisher.ABSENT && !IslandBridge.connected
    var failed by remember(kind, missing) { mutableStateOf(false) }
    TextButton(onClick = {
        val opened = if (missing) {
            context.tryOpen(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/sameerasw/essentials/releases")))
        } else {
            context.tryOpen(islandSettingsIntent(kind)) ||
                context.packageManager.getLaunchIntentForPackage(ESSENTIALS)?.let(context::tryOpen) == true
        }
        failed = !opened
    }) {
        Text(when {
            missing -> context.getString(R.string.essentials_github)
            kind == "brief" -> context.getString(R.string.settings_brief)
            kind == "attach" -> context.getString(R.string.settings_attach)
            else -> context.getString(R.string.settings_island)
        })
    }
    if (failed) Text(if (missing) "github.com/sameerasw/essentials/releases" else
        context.getString(R.string.settings_failed))
}

@Composable
internal fun openingAllowed(): Boolean {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(IslandStore.allowOpen(context)) }
    LifecycleResumeEffect(context) {
        allowed = IslandStore.allowOpen(context)
        onPauseOrDispose {}
    }
    return allowed
}

internal const val OPEN_INTEGRATION = "open_integration_settings"

@Composable
internal fun IntegrationButton() {
    val context = LocalContext.current
    TextButton(onClick = {
        context.tryOpen(Intent(context, MainActivity::class.java).putExtra(OPEN_INTEGRATION, true))
    }) { Text(context.getString(R.string.main_api)) }
}

internal fun placementHint(context: Context, kind: String, entry: IslandConfiguration): String = when (kind) {
    "brief" -> context.getString(R.string.help_brief)
    "option" -> context.getString(R.string.help_option)
    "attach" -> if (entry.stringValue("match_title").isBlank())
        context.getString(R.string.help_attach)
    else context.getString(R.string.help_track)
    else -> context.getString(R.string.help_pill)
}

@Composable
internal fun VisibilityHelp(kind: String, entry: IslandConfiguration, afterSendLine: Boolean = false) {
    val context = LocalContext.current
    ExpandablePanel(context.getString(R.string.help_missing), initiallyExpanded = afterSendLine, icon = "query", card = true) {
        if (kind == "attach" && IslandBridge.previewHostInfo?.supportsAttachments == false) {
            Text(context.getString(R.string.help_unsupported))
        } else {
            if (kind == "item" && entry.isDisabled("compact_visible")) {
                Text(context.getString(R.string.help_hidden))
            } else {
                Text(placementHint(context, kind, entry))
            }
            if (kind == "item" && !entry.isDisabled("line_visible") && entry.hasLineContent()) {
                Text(context.getString(if (afterSendLine || entry.booleanValue("peek") && !entry.booleanValue("expand"))
                    R.string.help_peek else R.string.line_hint_enable_after_send), style = MaterialTheme.typography.bodySmall)
            }
            if (kind == "brief" && !entry.hasBriefPage()) {
                Text(context.getString(R.string.help_page), style = MaterialTheme.typography.bodySmall)
            }
            if (kind == "item" && entry.hasExpanded() || kind == "brief" && entry.hasBriefPage()) {
                Text(context.getString(R.string.help_view), style = MaterialTheme.typography.bodySmall)
            }
            EssentialsButton(kind)
        }
    }
}
