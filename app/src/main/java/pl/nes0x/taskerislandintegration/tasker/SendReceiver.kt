package pl.nes0x.taskerislandintegration.tasker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import pl.nes0x.islandkit.cards.configuration.MAX_REQUEST_CHARS
import pl.nes0x.islandkit.cards.configuration.MAX_REQUEST_FIELDS
import pl.nes0x.islandkit.cards.configuration.configurationMessage
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore

internal const val SEND_ACTION = "pl.nes0x.taskerislandintegration.SEND"

abstract class SendReceiverBase : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SEND_ACTION) return
        val inputFields = try {
            readFields(intent) ?: return
        } catch (_: RuntimeException) {
            // Reject malformed extras as a unit. A missing field could change command scope.
            return
        }
        val explicitToken = inputFields["token"]
        inputFields["json"]?.let { jsonText ->
            try {
                inputFields.putAll(parseConfiguration(context, jsonText))
            } catch (_: Exception) {
                IslandBridge.note(context.getString(R.string.send_invalid_json))
                return
            }
        }
        if (!IslandStore.isAuthorized(context, explicitToken ?: inputFields["token"])) return
        inputFields.remove("token")
        inputFields.remove("json")
        try {
            IslandBridge.handle(context, inputFields)
        } catch (failure: Exception) {
            IslandBridge.note(context.getString(R.string.send_rejected, failure.configurationMessage(context, R.string.invalid_configuration).take(200)))
        }
    }

    // SEND supports String, Number and Boolean extras, so a typed getter cannot replace get().
    @Suppress("DEPRECATION")
    private fun readFields(intent: Intent): MutableMap<String, String>? {
        val extras = intent.extras ?: return null
        if (extras.size() > MAX_REQUEST_FIELDS) return null
        val inputFields = LinkedHashMap<String, String>()
        var size = 0L
        for (key in extras.keySet()) {
            val value = extras.get(key) ?: return null
            val text = when (value) {
                is String, is Number, is Boolean -> value.toString()
                else -> return null
            }
            size += key.length.toLong() + text.length
            if (size > MAX_REQUEST_CHARS) return null
            inputFields[key] = text
        }
        return inputFields
    }
}
