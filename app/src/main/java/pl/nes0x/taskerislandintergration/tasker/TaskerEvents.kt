package pl.nes0x.taskerislandintergration

import android.content.Context
import android.content.Intent

/**
 * Jedyne wyjście do Taskera. Profil: Event → System → Intent Received, Action `pl.nes0x.taskerislandintergration.TAPPED`.
 * Zmienne: %kind, %key, %gesture, %id, %value, %data (to, co wysłałeś w extra `data`).
 */
object TaskerEvents {
    const val ACTION = "pl.nes0x.taskerislandintergration.TAPPED"
    private const val TASKER = "net.dinglisch.android.taskerm"

    fun send(context: Context, kind: String, key: String, gesture: String, identifier: String = "", value: String = "", data: String? = null) {
        val echo = data ?: IslandStore.load(context, kind).firstOrNull { it["key"] == key }?.get("data") ?: ""
        IslandBridge.note("← $gesture $kind/$key $identifier $value".trim())
        val intent = Intent(ACTION).apply {
            if (!IslandStore.allowUnauthenticatedAccess(context)) setPackage(TASKER)
            putExtra("kind", kind)
            putExtra("key", key)
            putExtra("gesture", gesture)
            putExtra("id", identifier)
            putExtra("value", value)
            putExtra("data", echo)
        }
        context.sendBroadcast(intent)
    }
}
