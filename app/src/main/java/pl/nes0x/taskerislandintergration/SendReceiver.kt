package pl.nes0x.taskerislandintergration

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SendReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action != "pl.nes0x.taskerislandintergration.SEND") return
        val extras = runCatching { i.extras }.getOrNull() ?: return
        val keys = runCatching { extras.keySet().toList() }.getOrNull() ?: return
        if (keys.size > 64) return

        val m = LinkedHashMap<String, String>()
        var size = 0L
        for (key in keys) {
            val value = runCatching { extras.get(key) }.getOrNull() ?: continue
            val text = when (value) {
                is String, is Number, is Boolean -> value.toString()
                else -> return
            }
            size += key.length.toLong() + text.length
            if (size > IslandEntries.MAX_REQUEST_CHARS) return
            m[key] = text
        }
        // Opcjonalnie cała konfiguracja jako JSON w extra "json" (nadpisuje pojedyncze extras)
        m["json"]?.let { j ->
            val spec = runCatching { jsonToSpec(j) }.getOrElse {
                IslandBridge.note(tr("Odrzucono SEND: nieprawidłowy JSON.", "SEND rejected: invalid JSON."))
                return
            }
            m.putAll(spec)
        }
        val presentedToken = runCatching { extras.get("token") as? String }.getOrNull() ?: m["token"]
        if (!Store.isAuthorized(ctx, presentedToken)) return
        m.remove("token")
        m.remove("json")
        runCatching { IslandBridge.handle(ctx, m) }
            .onFailure { IslandBridge.note(tr("Odrzucono SEND: ${it.message}", "SEND rejected: ${it.message}")) }
    }
}
