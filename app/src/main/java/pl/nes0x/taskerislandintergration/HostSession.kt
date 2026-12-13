package pl.nes0x.taskerislandintergration

import android.content.Context
import android.graphics.Bitmap
import android.os.DeadObjectException
import android.os.Handler
import android.os.RemoteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.sameerasw.island.sdk.HostGrantStore
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandPayload
import kotlin.math.sqrt

/** Owns the current Binder connection and all requests tied to its lifetime. */
internal class HostSession(
    private val main: Handler,
    private val context: () -> Context?,
    private val republish: (Context) -> Unit,
    private val note: (String) -> Unit,
    private val lastMessage: () -> String?,
) {
    private var host: IslandHostHandle? = null
    private var activeBriefPage: String? = null
    var connected by mutableStateOf(false)
        private set
    var previewHostInfo by mutableStateOf<HostInfo?>(null)
        private set

    internal var essentials by mutableStateOf(EssentialsHost(Publisher.ABSENT, "", 0))
        private set

    internal fun refreshHost(ctx: Context) {
        essentials = EssentialsHost.detect(ctx, previewHostInfo?.hostPackage ?: ESSENTIALS)
    }

    fun attach(
        ctx: Context, handle: IslandHostHandle, info: HostInfo,
        identify: (Context, String) -> EssentialsHost,
        stillAuthorized: () -> Boolean,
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
            context()?.let(::refreshHost)
            if (attachmentsChanged || previous != essentials) context()?.let(republish)
        }
    }

    fun detach() {
        main.post(::clearConnection)
    }

    private fun clearConnection() {
        host = null
        previewHostInfo = null
        context()?.let(::refreshHost)
        activeBriefPage = null
        HostLaunchActivity.cancelOpen()
        if (connected) note(tr("Host rozłączony", "Host disconnected"))
        connected = false
        context()?.let { PluginProtocol.refreshStates(it, hostChanged = true) }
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
            if (lastMessage() != message) note(message)
        }
    }

    fun briefPageShown(surfaceKey: String) { activeBriefPage = surfaceKey }

    fun briefPageHidden(surfaceKey: String) {
        if (activeBriefPage == surfaceKey) activeBriefPage = null
    }

    fun closeSurface(kind: String, surfaceKey: String, dismiss: Boolean = false) {
        sendToHost {
            when (kind) {
                // OPEN_APP also closes built-in Brief. HostLaunchActivity consumes this
                // without showing the app unless openSurface explicitly enabled a launch.
                "brief" -> if (activeBriefPage == surfaceKey) openApp(surfaceKey)
                "item" -> if (dismiss) dismiss(surfaceKey) else collapse(surfaceKey)
            }
        }
    }

    fun openSurface(surfaceKey: String) {
        sendToHost {
            HostLaunchActivity.allowNextOpen()
            openApp(surfaceKey)
        }
    }

    fun closeActiveBrief() {
        activeBriefPage?.let { closeSurface("brief", it) }
    }

    fun expand(key: String) = sendToHost { expand(key) }

    fun afterPublication(isCurrent: () -> Boolean, request: IslandHostHandle.() -> Unit) {
        val handle = host ?: return
        main.postDelayed({
            if (host === handle && isCurrent()) sendToHost(request)
        }, 300)
    }

    fun publishEntries(live: Map<String, List<Spec>>, allowOpen: Boolean) {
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
