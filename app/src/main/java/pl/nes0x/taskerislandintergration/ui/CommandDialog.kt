package pl.nes0x.taskerislandintergration

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintergration.IslandCommand.Action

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
                    add(context.getString(R.string.impact_expiry) + " ${input["expire_s"]} s.")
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
internal fun CommandDialog(configuration: IslandConfiguration, close: () -> Unit) {
    val context = LocalContext.current
    val parsed = remember(context, configuration) { runCatching { IslandCommand.parse(context, configuration) } }
    val command = parsed.getOrNull()
    val connection = currentConnection()
    val changesEntries = command?.action in setOf(Action.SET, Action.BATCH, Action.CLEAR, Action.REMOVE)
    val blocked = command?.action == Action.OPEN_APP && !openingAllowed()
    var result by remember { mutableStateOf<CommandResult?>(null) }
    var failed by remember { mutableStateOf(false) }
    val canSend = !failed && result == null && command != null && !blocked &&
        (changesEntries || connection == Connection.CONNECTED)
    AlertDialog(
        onDismissRequest = close,
        title = {
            Text(if (command == null) context.getString(R.string.review_check)
                else configurationSummary(if (command.action == Action.SET) command.target else "action", command.input))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    command == null -> {
                        Text(context.getString(R.string.review_invalid))
                        ExpandablePanel(context.getString(R.string.review_details)) { Text(parsed.exceptionOrNull()?.message.orEmpty()) }
                    }
                    failed -> Text(context.getString(R.string.review_failed))
                    result != null -> Text(result!!.message(context))
                    blocked -> { Text(Delivery.BLOCKED.message(context)); IntegrationButton() }
                    canSend -> {
                        Text(remember(command, IslandBridge.version, connection) {
                            command.impact(context, System.currentTimeMillis(), connection == Connection.CONNECTED) { IslandStore.load(context, it) }
                        })
                        if (connection != Connection.CONNECTED) Text(context.getString(R.string.review_offline))
                    }
                }
                if (command != null && !blocked && connection != Connection.CONNECTED) {
                    Text(connection.instructions(context))
                    EssentialsButton()
                } else if (result?.dispatch?.delivery == Delivery.FAILED || result?.followUp?.delivery == Delivery.FAILED) {
                    EssentialsButton()
                } else if (result?.dispatch?.delivery == Delivery.SENT && command != null) {
                    when (command.action) {
                        Action.SET -> {
                            val entry = remember(command, IslandBridge.version) {
                                IslandStore.load(context, command.target).firstOrNull { it["key"] == command.key }
                            }
                            if (entry != null && result?.audioSkipped == false) VisibilityHelp(command.target, entry)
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
        },
        confirmButton = {
            if (canSend) Button(onClick = {
                if (failed || result != null) return@Button
                runCatching { IslandBridge.submit(context, requireNotNull(command)) }
                    .onSuccess { result = it }.onFailure { failed = true }
            }) { Text(when {
                command.action == Action.CLEAR || command.action == Action.REMOVE -> context.getString(R.string.main_remove)
                connection != Connection.CONNECTED -> context.getString(R.string.review_save)
                else -> context.getString(R.string.review_send)
            }) }
            else TextButton(onClick = close) { Text(context.getString(R.string.inline_close_573daf18)) }
        },
        dismissButton = { if (canSend) TextButton(onClick = close) { Text(context.getString(R.string.main_cancel)) } },
    )
}
