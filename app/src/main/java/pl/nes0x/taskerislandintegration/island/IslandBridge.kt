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
import pl.nes0x.islandkit.cards.configuration.CardEvent
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.events.IslandEventFilter
import pl.nes0x.islandkit.cards.configuration.validation.actionLabelResource
import pl.nes0x.islandkit.cards.configuration.validation.modeLabelResource
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.CardEventData
import pl.nes0x.islandkit.cards.configuration.CardKinds
import pl.nes0x.islandkit.cards.configuration.CardActionKind
import pl.nes0x.islandkit.cards.configuration.EntryLifetime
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
    private const val LOG_LIMIT = 40
    private val main = Handler(Looper.getMainLooper())
    private var applicationContext: Context? = null
    private val expiryTask = Runnable { applicationContext?.let(::refreshExpiry) }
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
        while (log.size > LOG_LIMIT) log.removeAt(log.lastIndex)
    }

    internal fun attach(
        context: Context, handle: IslandHostHandle, info: HostInfo,
        identify: (Context, String) -> EssentialsHost = { context, packageName -> EssentialsHost.detect(context, packageName) },
        stillAuthorized: () -> Boolean = { true },
    ) = session.attach(context, handle, info, identify, stillAuthorized)

    internal fun refreshHost(context: Context) {
        session.refreshHost(context)
        refreshExpiry(context)
    }

    /** Process overdue actions before a same-key replacement. Re-arming a future deadline
     * must not publish the feed, replay a popup or wake Tasker. */
    internal fun refreshExpiry(context: Context) {
        applicationContext = context.applicationContext
        val deadline = EntryLifetime.earliest { IslandStore.load(context, it) }
        if (deadline != null && deadline <= System.currentTimeMillis()) republish(context)
        else scheduleExpiry(deadline)
    }

    private fun scheduleExpiry(deadline: Long?) {
        main.removeCallbacks(expiryTask)
        if (deadline != null) main.postDelayed(expiryTask, EntryLifetime.delayUntil(deadline, System.currentTimeMillis()))
    }
    fun updateHostInfo(info: HostInfo) = session.updateHostInfo(info)
    fun detach() = session.detach()
    internal fun detach(owner: IslandHostHandle) = session.detach(owner)
    internal fun updateHostInfo(owner: IslandHostHandle, info: HostInfo) = session.updateHostInfo(info, owner)
    internal fun keepAlive(owner: IslandHostHandle, surfaceKey: String) =
        session.postForHost(owner) { session.keepAlive(surfaceKey) }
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
        if (command.action != CardCommand.REPUBLISH) {
            val now = System.currentTimeMillis()
            if (IslandEntries.kinds.any { kind -> IslandStore.load(context, kind).any { !IslandEntries.isLive(it, now) } }) {
                republish(context)
            }
        }
        val result = commands.execute(context, command, allowOpen)
        val action = actionLabelResource(command.action.wire)?.let(context::getString)
            ?: context.getString(R.string.log_save_element)
        val type = modeLabelResource(target)?.let(context::getString)
        val reference = if (command.action == CardCommand.SET || command.action.acceptsKey) key else null
        note(listOfNotNull(action, type.takeIf { reference != null }, reference, result.message(context)).joinToString(" · "))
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
        scheduleExpiry(publication.nextExpiry)
        version++

        val audioSkipped = connected && CardKind.ATTACH.wire in affected && live.getValue(CardKind.ATTACH.wire).isNotEmpty() &&
            previewHostInfo?.supportsAttachments != true
        val extensionsSkipped = connected && CardKind.ITEM.wire in affected &&
            live.getValue(CardKind.ITEM.wire).any { (key == null || it["key"] == key) && it.keys.any(extendedFields::contains) }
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
            IslandStore.load(context, CardKind.BRIEF.wire).firstOrNull {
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
            IslandStore.load(context, CardKind.ATTACH.wire).firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) }?.let { return CardKind.ATTACH.wire to it }
        }
        if (IslandSurfaceKey.isBrief(surfaceKey)) {
            val key = IslandSurfaceKey.briefCard(surfaceKey)
            IslandStore.load(context, CardKind.BRIEF.wire).firstOrNull { it["key"] == key && it.hasBriefPage() && IslandEntries.isLive(it, now) }?.let { return CardKind.BRIEF.wire to it }
        }
        return IslandStore.load(context, CardKind.ITEM.wire).firstOrNull { it["key"] == surfaceKey && it.hasExpanded() && IslandEntries.isLive(it, now) }?.let { CardKind.ITEM.wire to it }
    }

    fun performGestureActions(context: Context, surfaceKey: String, kind: String, key: String, gesture: String, actionList: String,
            identifier: String = "", value: String = "", data: String? = null) {
        val echo = data ?: IslandStore.load(context, kind).firstOrNull { it["key"] == key }?.stringValue("data").orEmpty()
        val event = CardEventData(kind, key, gesture, identifier, value, echo)
        events.gesture(context, event)
        for (token in Gestures.tokens(actionList, allowOpen)) {
            val action = if (token.startsWith(CardActionKind.EXPAND_TARGET.token)) {
                CardActionKind.EXPAND_TARGET
            } else CardActionKind.fromToken(token)
            when (action) {
                CardActionKind.CALLBACK -> {
                    val eventName = IslandEventFilter.fromGesture(gesture)?.let { context.getString(it.label) } ?: gesture
                    val element = modeLabelResource(kind)?.let(context::getString) ?: kind
                    note(listOf(eventName, element, key, identifier, value).filter(String::isNotBlank).joinToString(" · "))
                    events.callback(context, event)
                }
                CardActionKind.OPEN_APP -> session.openSurface(surfaceKey)
                CardActionKind.COLLAPSE -> session.closeSurface(kind, surfaceKey, token == CardCommand.DISMISS.wire)
                CardActionKind.EXPAND -> if (kind == CardKind.ITEM.wire) session.expand(key)
                CardActionKind.EXPAND_TARGET -> session.expand(token.substringAfter(":"))
                CardActionKind.REMOVE -> {
                    if (kind == CardKind.ITEM.wire) session.closeSurface(kind, surfaceKey)
                    handle(context, mapOf(CardCommand.FIELD to CardCommand.REMOVE.wire, "kind" to kind, "key" to key))
                }
                CardActionKind.PEEK -> if (kind == CardKind.ITEM.wire) commands.peekFromGesture(context, key)
                CardActionKind.KEEP_ALIVE -> keepAlive(surfaceKey)
                CardActionKind.CLEAR -> handle(context, mapOf(CardCommand.FIELD to CardCommand.CLEAR.wire))
                CardActionKind.DEFAULT -> if (kind == CardKind.ITEM.wire && gesture == Gesture.EXPANDED_TAP.wire) {
                    session.closeSurface(kind, surfaceKey)
                }
                CardActionKind.IGNORE, null -> Unit
            }
        }
    }

    fun dispatch(context: Context, wire: String, key: String) = dispatch(session.handle, context, wire, key)

    internal fun dispatch(owner: IslandHostHandle?, context: Context, wire: String, key: String) {
        val gesture = Gesture.fromWire(wire) ?: return
        if (gesture == Gesture.DISMISS || gesture == Gesture.TIMEOUT) return
        session.postForHost(owner) {
            val now = System.currentTimeMillis()
            val kind = if (gesture == Gesture.CARD_TAP) CardKind.BRIEF.wire else CardKind.ITEM.wire
            val configuration = IslandStore.load(context, kind).firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) }
                ?: return@postForHost
            val actions = configuration[gesture.field]
                ?: if (gesture == Gesture.CARD_TAP) "" else Gestures.default(gesture, configuration.hasExpanded())
            val surfaceKey = if (kind == CardKind.BRIEF.wire) configuration.surfaceKey("card") else key
            performGestureActions(context, surfaceKey, kind, key, wire, actions, data = configuration.stringValue("data"))
        }
    }

    fun optionChanged(context: Context, key: String, checked: Boolean) = optionChanged(session.handle, context, key, checked)

    internal fun optionChanged(owner: IslandHostHandle?, context: Context, key: String, checked: Boolean) {
        session.postForHost(owner) {
            val options = IslandStore.load(context, CardKinds.OPTION)
            val now = System.currentTimeMillis()
            val option = options.firstOrNull { it["key"] == key && IslandEntries.isLive(it, now) } ?: return@postForHost
            if (option.booleanValue("checked") == checked) return@postForHost
            val value = checked.toString()
            val updated = options.map { if (it === option) it + ("checked" to value) else it }
            IslandStore.save(context, CardKinds.OPTION, updated)
            performGestureActions(context, key, CardKinds.OPTION, key, CardEvent.OPTION.wire, CardActionKind.CALLBACK.token, key, value, option.stringValue("data"))
            republish(context)
        }
    }

}
