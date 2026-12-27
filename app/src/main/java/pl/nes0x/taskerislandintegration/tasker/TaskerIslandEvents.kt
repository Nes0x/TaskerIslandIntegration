package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import pl.nes0x.islandkit.cards.configuration.CardEventData
import pl.nes0x.taskerislandintegration.events.IslandEvents

internal object TaskerIslandEvents : IslandEvents {
    override fun statesChanged(context: Context, hostChanged: Boolean) =
        PluginProtocol.refreshStates(context, hostChanged)

    override fun gesture(context: Context, event: CardEventData) =
        PluginProtocol.emit(context, event)

    override fun callback(context: Context, event: CardEventData) =
        TaskerEvents.send(context, event)
}