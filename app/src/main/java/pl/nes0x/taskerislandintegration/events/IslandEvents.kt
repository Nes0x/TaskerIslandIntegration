package pl.nes0x.taskerislandintegration.events

import pl.nes0x.islandkit.cards.configuration.CardEventData
import android.content.Context

/** Outbound notifications of the Island bridge. Automation integrations implement this; the bridge knows none of them. */
internal interface IslandEvents {
    /** Entries or the host connection changed, so exposed states must be refreshed. */
    fun statesChanged(context: Context, hostChanged: Boolean = false)

    /** A gesture or option change happened on a published entry. */
    fun gesture(context: Context, event: CardEventData)

    /** A gesture action list contained `callback`. */
    fun callback(context: Context, event: CardEventData)

    object None : IslandEvents {
        override fun statesChanged(context: Context, hostChanged: Boolean) = Unit
        override fun gesture(context: Context, event: CardEventData) = Unit
        override fun callback(context: Context, event: CardEventData) = Unit
    }
}
