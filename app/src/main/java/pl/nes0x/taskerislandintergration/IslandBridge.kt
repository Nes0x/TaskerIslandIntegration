package pl.nes0x.taskerislandintergration

import pl.nes0x.taskerislandintergration.IslandCommand.Action
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandSurfaceKey

/** Facade for Tasker, Compose and the provider service. */
object IslandBridge {
    private val main = Handler(Looper.getMainLooper())
    private var appCtx: Context? = null
    private val expiryTask = Runnable { appCtx?.let(::republish) }
    val log = mutableStateListOf<String>()
    private val session = HostSession(main, { appCtx }, ::republish, ::note) { log.firstOrNull() }

    internal val essentials get() = session.essentials
    val connected get() = session.connected
    val previewHostInfo get() = session.previewHostInfo
    var allowOpen = false
        private set
    var version by mutableIntStateOf(0)
        private set

    fun note(message: String) {
        log.add(0, message)
        while (log.size > 40) log.removeAt(log.lastIndex)
    }

    internal fun attach(
        ctx: Context, handle: IslandHostHandle, info: HostInfo,
        identify: (Context, String) -> EssentialsHost = { context, pkg -> EssentialsHost.detect(context, pkg) },
        stillAuthorized: () -> Boolean = { true },
    ) = session.attach(ctx, handle, info, identify, stillAuthorized)

    internal fun refreshHost(ctx: Context) = session.refreshHost(ctx)
    fun updateHostInfo(info: HostInfo) = session.updateHostInfo(info)
    fun detach() = session.detach()
    fun revokeHost(ctx: Context, packageName: String) = session.revokeHost(ctx, packageName)
    fun briefPageShown(surfaceKey: String) = session.briefPageShown(surfaceKey)
    fun briefPageHidden(surfaceKey: String) = session.briefPageHidden(surfaceKey)
    fun keepAlive(surfaceKey: String) = session.keepAlive(surfaceKey)
    fun setTextInput(surfaceKey: String, active: Boolean) = session.setTextInput(surfaceKey, active)
    fun resize(surfaceKey: String, px: Int) = session.resize(surfaceKey, px)
    fun snapshot(surfaceKey: String, bitmap: Bitmap) = session.snapshot(surfaceKey, bitmap)

    fun handle(ctx: Context, input: Spec) {
        val command = IslandCommand.parse(input)
        val target = command.target
        val key = command.key
        appCtx = ctx.applicationContext
        allowOpen = Store.allowOpen(ctx)
        note("→ ${command.action.wire.ifEmpty { "set" }} $target/$key")
        when (command.action) {
            Action.CLEAR -> {
                val kinds = command.clearTargets
                if ("brief" in kinds) session.closeActiveBrief()
                Store.save(ctx, kinds.associateWith { emptyList() })
                republish(ctx)
            }
            Action.REMOVE -> {
                if (target == "brief") session.closeSurface(target, command.surfaceKey)
                Store.save(ctx, target, Store.load(ctx, target).filterNot { it["key"] == key })
                republish(ctx)
            }
            Action.EXPAND -> if (target == "item") session.expand(key)
            Action.COLLAPSE, Action.DISMISS ->
                session.closeSurface(target, command.surfaceKey, command.action == Action.DISMISS)
            Action.OPEN_APP -> if (allowOpen) session.openSurface(command.surfaceKey)
                else note(tr("✕ open_app zablokowane", "✕ open_app blocked"))
            Action.KEEP_ALIVE -> keepAlive(command.surfaceKey)
            Action.PEEK -> if (target == "item") peek(key, command.input)
            Action.REPUBLISH -> republish(ctx)
            Action.BATCH -> {
                val updates = IslandEntries.batch(command.input, System.currentTimeMillis()) { Store.load(ctx, it) }
                Store.save(ctx, updates)
                republish(ctx)
            }
            Action.SET -> {
                IslandEntries.validateKey(target, key)
                upsert(ctx, target, key, command.input)
            }
        }
    }

    private fun peek(key: String, raw: Spec, isCurrent: () -> Boolean = { true }) {
        val duration = raw.s("peek_ms").trim().toLongOrNull() ?: 5000L
        val ms = if (duration == 0L) 0L else duration.coerceIn(1000L, 8000L)
        session.afterPublication(isCurrent) { peek(key, ms) }
    }

    private fun upsert(ctx: Context, kind: String, key: String, raw: Spec) {
        val entries = IslandEntries.upsert(Store.load(ctx, kind), kind, key, raw, System.currentTimeMillis())
        val updated = entries.first()
        Store.save(ctx, kind, entries)
        republish(ctx)
        if (kind == "item") {
            val stillCurrent = { Store.load(ctx, kind).any { it === updated && IslandEntries.isLive(it, System.currentTimeMillis()) } }
            if (raw.b("expand") && updated.hasExpanded()) {
                session.afterPublication(stillCurrent) { expand(key) }
            } else if (raw.b("peek") && !raw.b("expand")) {
                peek(key, raw, stillCurrent)
            }
        }
    }

