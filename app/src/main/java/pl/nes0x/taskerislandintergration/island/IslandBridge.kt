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
    private var applicationContext: Context? = null
    private val expiryTask = Runnable { applicationContext?.let(::republish) }
    val log = mutableStateListOf<String>()
    private val session = HostSession(main, { applicationContext }, ::republish, ::note) { log.firstOrNull() }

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
        context: Context, handle: IslandHostHandle, info: HostInfo,
        identify: (Context, String) -> EssentialsHost = { context, packageName -> EssentialsHost.detect(context, packageName) },
        stillAuthorized: () -> Boolean = { true },
    ) = session.attach(context, handle, info, identify, stillAuthorized)

    internal fun refreshHost(context: Context) = session.refreshHost(context)
    fun updateHostInfo(info: HostInfo) = session.updateHostInfo(info)
    fun detach() = session.detach()
    fun revokeHost(context: Context, packageName: String) = session.revokeHost(context, packageName)
    fun briefPageShown(surfaceKey: String) = session.briefPageShown(surfaceKey)
    fun briefPageHidden(surfaceKey: String) = session.briefPageHidden(surfaceKey)
    fun keepAlive(surfaceKey: String) = session.keepAlive(surfaceKey)
    fun setTextInput(surfaceKey: String, active: Boolean) = session.setTextInput(surfaceKey, active)
    fun resize(surfaceKey: String, heightPixels: Int) = session.resize(surfaceKey, heightPixels)
    fun snapshot(surfaceKey: String, bitmap: Bitmap) = session.snapshot(surfaceKey, bitmap)

    fun handle(context: Context, input: IslandConfiguration) {
        val command = IslandCommand.parse(context, input)
        val target = command.target
        val key = command.key
        applicationContext = context.applicationContext
        allowOpen = IslandStore.allowOpen(context)
        note("→ ${command.action.wire.ifEmpty { "set" }} $target/$key")
        when (command.action) {
            Action.CLEAR -> {
                val kinds = command.clearTargets
                if ("brief" in kinds) session.closeActiveBrief()
                IslandStore.save(context, kinds.associateWith { emptyList() })
                republish(context)
            }
            Action.REMOVE -> {
                if (target == "brief") session.closeSurface(target, command.surfaceKey)
                IslandStore.save(context, target, IslandStore.load(context, target).filterNot { it["key"] == key })
                republish(context)
            }
            Action.EXPAND -> if (target == "item") session.expand(key)
            Action.COLLAPSE, Action.DISMISS ->
                session.closeSurface(target, command.surfaceKey, command.action == Action.DISMISS)
            Action.OPEN_APP -> if (allowOpen) session.openSurface(command.surfaceKey)
                else note(context.getString(R.string.open_app_blocked))
            Action.KEEP_ALIVE -> keepAlive(command.surfaceKey)
            Action.PEEK -> if (target == "item") peek(key, command.input)
            Action.REPUBLISH -> republish(context)
            Action.BATCH -> {
                val updates = IslandEntries.batch(context, command.input, System.currentTimeMillis()) { IslandStore.load(context, it) }
                IslandStore.save(context, updates)
                republish(context)
            }
            Action.SET -> {
                IslandEntries.validateKey(context, target, key)
                upsert(context, target, key, command.input)
            }
        }
    }

    private fun peek(key: String, raw: IslandConfiguration, isCurrent: () -> Boolean = { true }) {
        val duration = raw.stringValue("peek_ms").trim().toLongOrNull() ?: 5000L
        val durationMilliseconds = if (duration == 0L) 0L else duration.coerceIn(1000L, 8000L)
        session.afterPublication(isCurrent) { peek(key, durationMilliseconds) }
    }

    private fun upsert(context: Context, kind: String, key: String, raw: IslandConfiguration) {
        val entries = IslandEntries.upsert(IslandStore.load(context, kind), kind, key, raw, System.currentTimeMillis())
        val updated = entries.first()
        IslandStore.save(context, kind, entries)
        republish(context)
        if (kind == "item") {
            val app = context.applicationContext
            val stillCurrent = {
                IslandEntries.isLive(updated, System.currentTimeMillis()) && IslandStore.load(app, kind).any { it === updated }
            }
            if (raw.booleanValue("expand") && updated.hasExpanded()) {
                session.afterPublication(stillCurrent) { expand(key) }
            } else if (raw.booleanValue("peek") && !raw.booleanValue("expand") && !updated.isDisabled("line_visible")) {
                peek(key, raw, stillCurrent)
            }
        }
    }

    fun republish(context: Context) {
        applicationContext = context.applicationContext
        allowOpen = IslandStore.allowOpen(context)
        val now = System.currentTimeMillis()
        val publication = IslandEntries.publication(now) { IslandStore.load(context, it) }
        val live = publication.live
        if (publication.changes.isNotEmpty()) IslandStore.save(context, publication.changes)
        main.removeCallbacks(expiryTask)
        publication.nextExpiry?.let {
            main.postDelayed(expiryTask, (it - now).coerceAtMost(86_400_000))
        }
        version++

        session.publishEntries(live, allowOpen)
        PluginProtocol.refreshStates(context)
        publication.expired.forEach { (kind, configuration) ->
            performGestureActions(context, configuration.surfaceKey(kind), kind, configuration.stringValue("key"), "expire", configuration.stringValue("on_expire"), data = configuration.stringValue("data"))
        }
    }

    fun surfaceConfiguration(surfaceKey: String): Pair<String, IslandConfiguration>? {
        val context = applicationContext ?: return null
        val now = System.currentTimeMillis()
        if (IslandSurfaceKey.isAttachment(surfaceKey)) {
            val key = IslandSurfaceKey.attachmentKey(surfaceKey)
            IslandStore.load(context, "attach").firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) }?.let { return "attach" to it }
        }
        if (IslandSurfaceKey.isBrief(surfaceKey)) {
            val key = IslandSurfaceKey.briefCard(surfaceKey)
            IslandStore.load(context, "brief").firstOrNull { it["key"] == key && it.hasBriefPage() && IslandEntries.isLive(it, now) }?.let { return "brief" to it }
        }
        return IslandStore.load(context, "item").firstOrNull { it["key"] == surfaceKey && it.hasExpanded() && IslandEntries.isLive(it, now) }?.let { "item" to it }
    }

    fun performGestureActions(context: Context, surfaceKey: String, kind: String, key: String, gesture: String, actionList: String,
            identifier: String = "", value: String = "", data: String? = null) {
        val echo = data ?: IslandStore.load(context, kind).firstOrNull { it["key"] == key }?.stringValue("data").orEmpty()
        PluginProtocol.emit(context, kind, key, gesture, identifier, value, echo)
        for (token in Gestures.tokens(actionList, allowOpen)) {
            when {
                token == "callback" -> TaskerEvents.send(context, kind, key, gesture, identifier, value, echo)
                token == "open_app" -> session.openSurface(surfaceKey)
                token == "collapse" || token == "dismiss" -> session.closeSurface(kind, surfaceKey, token == "dismiss")
                token == "expand" && kind == "item" -> session.expand(key)
                token.startsWith("expand:") -> session.expand(token.substringAfter(":"))
                token == "remove" -> {
                    if (kind == "item") session.closeSurface(kind, surfaceKey)
                    handle(context, mapOf("action" to "remove", "kind" to kind, "key" to key))
                }
                token == "peek" && kind == "item" -> peek(key, emptyMap())
                token == "keep_alive" -> keepAlive(surfaceKey)
                token == "clear" -> handle(context, mapOf("action" to "clear"))
                token == "default" && kind == "item" && gesture == "expanded_tap" -> session.closeSurface(kind, surfaceKey)
            }
        }
    }

    fun dispatch(context: Context, wire: String, key: String) {
        val gesture = Gesture.fromWire(wire) ?: return
        main.post {
            if (!connected) return@post
            val now = System.currentTimeMillis()
            val configuration = IslandStore.load(context, "item").firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) }
                ?: return@post
            val actions = configuration[gesture.field] ?: if (gesture == Gesture.DISMISS) "" else Gestures.default(gesture, configuration.hasExpanded())
            performGestureActions(context, key, "item", key, wire, actions, data = configuration.stringValue("data"))
        }
    }

    fun optionChanged(context: Context, key: String, checked: Boolean) {
        main.post {
            if (!connected) return@post
            val options = IslandStore.load(context, "option")
            val now = System.currentTimeMillis()
            val option = options.firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) } ?: return@post
            val value = checked.toString()
            val updated = options.map { if (it === option) it + ("checked" to value) else it }
            IslandStore.save(context, "option", updated)
            performGestureActions(context, key, "option", key, "option", "callback", key, value, option.stringValue("data"))
            republish(context)
        }
    }

}
