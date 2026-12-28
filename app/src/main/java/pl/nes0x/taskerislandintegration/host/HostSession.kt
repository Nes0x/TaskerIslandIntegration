package pl.nes0x.taskerislandintegration.host

import android.content.Context
import android.graphics.Bitmap
import android.os.DeadObjectException
import android.os.Handler
import android.os.RemoteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.scale
import com.sameerasw.island.sdk.HostGrantStore
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandPayload
import kotlin.math.sqrt
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration

/** Owns the current Binder connection and all requests tied to its lifetime. */
internal class HostSession(
    private val main: Handler,
    private val currentContext: () -> Context?,
    private val republish: (Context) -> Unit,
    private val note: (String) -> Unit,
    private val lastMessage: () -> String?,
    private val statesChanged: (Context, Boolean) -> Unit,
) {
    /** A connection owns the requests and page that belong to this particular Binder lifetime. */
    private class Connection(val handle: IslandHostHandle, val context: Context, initial: HostInfo) {
        var info by mutableStateOf(initial)
        var activeBriefPage: String? = null
        val pending = mutableSetOf<Dispatch>()

        fun close(main: Handler) {
            pending.forEach { it.delivery = Delivery.CANCELLED }
            pending.clear()
            main.removeCallbacksAndMessages(handle)
            OpenActivityRequest.cancel()
        }
    }

    private var connection by mutableStateOf<Connection?>(null)
    val connected get() = connection != null
    val handle get() = connection?.handle
    val previewHostInfo get() = connection?.info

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
            val previous = connection
            if (previous != null && previous.handle === handle) {
                previous.info = hostInformation
            } else {
                previous?.close(main)
                connection = Connection(handle, context.applicationContext, hostInformation)
            }
            essentials = identify(context, hostInformation.hostPackage)
            statesChanged(context, true)
            note(context.getString(R.string.host_connected))
            republish(context.applicationContext)
        }
    }

    /** Binder callbacks may be queued while a different session connects to the same package. */
    fun postForHost(owner: IslandHostHandle?, action: () -> Unit) {
        if (owner == null) return
        main.post { if (connection?.handle === owner) action() }
    }

    fun updateHostInfo(hostInformation: HostInfo, owner: IslandHostHandle? = handle) {
        postForHost(owner) {
            val active = connection ?: return@postForHost
            if (active.info.hostPackage != hostInformation.hostPackage) return@postForHost
            val attachmentsChanged = previewHostInfo?.supportsAttachments != hostInformation.supportsAttachments
            val cardShapesChanged = previewHostInfo?.supportsCardShapes != hostInformation.supportsCardShapes
            active.info = hostInformation
            val previous = essentials
            currentContext()?.let(::refreshHost)
            if (attachmentsChanged || cardShapesChanged || previous != essentials) currentContext()?.let(republish)
        }
    }

    fun detach(owner: IslandHostHandle? = null) {
        if (owner == null) main.post(::clearConnection) else postForHost(owner, ::clearConnection)
    }

    private fun clearConnection() {
        val active = connection ?: return
        active.close(main)
        connection = null
        currentContext()?.let(::refreshHost)
        note(active.context.getString(R.string.host_disconnected))
        currentContext()?.let { statesChanged(it, true) }
    }

    fun revokeHost(context: Context, packageName: String) {
        HostGrantStore(context).revoke(packageName)
        if (previewHostInfo?.hostPackage == packageName) {
            sendToHost { publish(IslandPayload()) }
            clearConnection()
        }
        note(context.getString(R.string.host_access_revoked, packageName))
    }

    private inline fun sendToHost(action: IslandHostHandle.() -> Unit): Delivery {
        val handle = connection?.handle ?: return Delivery.OFFLINE
        return try {
            handle.action()
            Delivery.SENT
        } catch (_: DeadObjectException) {
            clearConnection()
            Delivery.FAILED
        } catch (_: RemoteException) {
            transmissionFailed()
        } catch (_: SecurityException) {
            transmissionFailed()
        }
    }

    private fun transmissionFailed(): Delivery {
        val message = connection?.context?.let { Delivery.FAILED.message(it) } ?: return Delivery.FAILED
        if (lastMessage() != message) note(message)
        return Delivery.FAILED
    }

    fun briefPageShown(surfaceKey: String) { connection?.activeBriefPage = surfaceKey }

    fun briefPageHidden(surfaceKey: String) {
        if (connection?.activeBriefPage == surfaceKey) connection?.activeBriefPage = null
    }

    fun closeSurface(kind: String, surfaceKey: String, dismiss: Boolean = false): Delivery {
        if (!connected) return Delivery.OFFLINE
        return when (kind) {
            // The windowless entry point closes Brief without launching the app UI.
            CardKind.BRIEF.wire -> if (connection?.activeBriefPage == surfaceKey) sendToHost { openApp(surfaceKey) }
                else Delivery.BRIEF_INACTIVE
            CardKind.ITEM.wire -> sendToHost { if (dismiss) dismiss(surfaceKey) else collapse(surfaceKey) }
            else -> Delivery.WRONG_TYPE
        }
    }

    fun openSurface(surfaceKey: String): Delivery {
        return sendToHost {
            // The activity runs on this same main thread. Arm it only after Binder accepts the request.
            openApp(surfaceKey)
            OpenActivityRequest.allowNext()
        }
    }

    fun closeActiveBrief() {
        connection?.activeBriefPage?.let { closeSurface(CardKind.BRIEF.wire, it) }
    }

    fun expand(key: String) = sendToHost { expand(key) }

    fun afterPublication(isCurrent: () -> Boolean, request: IslandHostHandle.() -> Unit): Dispatch {
        val active = connection ?: return Dispatch(Delivery.OFFLINE)
        val dispatch = Dispatch(Delivery.PENDING)
        active.pending.add(dispatch)
        main.postDelayed({
            active.pending.remove(dispatch)
            dispatch.delivery = if (connection === active && isCurrent()) sendToHost(request) else Delivery.CANCELLED
        }, active.handle, PUBLICATION_DELAY_MS)
        return dispatch
    }

    fun publishEntries(live: Map<String, List<IslandConfiguration>>, allowOpen: Boolean): Delivery {
        return sendToHost {
            val assets = HashMap<String, Bitmap>()
            publish(
                IslandPayload(
                    items = live.getValue(CardKind.ITEM.wire).map { HostPayloadFactory.item(it, assets, allowOpen) },
                    briefCards = live.getValue(CardKind.BRIEF.wire).map {
                        HostPayloadFactory.brief(it, assets, previewHostInfo?.supportsCardShapes == true, allowOpen)
                    },
                    attachments = if (previewHostInfo?.supportsAttachments == true) {
                        live.getValue(CardKind.ATTACH.wire).map(HostPayloadFactory::attachment)
                    } else emptyList(),
                    options = live.getValue(CardKind.OPTION.wire).map(HostPayloadFactory::option),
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
        val image = if (pixels <= MAX_SNAPSHOT_PIXELS) bitmap else {
            val scale = sqrt(MAX_SNAPSHOT_PIXELS.toDouble() / pixels)
            bitmap.scale(
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        }
        snapshot(surfaceKey, image)
    }

    private companion object {
        const val PUBLICATION_DELAY_MS = 300L
        const val MAX_SNAPSHOT_PIXELS = 128 * 1024
    }
}