    fun republish(ctx: Context) {
        appCtx = ctx.applicationContext
        allowOpen = Store.allowOpen(ctx)
        val now = System.currentTimeMillis()
        val publication = IslandEntries.publication(now) { Store.load(ctx, it) }
        val live = publication.live
        if (publication.changes.isNotEmpty()) Store.save(ctx, publication.changes)
        main.removeCallbacks(expiryTask)
        publication.nextExpiry?.let {
            main.postDelayed(expiryTask, (it - now).coerceAtMost(86_400_000))
        }
        version++

        session.publishEntries(live, allowOpen)
        PluginProtocol.refreshStates(ctx)
        publication.expired.forEach { (kind, spec) ->
            act(ctx, spec.surfaceKey(kind), kind, spec.s("key"), "expire", spec.s("on_expire"), data = spec.s("data"))
        }
    }

    fun surfaceSpec(surfaceKey: String): Pair<String, Spec>? {
        val ctx = appCtx ?: return null
        val now = System.currentTimeMillis()
        if (IslandSurfaceKey.isAttachment(surfaceKey)) {
            val key = IslandSurfaceKey.attachmentKey(surfaceKey)
            Store.load(ctx, "attach").firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) }?.let { return "attach" to it }
        }
        if (IslandSurfaceKey.isBrief(surfaceKey)) {
            val key = IslandSurfaceKey.briefCard(surfaceKey)
            Store.load(ctx, "brief").firstOrNull { it["key"] == key && it.hasBriefPage() && IslandEntries.isLive(it, now) }?.let { return "brief" to it }
        }
        return Store.load(ctx, "item").firstOrNull { it["key"] == surfaceKey && it.hasExpanded() && IslandEntries.isLive(it, now) }?.let { "item" to it }
    }

    fun act(ctx: Context, surfaceKey: String, kind: String, key: String, gesture: String, list: String,
            id: String = "", value: String = "", data: String? = null) {
        val echo = data ?: Store.load(ctx, kind).firstOrNull { it["key"] == key }?.s("data").orEmpty()
        PluginProtocol.emit(ctx, kind, key, gesture, id, value, echo)
        for (token in Gestures.tokens(list, allowOpen)) {
            when {
                token == "callback" -> TaskerEvents.send(ctx, kind, key, gesture, id, value, echo)
                token == "open_app" -> session.openSurface(surfaceKey)
                token == "collapse" || token == "dismiss" -> session.closeSurface(kind, surfaceKey, token == "dismiss")
                token == "expand" && kind == "item" -> session.expand(key)
                token.startsWith("expand:") -> session.expand(token.substringAfter(":"))
                token == "remove" -> {
                    if (kind == "item") session.closeSurface(kind, surfaceKey)
                    handle(ctx, mapOf("action" to "remove", "kind" to kind, "key" to key))
                }
                token == "peek" && kind == "item" -> peek(key, emptyMap())
                token == "keep_alive" -> keepAlive(surfaceKey)
                token == "clear" -> handle(ctx, mapOf("action" to "clear"))
                token == "default" && kind == "item" && gesture == "expanded_tap" -> session.closeSurface(kind, surfaceKey)
            }
        }
    }

    fun dispatch(ctx: Context, wire: String, key: String) {
        val gesture = Gesture.fromWire(wire) ?: return
        main.post {
            if (!connected) return@post
            val now = System.currentTimeMillis()
            val spec = Store.load(ctx, "item").firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) }
                ?: return@post
            val actions = spec[gesture.field] ?: if (gesture == Gesture.DISMISS) "" else Gestures.default(gesture, spec.hasExpanded())
            act(ctx, key, "item", key, wire, actions, data = spec.s("data"))
        }
    }

    fun optionChanged(ctx: Context, key: String, checked: Boolean) {
        main.post {
            if (!connected) return@post
            val options = Store.load(ctx, "option")
            val now = System.currentTimeMillis()
            if (options.none { it["key"] == key && IslandEntries.isLive(it, now) }) return@post
            val updated = options.map { if (it["key"] == key) it + ("checked" to checked.toString()) else it }
            Store.save(ctx, "option", updated)
            PluginProtocol.emit(ctx, "option", key, "option", key, checked.toString(), updated.first { it["key"] == key }.s("data"))
            TaskerEvents.send(ctx, "option", key, "option", id = key, value = checked.toString())
            republish(ctx)
        }
    }

}
