package pl.nes0x.taskerislandintergration

import android.content.Context
import android.graphics.Bitmap
import android.os.DeadObjectException
import android.os.Handler
import android.os.Looper
import android.os.RemoteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sameerasw.island.sdk.HostGrantStore
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandPayload
import com.sameerasw.island.sdk.IslandSurfaceKey
import kotlin.math.sqrt

object IslandBridge {
    private val main = Handler(Looper.getMainLooper())
    private var host: IslandHostHandle? = null
    private var appCtx: Context? = null
    private var activeBriefPage: String? = null
    private val expiryTask = Runnable { appCtx?.let(::republish) }

    internal var essentials by mutableStateOf(EssentialsHost(Publisher.ABSENT, "", 0))
        private set

    internal fun refreshHost(ctx: Context) {
        essentials = EssentialsHost.detect(ctx, previewHostInfo?.hostPackage ?: ESSENTIALS)
    }

    var allowOpen = false; private set
    var connected by mutableStateOf(false); private set
    var version by mutableIntStateOf(0); private set
    val log = mutableStateListOf<String>()
    var previewHostInfo by mutableStateOf<HostInfo?>(null)
        private set

    fun note(message: String) {
        log.add(0, message)
        while (log.size > 40) log.removeAt(log.lastIndex)
    }

    internal fun attach(
        ctx: Context, handle: IslandHostHandle, info: HostInfo,
        identify: (Context, String) -> EssentialsHost = { context, pkg -> EssentialsHost.detect(context, pkg) },
        stillAuthorized: () -> Boolean = { true },
    ) {
        main.post {
            if (!stillAuthorized()) return@post
            host = handle
            previewHostInfo = info
            essentials = identify(ctx, info.hostPackage)
            connected = true
            PluginProtocol.refreshStates(ctx, hostChanged = true)
            note(tr("Host połączony", "Host connected"))
            republish(ctx.applicationContext)
        }
    }

    fun updateHostInfo(info: HostInfo) {
        main.post {
            if (host == null) return@post
            val attachmentsChanged = previewHostInfo?.supportsAttachments != info.supportsAttachments
            previewHostInfo = info
            val previous = essentials
            appCtx?.let(::refreshHost)
            if (attachmentsChanged || previous != essentials) appCtx?.let(::republish)
        }
    }

    fun detach() {
        main.post(::clearConnection)
    }

    private fun clearConnection() {
        host = null
        previewHostInfo = null
        appCtx?.let(::refreshHost)
        activeBriefPage = null
        HostLaunchActivity.cancelOpen()
        if (connected) note(tr("Host rozłączony", "Host disconnected"))
        connected = false
        appCtx?.let { PluginProtocol.refreshStates(it, hostChanged = true) }
    }

    fun revokeHost(ctx: Context, packageName: String) {
        HostGrantStore(ctx).revoke(packageName)
        if (previewHostInfo?.hostPackage == packageName) {
            sendToHost { publish(IslandPayload()) }
            clearConnection()
        }
        note(tr("Cofnięto dostęp: $packageName", "Access revoked: $packageName"))
    }

    private inline fun sendToHost(action: IslandHostHandle.() -> Unit) {
        val handle = host ?: return
        try {
            handle.action()
        } catch (_: DeadObjectException) {
            clearConnection()
        } catch (_: RemoteException) {
            val message = tr("Essentials nie odebrało aktualizacji.", "Essentials did not receive the update.")
            if (log.firstOrNull() != message) note(message)
        }
    }

    fun briefPageShown(surfaceKey: String) { activeBriefPage = surfaceKey }

    fun briefPageHidden(surfaceKey: String) {
        if (activeBriefPage == surfaceKey) activeBriefPage = null
    }

    private fun closeSurface(kind: String, surfaceKey: String, dismiss: Boolean = false) {
        sendToHost {
            when (kind) {
                // OPEN_APP also closes built-in Brief. HostLaunchActivity consumes this
                // without showing the app unless openSurface explicitly enabled a launch.
                "brief" -> if (activeBriefPage == surfaceKey) openApp(surfaceKey)
                "item" -> if (dismiss) dismiss(surfaceKey) else collapse(surfaceKey)
            }
        }
    }

    private fun openSurface(surfaceKey: String) {
        sendToHost {
            HostLaunchActivity.allowNextOpen()
            openApp(surfaceKey)
        }
    }

