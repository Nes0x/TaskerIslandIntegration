package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import pl.nes0x.taskerislandintegration.events.IslandEvents

internal object TaskerIslandEvents : IslandEvents {
    override fun statesChanged(context: Context, hostChanged: Boolean) =
        PluginProtocol.refreshStates(context, hostChanged)

    override fun gesture(context: Context, kind: String, key: String, gesture: String, identifier: String, value: String, data: String) =
        PluginProtocol.emit(context, kind, key, gesture, identifier, value, data)

    override fun callback(context: Context, kind: String, key: String, gesture: String, identifier: String, value: String, data: String) =
        TaskerEvents.send(context, kind, key, gesture, identifier, value, data)
}