package pl.nes0x.taskerislandintegration.builder

import pl.nes0x.taskerislandintegration.design.HostTextButton
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.CardCommand as Action
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.checkEmbeddedImages
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.validation.modeLabelResource
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.preview.BuilderSamplePreview
import pl.nes0x.taskerislandintegration.design.DesignIcon
import pl.nes0x.taskerislandintegration.design.ExpandablePanel
import pl.nes0x.taskerislandintegration.host.Connection
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.host.instructions
import pl.nes0x.taskerislandintegration.island.CommandResult
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.IslandCommand
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.island.displayRequestIssue
import pl.nes0x.taskerislandintegration.storage.IslandStore

internal fun IslandCommand.impact(context: Context, now: Long, connected: Boolean = true, load: (String) -> List<IslandConfiguration>): String {
    val existing = load(target)
    val match = existing.any { it["key"] == key && IslandEntries.isLive(it, now) }
    return when (action) {
        Action.SET, Action.BATCH -> {
            val updates = if (action == Action.BATCH) IslandEntries.batch(context, input, now, load)
                else mapOf(target to IslandEntries.upsert(existing, target, key, input, now))
            val lost = updates.flatMap { (kind, entries) ->
                load(kind).filter { old -> IslandEntries.isLive(old, now) && entries.none { it["key"] == old["key"] } }
                    .map { (modeLabelResource(kind)?.let(context::getString) ?: kind) + " · " + it.stringValue("key") }
            }
            buildList {
                add(when {
                    action == Action.BATCH -> context.getString(R.string.impact_batch)
                    !match -> context.getString(R.string.impact_new)
                    input.booleanValue("merge") -> context.getString(R.string.impact_merge)
                    else -> context.getString(R.string.impact_replace)
                })
                if (lost.isNotEmpty()) add(context.getString(R.string.impact_lost) + " · " + lost.joinToString())
                if (connected && input.booleanValue("expand")) add(context.getString(R.string.impact_expand))
                else if (connected && input.booleanValue("peek")) add(context.getString(R.string.impact_peek))
                if (input.stringValue("expire_s").toLongOrNull()?.let { it > 0 } == true)
                    add(context.getString(R.string.impact_expiry, input.stringValue("expire_s")))
            }.joinToString(" ")
        }
        Action.CLEAR, Action.REMOVE -> {
            val count = if (action == Action.CLEAR) clearTargets.sumOf { load(it).size } else existing.count { it["key"] == key }
            context.getString(R.string.impact_remove, count)
        }
        Action.REPUBLISH -> context.getString(R.string.impact_resend)
        Action.OPEN_APP -> context.getString(R.string.impact_open)
        Action.PEEK -> context.getString(R.string.impact_line)
        Action.EXPAND -> context.getString(R.string.impact_view)
        else -> commandDescription(action.wire)?.let(context::getString).orEmpty()
    }
}

@Composable
internal fun CommandDialog(
    configuration: IslandConfiguration,
    literalPreviewMode: String? = null,
    onResult: ((IslandCommand, CommandResult?) -> Unit)? = null,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val images = remember(configuration) { checkEmbeddedImages(configuration) }
    val parsed = remember(context, images) { runCatching { IslandCommand.parse(context, images.configuration) } }
    val command = parsed.getOrNull()
    val connection = currentConnection()
    val removesEntries = command?.action in setOf(Action.CLEAR, Action.REMOVE)
    val changesEntries = removesEntries || command?.action in setOf(Action.SET, Action.BATCH)
    val blocked = command?.action == Action.OPEN_APP && !openingAllowed()
    val currentTargetIssue = remember(command, IslandBridge.version) {
        command?.takeIf { it.action in setOf(Action.PEEK, Action.EXPAND) }?.let {
            val item = IslandStore.load(context, CardKind.ITEM.wire).firstOrNull { entry ->
                entry["key"] == it.key && IslandEntries.isLive(entry, System.currentTimeMillis())
            }
            it.displayRequestIssue(item)
        }
    }
    var result by remember { mutableStateOf<CommandResult?>(null) }
    var failed by remember { mutableStateOf(false) }
    val canSend = !failed && result == null && command != null && !blocked && currentTargetIssue == null &&
        (changesEntries || connection == Connection.CONNECTED)
    AlertDialog(
        onDismissRequest = close,
        title = {
            Text(if (literalPreviewMode != null) context.getString(R.string.review_test)
                else if (command == null) context.getString(R.string.review_check)
                else configurationSummary(if (command.action == Action.SET) command.target else Action.MODE, command.input))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (images.omitted) HostTranslatableText(KitR.string.image_size_field_warning)
                when {
                    command == null -> {
                        HostTranslatableText(R.string.review_invalid)
                        ExpandablePanel(context.getString(R.string.review_details)) { Text(parsed.exceptionOrNull()?.message.orEmpty()) }
                    }
                    failed -> HostTranslatableText(KitR.string.review_failed)
                    result != null -> ReviewResult(result!!)
                    blocked -> { Text(Delivery.BLOCKED.message(context)); IntegrationButton() }
                    currentTargetIssue != null -> Text(currentTargetIssue.message(context))
                    canSend -> {
                        if (literalPreviewMode != null) {
                            HostTranslatableText(R.string.review_sample_warning)
                            BuilderSamplePreview(literalPreviewMode, configuration)
                            HostTranslatableText(R.string.review_send_literal_warning)
                        }
                        Text(remember(command, IslandBridge.version, connection) {
                            command.impact(context, System.currentTimeMillis(), connection == Connection.CONNECTED) { IslandStore.load(context, it) }
                        })
                        if (connection != Connection.CONNECTED) {
                            Text(stringResource(if (removesEntries) R.string.review_offline_remove else R.string.review_offline))
                        }
                    }
                }
                if (command != null && result == null && !blocked && connection != Connection.CONNECTED) {
                    Text(connection.instructions(context))
                    EssentialsButton()
                } else if (command != null) {
                    result?.let { CommandResultHelp(command, it) }
                }
            }
        },
        confirmButton = {
            if (canSend) Button(onClick = {
                if (failed || result != null) return@Button
                val submitted = requireNotNull(command)
                runCatching { IslandBridge.submit(context, submitted) }
                    .onSuccess { if (onResult != null) onResult(submitted, it) else result = it }
                    .onFailure { if (onResult != null) onResult(submitted, null) else failed = true }
            }) { Text(when {
                literalPreviewMode != null -> context.getString(
                    if (connection == Connection.CONNECTED) R.string.review_send_literal else R.string.review_save_literal,
                )
                removesEntries -> context.getString(R.string.main_remove)
                connection != Connection.CONNECTED -> context.getString(R.string.review_save)
                else -> context.getString(R.string.review_send)
            }) }
            else HostTextButton(KitR.string.inline_close_573daf18, onClick = close)
        },
        dismissButton = { if (canSend) HostTextButton(KitR.string.main_cancel, onClick = close) },
    )
}

