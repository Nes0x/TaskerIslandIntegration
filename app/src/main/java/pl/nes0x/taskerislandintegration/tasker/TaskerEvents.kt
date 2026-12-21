package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import android.content.Intent
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore

internal const val TASKER_PACKAGE = "net.dinglisch.android.taskerm"

object TaskerEvents {
    const val ACTION = "pl.nes0x.taskerislandintegration.TAPPED"

    fun send(context: Context, kind: String, key: String, gesture: String, identifier: String = "", value: String = "", data: String) {
        IslandBridge.note("← $gesture $kind/$key $identifier $value".trim())
        val intent = Intent(ACTION).apply {
            if (!IslandStore.allowUnauthenticatedAccess(context)) setPackage(TASKER_PACKAGE)
            putExtra("kind", kind)
            putExtra("key", key)
            putExtra("gesture", gesture)
            putExtra("id", identifier)
            putExtra("value", value)
            putExtra("data", data)
        }
        context.sendBroadcast(intent)
    }
}
