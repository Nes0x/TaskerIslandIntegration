package pl.nes0x.taskerislandintegration.island

import android.content.Context
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.hasExpanded
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.taskerislandintegration.host.HostSession
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.host.Dispatch
import pl.nes0x.islandkit.cards.configuration.CardCommand as Action
import pl.nes0x.taskerislandintegration.storage.IslandStore

/** Apply one validated command. Store updates precede publication, even while disconnected. */
internal class CommandExecutor(
    private val session: HostSession,
    private val publish: (Context, Set<String>, String?) -> CommandResult,
) {
    fun execute(context: Context, command: IslandCommand, allowOpen: Boolean): CommandResult = with(command) {
        when (action) {
            Action.CLEAR -> clear(context, clearTargets)
            Action.REMOVE -> remove(context, command)
            Action.EXPAND, Action.PEEK -> display(context.applicationContext, command)
            Action.COLLAPSE, Action.DISMISS -> CommandResult(session.closeSurface(target, surfaceKey, action == Action.DISMISS))
            Action.OPEN_APP -> CommandResult(if (allowOpen) session.openSurface(surfaceKey) else Delivery.BLOCKED)
            Action.KEEP_ALIVE -> CommandResult(session.keepAlive(surfaceKey))
            Action.REPUBLISH -> publish(context, IslandEntries.kinds, null)
            Action.BATCH -> batch(context, input)
            Action.SET -> upsert(context, target, key, input)
        }
    }

    private fun clear(context: Context, kinds: Set<String>): CommandResult {
        if (CardKind.BRIEF.wire in kinds) session.closeActiveBrief()
        val count = kinds.sumOf { IslandStore.load(context, it).size }
        IslandStore.save(context, kinds.associateWith { emptyList() })
        return publish(context, emptySet(), null).copy(removed = count)
    }

    private fun remove(context: Context, command: IslandCommand): CommandResult = with(command) {
        if (target == CardKind.BRIEF.wire) session.closeSurface(target, surfaceKey)
        val entries = IslandStore.load(context, target)
        val remaining = entries.filterNot { it["key"] == key }
        if (remaining.size != entries.size) IslandStore.save(context, target, remaining)
        publish(context, emptySet(), null).copy(removed = entries.size - remaining.size)
    }

    private fun batch(context: Context, input: IslandConfiguration): CommandResult {
        val updates = IslandEntries.batch(context, input, System.currentTimeMillis()) { IslandStore.load(context, it) }
        IslandStore.save(context, updates)
        return publish(context, updates.keys, null).copy(saved = true)
    }

    private fun display(app: Context, command: IslandCommand): CommandResult {
        val item = IslandStore.load(app, CardKind.ITEM.wire).firstOrNull {
            it["key"] == command.key && IslandEntries.isLive(it, System.currentTimeMillis())
        }
        command.displayRequestIssue(item)?.let { return CommandResult(it) }
        if (command.action == Action.EXPAND) return CommandResult(session.expand(command.key))
        return CommandResult(peek(command.key, command.input) { isCurrent(app, item) })
    }

    private fun isCurrent(app: Context, entry: IslandConfiguration?) =
        entry != null && IslandEntries.isLive(entry, System.currentTimeMillis()) && IslandStore.load(app, CardKind.ITEM.wire).any { it === entry }

    fun peekFromGesture(context: Context, key: String) {
        val app = context.applicationContext
        val entry = IslandStore.load(app, CardKind.ITEM.wire).firstOrNull { it["key"] == key } ?: return
        if (!entry.isDisabled("line_visible")) peek(key, emptyMap()) { isCurrent(app, entry) }
    }

    private fun peek(key: String, raw: IslandConfiguration, isCurrent: () -> Boolean): Dispatch {
        val duration = raw.stringValue("peek_ms").trim().toLongOrNull() ?: DEFAULT_PEEK_MS
        val durationMilliseconds = if (duration == 0L) 0L else duration.coerceIn(Action.peekRangeMs)
        return session.afterPublication(isCurrent) { peek(key, durationMilliseconds) }
    }

    private fun upsert(context: Context, kind: String, key: String, raw: IslandConfiguration): CommandResult {
        val entries = IslandEntries.upsert(IslandStore.load(context, kind), kind, key, raw, System.currentTimeMillis())
        val updated = entries.first()
        IslandStore.save(context, kind, entries)
        val result = publish(context, setOf(kind), key).copy(saved = true)
        if (kind != CardKind.ITEM.wire || result.dispatch.delivery != Delivery.SENT) return result
        val app = context.applicationContext
        val stillCurrent = { isCurrent(app, updated) }
        val followUp = when {
            raw.booleanValue("expand") -> if (updated.hasExpanded()) session.afterPublication(stillCurrent) { expand(key) }
                else Dispatch(Delivery.NO_VIEW)
            raw.booleanValue("peek") -> if (updated.isDisabled("line_visible")) Dispatch(Delivery.NO_LINE)
                else peek(key, raw, stillCurrent)
            else -> null
        }
        return result.copy(followUp = followUp)
    }

    private companion object {
        const val DEFAULT_PEEK_MS = 5_000L
    }
}
