package pl.nes0x.taskerislandintegration

import android.content.Context
import android.content.Intent

internal const val TASKER_PACKAGE = "net.dinglisch.android.taskerm"

object TaskerEvents {
    const val ACTION = "pl.nes0x.taskerislandintegration.TAPPED"
    private const val ORIGINAL_ACTION = "pl.nes0x.taskerislandintergration.TAPPED"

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
        // Saved Tasker profiles match the exact action. Copy the scope and extras for those profiles.
        context.sendBroadcast(Intent(intent).setAction(ORIGINAL_ACTION))
    }
}
