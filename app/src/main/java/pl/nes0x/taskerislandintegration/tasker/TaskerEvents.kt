package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import android.content.Intent
import pl.nes0x.islandkit.cards.configuration.CardEventData
import pl.nes0x.taskerislandintegration.storage.IslandStore

internal const val TASKER_PACKAGE = "net.dinglisch.android.taskerm"

object TaskerEvents {
    const val ACTION = "pl.nes0x.taskerislandintegration.TAPPED"

    fun send(context: Context, kind: String, key: String, gesture: String, identifier: String = "", value: String = "", data: String) =
        send(context, CardEventData(kind, key, gesture, identifier, value, data))

    fun send(context: Context, event: CardEventData) {
        val intent = Intent(ACTION).apply {
            if (!IslandStore.allowUnauthenticatedAccess(context)) setPackage(TASKER_PACKAGE)
            event.fields().forEach { (name, value) -> putExtra(name, value) }
        }
        context.sendBroadcast(intent)
    }
}