@Composable
internal fun CommandResultHelp(command: IslandCommand, result: CommandResult) {
    val context = LocalContext.current
    if (result.dispatch.delivery in setOf(Delivery.FAILED, Delivery.OFFLINE) ||
        result.followUp?.delivery == Delivery.FAILED
    ) {
        EssentialsButton()
    } else if (result.dispatch.delivery == Delivery.SENT) {
        when (command.action) {
            Action.SET -> {
                val entry = remember(command, IslandBridge.version) {
                    IslandStore.load(context, command.target).firstOrNull { it["key"] == command.key }
                }
                if (entry != null && !result.audioSkipped) {
                    val requestedLine = command.target == CardKind.ITEM.wire && command.input.booleanValue("peek") &&
                        !command.input.booleanValue("expand") && !entry.isDisabled("line_visible") && entry.hasLineContent()
                    VisibilityHelp(command.target, entry, afterSendLine = requestedLine)
                }
            }
            Action.EXPAND, Action.PEEK, Action.OPEN_APP -> {
                ExpandablePanel(context.getString(R.string.help_no_effect)) {
                    Text(when (command.action) {
                        Action.OPEN_APP -> context.getString(R.string.help_open)
                        Action.EXPAND -> context.getString(R.string.help_expand)
                        else -> context.getString(R.string.help_peek)
                    })
                    EssentialsButton()
                }
            }
            else -> Unit
        }
    }
}

internal fun CommandResult.reviewMessages(context: Context): List<String> = buildList {
    val delivery = dispatch.delivery
    val fallback = when {
        delivery == Delivery.SENT && audioSkipped -> context.getString(R.string.review_audio_skipped)
        delivery == Delivery.SENT -> context.getString(R.string.review_sent_short)
        delivery == Delivery.OFFLINE && saved -> context.getString(R.string.review_saved_offline)
        else -> delivery.message(context)
    }
    add(fallback)
    if (saved && delivery !in setOf(Delivery.SENT, Delivery.OFFLINE)) {
        add(context.getString(R.string.delivery_saved))
    }
    removed?.let {
        add(if (it == 0) context.getString(R.string.delivery_no_match)
            else context.getString(R.string.delivery_removed, it))
    }
    if (extensionsSkipped) add(context.getString(R.string.review_extensions_short))
    val extra = followUp?.delivery
    if (extra != null && extra != delivery && extra != Delivery.SENT) {
        add(context.getString(R.string.review_follow_up_short, extra.message(context)))
    }
}

@Composable
private fun ReviewResult(result: CommandResult) {
    val messages = result.reviewMessages(LocalContext.current)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val statusIcon = when (result.dispatch.delivery) {
                    Delivery.SENT -> if (result.audioSkipped) "query" else "installed"
                    Delivery.OFFLINE -> if (result.saved) "save" else "query"
                    Delivery.PENDING -> "time"
                    else -> "query"
                }
                DesignIcon(statusIcon, Modifier.size(20.dp))
                Text(messages.first(), style = MaterialTheme.typography.titleSmall)
            }
            messages.drop(1).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
