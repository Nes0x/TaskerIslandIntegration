package pl.nes0x.taskerislandintergration

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SendReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "pl.nes0x.taskerislandintergration.SEND") return
        val extras = runCatching { intent.extras }.getOrNull() ?: return
        val keys = runCatching { extras.keySet().toList() }.getOrNull() ?: return
        if (keys.size > 64) return

        val inputFields = LinkedHashMap<String, String>()
        var size = 0L
        for (key in keys) {
            val value = runCatching { extras.get(key) }.getOrNull() ?: continue
            val text = when (value) {
                is String, is Number, is Boolean -> value.toString()
                else -> return
            }
            size += key.length.toLong() + text.length
            if (size > IslandEntries.MAX_REQUEST_CHARS) return
            inputFields[key] = text
        }
        // Opcjonalnie cała konfiguracja jako JSON w extra "json" (nadpisuje pojedyncze extras)
        inputFields["json"]?.let { jsonText ->
            val configuration = runCatching { parseConfiguration(jsonText) }.getOrElse {
                IslandBridge.note(localizedText("Odrzucono SEND: nieprawidłowy JSON.", "SEND rejected: invalid JSON."))
                return
            }
            inputFields.putAll(configuration)
        }
        val presentedToken = runCatching { extras.get("token") as? String }.getOrNull() ?: inputFields["token"]
        if (!IslandStore.isAuthorized(context, presentedToken)) return
        inputFields.remove("token")
        inputFields.remove("json")
        runCatching { IslandBridge.handle(context, inputFields) }
            .onFailure { IslandBridge.note(localizedText("Odrzucono SEND: ${it.message}", "SEND rejected: ${it.message}")) }
    }
}