    fun handle(ctx: Context, input: Spec) {
        val raw = IslandEntries.validateInput(input)
        val kind = raw.s("kind").trim().lowercase()
        val target = IslandEntries.targetKind(raw)
        val key = IslandEntries.targetKey(raw)
        val action = raw.s("action").trim().lowercase()
        val surfaceKey = mapOf("key" to key).surfaceKey(target)
        appCtx = ctx.applicationContext
        allowOpen = Store.allowOpen(ctx)
        note("→ ${action.ifEmpty { "set" }} $target/$key")
        when (action) {
            "clear" -> {
                if (kind.isEmpty() || kind == "brief") activeBriefPage?.let { closeSurface("brief", it) }
                Store.save(ctx, (if (kind.isEmpty()) IslandEntries.kinds else listOf(kind)).associateWith { emptyList() })
                republish(ctx)
            }
            "remove" -> {
                if (target == "brief") closeSurface(target, surfaceKey)
                Store.save(ctx, target, Store.load(ctx, target).filterNot { it["key"] == key })
                republish(ctx)
            }
            "expand" -> if (target == "item") sendToHost { expand(key) }
            "collapse", "dismiss" -> closeSurface(target, surfaceKey, action == "dismiss")
            "open_app" -> if (allowOpen) openSurface(surfaceKey) else note(tr("✕ open_app zablokowane", "✕ open_app blocked"))
            "keep_alive" -> keepAlive(surfaceKey)
            "peek" -> if (target == "item") peek(key, raw)
            "republish" -> republish(ctx)
            "batch" -> {
                val updates = IslandEntries.batch(raw, System.currentTimeMillis()) { Store.load(ctx, it) }
                Store.save(ctx, updates)
                republish(ctx)
            }
            "" -> {
                IslandEntries.validateKey(target, key)
                upsert(ctx, target, key, raw)
            }
            else -> error(tr("Nieznana akcja: $action", "Unknown action: $action"))
        }
    }

    private fun peek(key: String, raw: Spec, isCurrent: () -> Boolean = { true }) {
        val duration = raw.s("peek_ms").trim().toLongOrNull() ?: 5000L
        val ms = if (duration == 0L) 0L else duration.coerceIn(1000L, 8000L)
        val handle = host ?: return
        main.postDelayed({ if (host === handle && isCurrent()) sendToHost { peek(key, ms) } }, 300)
    }

    private fun upsert(ctx: Context, kind: String, key: String, raw: Spec) {
        val entries = IslandEntries.upsert(Store.load(ctx, kind), kind, key, raw, System.currentTimeMillis())
        val updated = entries.first()
        Store.save(ctx, kind, entries)
        republish(ctx)
        val handle = host ?: return
        if (kind == "item") {
            val stillCurrent = { Store.load(ctx, kind).any { it === updated && IslandEntries.isLive(it, System.currentTimeMillis()) } }
            if (raw.b("expand") && updated.hasExpanded()) {
                main.postDelayed({
                    if (host === handle && stillCurrent()) sendToHost { expand(key) }
                }, 300)
            } else if (raw.b("peek") && !raw.b("expand")) {
                peek(key, raw, stillCurrent)
            }
        }
    }

    fun republish(ctx: Context) {
        appCtx = ctx.applicationContext
        allowOpen = Store.allowOpen(ctx)
        val now = System.currentTimeMillis()
        val expired = mutableListOf<Pair<String, Spec>>()
        val live = IslandEntries.kinds.associateWith { kind ->
            val (keep, drop) = Store.load(ctx, kind).partition { IslandEntries.isLive(it, now) }
            if (drop.isNotEmpty()) Store.save(ctx, kind, keep)
            expired += drop.map { kind to it }
            keep
        }
        main.removeCallbacks(expiryTask)
        live.values.flatten().map(IslandEntries::expiry).filter { it != Long.MAX_VALUE }.minOrNull()?.let {
            main.postDelayed(expiryTask, (it - now).coerceAtMost(86_400_000))
        }
        version++

        sendToHost {
            val assets = HashMap<String, Bitmap>()
            publish(
                IslandPayload(
                    items = live.getValue("item").map { Payloads.item(essentials.compatible(it), assets, allowOpen, essentials.extended) },
                    briefCards = live.getValue("brief").map { Payloads.brief(it, assets) },
                    attachments = if (previewHostInfo?.supportsAttachments == true) {
                        live.getValue("attach").map(Payloads::attachment)
                    } else emptyList(),
                    options = live.getValue("option").map(Payloads::option),
                ),
                assets,
            )
        }
        PluginProtocol.refreshStates(ctx)
        expired.forEach { (kind, spec) ->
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
                token == "open_app" -> openSurface(surfaceKey)
                token == "collapse" || token == "dismiss" -> closeSurface(kind, surfaceKey, token == "dismiss")
                token == "expand" && kind == "item" -> sendToHost { expand(key) }
                token.startsWith("expand:") -> sendToHost { expand(token.substringAfter(":")) }
                token == "remove" -> {
                    if (kind == "item") closeSurface(kind, surfaceKey)
                    handle(ctx, mapOf("action" to "remove", "kind" to kind, "key" to key))
                }
                token == "peek" && kind == "item" -> peek(key, emptyMap())
                token == "keep_alive" -> keepAlive(surfaceKey)
                token == "clear" -> handle(ctx, mapOf("action" to "clear"))
                token == "default" && kind == "item" && gesture == "expanded_tap" -> closeSurface(kind, surfaceKey)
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

    fun keepAlive(surfaceKey: String) = sendToHost { keepAlive(surfaceKey) }
    fun setTextInput(surfaceKey: String, active: Boolean) = sendToHost { setTextInput(surfaceKey, active) }
    fun resize(surfaceKey: String, px: Int) = sendToHost { resize(surfaceKey, px) }
    fun snapshot(surfaceKey: String, bitmap: Bitmap) = sendToHost {
        // Only the transition uses this image. Keep even tall surfaces below the Binder budget.
        val pixels = bitmap.width.toLong() * bitmap.height
        val maxPixels = 128 * 1024
        val image = if (pixels <= maxPixels) bitmap else {
            val scale = sqrt(maxPixels.toDouble() / pixels)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        }
        snapshot(surfaceKey, image)
    }
}
