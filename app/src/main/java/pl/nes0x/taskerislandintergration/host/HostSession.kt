package pl.nes0x.taskerislandintergration

import android.content.Context
import android.graphics.Bitmap
import android.os.DeadObjectException
import android.os.Handler
import android.os.RemoteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.graphics.scale
import com.sameerasw.island.sdk.HostGrantStore
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandPayload
import kotlin.math.sqrt

/** Owns the current Binder connection and all requests tied to its lifetime. */
internal class HostSession(
    private val main: Handler,
    private val currentContext: () -> Context?,
    private val republish: (Context) -> Unit,
    private val note: (String) -> Unit,
    private val lastMessage: () -> String?,
) {
    private var host: IslandHostHandle? = null
    private var appContext: Context? = null
    private var activeBriefPage: String? = null
    var connected by mutableStateOf(false)
        private set
    var previewHostInfo by mutableStateOf<HostInfo?>(null)
        private set

    internal var essentials by mutableStateOf(EssentialsHost(Publisher.ABSENT, "", 0))
        private set

    internal fun refreshHost(context: Context) {
        essentials = EssentialsHost.detect(context, previewHostInfo?.hostPackage ?: ESSENTIALS)
    }

    fun attach(
        context: Context, handle: IslandHostHandle, hostInformation: HostInfo,
        identify: (Context, String) -> EssentialsHost,
        stillAuthorized: () -> Boolean,
    ) {
        main.post {
            if (!stillAuthorized()) return@post
            appContext = context.applicationContext
            if (host !== handle) resetRequests()
            host = handle
            previewHostInfo = hostInformation
            essentials = identify(context, hostInformation.hostPackage)
            connected = true
            PluginProtocol.refreshStates(context, hostChanged = true)
            note(context.getString(R.string.host_connected))
            republish(context.applicationContext)
        }
    }

    fun updateHostInfo(hostInformation: HostInfo) {
        main.post {
            if (host == null || previewHostInfo?.hostPackage != hostInformation.hostPackage) return@post
            val attachmentsChanged = previewHostInfo?.supportsAttachments != hostInformation.supportsAttachments
            previewHostInfo = hostInformation
            val previous = essentials
            currentContext()?.let(::refreshHost)
            if (attachmentsChanged || previous != essentials) currentContext()?.let(republish)
        }
    }

    fun detach() {
        main.post(::clearConnection)
    }

    private fun resetRequests() {
        host?.let { main.removeCallbacksAndMessages(it) }
        activeBriefPage = null
        HostLaunchActivity.cancelOpen()
    }

    private fun clearConnection() {
        if (host == null) return
        resetRequests()
        host = null
        previewHostInfo = null
        currentContext()?.let(::refreshHost)
        appContext?.let { note(it.getString(R.string.host_disconnected)) }
        connected = false
        currentContext()?.let { PluginProtocol.refreshStates(it, hostChanged = true) }
    }

    fun revokeHost(context: Context, packageName: String) {
        HostGrantStore(context).revoke(packageName)
        if (previewHostInfo?.hostPackage == packageName) {
            sendToHost { publish(IslandPayload()) }
            clearConnection()
        }
        note(context.getString(R.string.host_access_revoked, packageName))
    }

    private inline fun sendToHost(action: IslandHostHandle.() -> Unit) {
        val handle = host ?: return
        try {
            handle.action()
        } catch (_: DeadObjectException) {
            clearConnection()
        } catch (_: RemoteException) {
            appContext?.getString(R.string.host_update_not_received)?.let { message ->
                if (lastMessage() != message) note(message)
            }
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
            // The activity runs on this same main thread. Arm it only after Binder accepts the request.
            openApp(surfaceKey)
            HostLaunchActivity.allowNextOpen()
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
        }, handle, 300)
    }

    fun publishEntries(live: Map<String, List<IslandConfiguration>>, allowOpen: Boolean) {
        sendToHost {
            val assets = HashMap<String, Bitmap>()
            publish(
                IslandPayload(
                    items = live.getValue("item").map { HostPayloadFactory.item(essentials.compatible(it), assets, allowOpen, essentials.extended) },
                    briefCards = live.getValue("brief").map { HostPayloadFactory.brief(it, assets) },
                    attachments = if (previewHostInfo?.supportsAttachments == true) {
                        live.getValue("attach").map(HostPayloadFactory::attachment)
                    } else emptyList(),
                    options = live.getValue("option").map(HostPayloadFactory::option),
                ),
                assets,
            )
        }
    }

    fun keepAlive(surfaceKey: String) = sendToHost { keepAlive(surfaceKey) }
    fun setTextInput(surfaceKey: String, active: Boolean) = sendToHost { setTextInput(surfaceKey, active) }
    fun resize(surfaceKey: String, heightPixels: Int) = sendToHost { resize(surfaceKey, heightPixels) }
    fun snapshot(surfaceKey: String, bitmap: Bitmap) = sendToHost {
        // Only the transition uses this image. Keep even tall surfaces below the Binder budget.
        val pixels = bitmap.width.toLong() * bitmap.height
        val maxPixels = 128 * 1024
        val image = if (pixels <= maxPixels) bitmap else {
            val scale = sqrt(maxPixels.toDouble() / pixels)
            bitmap.scale(
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        }
        snapshot(surfaceKey, image)
    }
}
