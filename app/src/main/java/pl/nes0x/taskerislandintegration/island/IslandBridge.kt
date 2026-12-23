package pl.nes0x.taskerislandintegration.island

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandCardShape
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandSurfaceKey
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.Gestures
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.hasBriefPage
import pl.nes0x.islandkit.cards.configuration.hasExpanded
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.taskerislandintegration.events.IslandEvents
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.HostSession
import pl.nes0x.taskerislandintegration.host.Dispatch
import pl.nes0x.taskerislandintegration.host.extendedFields
import pl.nes0x.taskerislandintegration.host.surfaceKey
import pl.nes0x.taskerislandintegration.storage.IslandStore

/** Facade for Tasker, Compose and the provider service. */
object IslandBridge {
    private val main = Handler(Looper.getMainLooper())
    private var applicationContext: Context? = null
    private val expiryTask = Runnable { applicationContext?.let(::republish) }
    val log = mutableStateListOf<String>()
    internal var events: IslandEvents = IslandEvents.None
    private val session = HostSession(
        main = main,
        currentContext = { applicationContext },
        republish = ::republish,
        note = ::note,
        lastMessage = { log.firstOrNull() },
        statesChanged = { context, hostChanged -> events.statesChanged(context, hostChanged) },
    )

    private val commands = CommandExecutor(session, ::publish)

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
    fun keepAlive(surfaceKey: String) { session.keepAlive(surfaceKey) }
    fun setTextInput(surfaceKey: String, active: Boolean) { session.setTextInput(surfaceKey, active) }
    fun resize(surfaceKey: String, heightPixels: Int) { session.resize(surfaceKey, heightPixels) }
    fun snapshot(surfaceKey: String, bitmap: Bitmap) { session.snapshot(surfaceKey, bitmap) }

    fun handle(context: Context, input: IslandConfiguration) {
        submit(context, IslandCommand.parse(context, input))
    }

    internal fun submit(context: Context, command: IslandCommand): CommandResult {
        val target = command.target
        val key = command.key
        applicationContext = context.applicationContext
        allowOpen = IslandStore.allowOpen(context)
        val result = commands.execute(context, command, allowOpen)
        note("${command.action.wire.ifEmpty { "set" }} · $target/$key · ${result.message(context)}")
        return result
    }

    fun republish(context: Context) { publish(context) }

    private fun publish(context: Context, affected: Set<String> = IslandEntries.kinds, key: String? = null): CommandResult {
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

        val audioSkipped = connected && "attach" in affected && live.getValue("attach").isNotEmpty() &&
            previewHostInfo?.supportsAttachments != true
        val extensionsSkipped = connected && "item" in affected && !essentials.extended &&
            live.getValue("item").any { (key == null || it["key"] == key) && it.keys.any(extendedFields::contains) }
        val delivery = session.publishEntries(live, allowOpen)
        events.statesChanged(context)
        publication.expired.forEach { (kind, configuration) ->
            performGestureActions(context, configuration.surfaceKey(kind), kind, configuration.stringValue("key"), "expire", configuration.stringValue("on_expire"), data = configuration.stringValue("data"))
        }
        return CommandResult(Dispatch(delivery), audioSkipped = audioSkipped, extensionsSkipped = extensionsSkipped)
    }

    fun surfaceConfiguration(surfaceKey: String): Pair<String, IslandConfiguration>? {
        val context = applicationContext ?: return null
        val now = System.currentTimeMillis()
        if (IslandSurfaceKey.isCard(surfaceKey)) {
            val key = IslandSurfaceKey.cardKey(surfaceKey)
            val shape = IslandSurfaceKey.cardShape(surfaceKey)
            IslandStore.load(context, "brief").firstOrNull {
                it["key"] == key &&
                    it.booleanValue("draws_content") &&
                    previewHostInfo?.supportsCardShapes == true &&
                    // Essentials can override the published shape or display a lone square as wide.
                    (shape == IslandCardShape.WIDE || shape == IslandCardShape.SQUARE) &&
                    IslandEntries.isLive(it, now)
            }?.let { return "card" to it }
        }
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
        events.gesture(context, kind, key, gesture, identifier, value, echo)
        for (token in Gestures.tokens(actionList, allowOpen)) {
            when {
                token == "callback" -> {
                    note("← $gesture $kind/$key $identifier $value".trim())
                    events.callback(context, kind, key, gesture, identifier, value, echo)
                }
                token == "open_app" -> session.openSurface(surfaceKey)
                token == "collapse" || token == "dismiss" -> session.closeSurface(kind, surfaceKey, token == "dismiss")
                token == "expand" && kind == "item" -> session.expand(key)
                token.startsWith("expand:") -> session.expand(token.substringAfter(":"))
                token == "remove" -> {
                    if (kind == "item") session.closeSurface(kind, surfaceKey)
                    handle(context, mapOf("action" to "remove", "kind" to kind, "key" to key))
                }
                token == "peek" && kind == "item" -> commands.peekFromGesture(context, key)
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
            val kind = if (gesture == Gesture.CARD_TAP) "brief" else "item"
            val configuration = IslandStore.load(context, kind).firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) }
                ?: return@post
            val actions = configuration[gesture.field]
                ?: if (gesture == Gesture.CARD_TAP || gesture == Gesture.DISMISS) "" else Gestures.default(gesture, configuration.hasExpanded())
            val surfaceKey = if (kind == "brief") configuration.surfaceKey("card") else key
            performGestureActions(context, surfaceKey, kind, key, wire, actions, data = configuration.stringValue("data"))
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
