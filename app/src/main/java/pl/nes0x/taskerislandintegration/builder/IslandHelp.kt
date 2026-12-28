package pl.nes0x.taskerislandintegration.builder

import pl.nes0x.taskerislandintegration.design.HostTextButton
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.island.sdk.HostGrantStore
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.hasBriefPage
import pl.nes0x.islandkit.cards.configuration.hasExpanded
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.design.DesignIcon
import pl.nes0x.taskerislandintegration.design.ExpandablePanel
import pl.nes0x.taskerislandintegration.host.Connection
import pl.nes0x.taskerislandintegration.host.ESSENTIALS
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.Publisher
import pl.nes0x.taskerislandintegration.host.connectionState
import pl.nes0x.taskerislandintegration.host.instructions
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.MainActivity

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

internal fun islandSettingsIntent(kind: String): Intent {
    // DeepLinks.parse and the highlight keys in the pinned Essentials settings UI.
    val path = when (kind) {
        CardKind.BRIEF.wire -> "island/island_brief_enabled"
        CardKind.ATTACH.wire -> "island-placement/island_attachments"
        else -> "island"
    }
    return Intent(Intent.ACTION_VIEW, Uri.parse("essentials://open/$path")).setPackage(ESSENTIALS)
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
            kind == CardKind.BRIEF.wire -> context.getString(R.string.settings_brief)
            kind == CardKind.ATTACH.wire -> context.getString(R.string.settings_attach)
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
    HostTextButton(R.string.main_api, onClick = {
        context.tryOpen(Intent(context, MainActivity::class.java).putExtra(OPEN_INTEGRATION, true))
    })
}

internal fun placementHint(context: Context, kind: String, entry: IslandConfiguration): String = when (kind) {
    CardKind.BRIEF.wire -> context.getString(R.string.help_brief)
    CardKind.OPTION.wire -> context.getString(R.string.help_option)
    CardKind.ATTACH.wire -> if (entry.stringValue("match_title").isBlank())
        context.getString(R.string.help_attach)
    else context.getString(R.string.help_track)
    else -> context.getString(R.string.help_pill)
}

@Composable
internal fun VisibilityHelp(kind: String, entry: IslandConfiguration, afterSendLine: Boolean = false) {
    val context = LocalContext.current
    ExpandablePanel(context.getString(R.string.help_missing), initiallyExpanded = afterSendLine, icon = "query", card = true) {
        if (kind == CardKind.ATTACH.wire && IslandBridge.previewHostInfo?.supportsAttachments == false) {
            HostTranslatableText(R.string.help_unsupported)
        } else {
            if (kind == CardKind.ITEM.wire && entry.isDisabled("compact_visible")) {
                HostTranslatableText(R.string.help_hidden)
            } else {
                Text(placementHint(context, kind, entry))
            }
            if (kind == CardKind.ITEM.wire && !entry.isDisabled("line_visible") && entry.hasLineContent()) {
                Text(context.getString(if (afterSendLine || entry.booleanValue("peek") && !entry.booleanValue("expand"))
                    R.string.help_peek else KitR.string.line_hint_enable_after_send), style = MaterialTheme.typography.bodySmall)
            }
            if (kind == CardKind.BRIEF.wire && !entry.hasBriefPage()) {
                HostTranslatableText(R.string.help_page, style = MaterialTheme.typography.bodySmall)
            }
            if (kind == CardKind.ITEM.wire && entry.hasExpanded() || kind == CardKind.BRIEF.wire && entry.hasBriefPage()) {
                HostTranslatableText(R.string.help_view, style = MaterialTheme.typography.bodySmall)
            }
            EssentialsButton(kind)
        }
    }
}
