package pl.nes0x.taskerislandintergration

import android.content.Context
import android.content.Intent

internal const val TASKER_PACKAGE = "net.dinglisch.android.taskerm"

/**
 * Jedyne wyjście do Taskera. Profil: Event → System → Intent Received, Action `pl.nes0x.taskerislandintergration.TAPPED`.
 * Zmienne: %kind, %key, %gesture, %id, %value, %data (to, co wysłałeś w extra `data`).
 */
object TaskerEvents {
    const val ACTION = "pl.nes0x.taskerislandintergration.TAPPED"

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
