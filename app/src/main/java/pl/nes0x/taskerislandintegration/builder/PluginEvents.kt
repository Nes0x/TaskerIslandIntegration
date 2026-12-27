package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.Gestures
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.host.hostAction

/** Plugin events originate in IslandBridge.performGestureActions, even for local actions without TAPPED. */
internal fun BuilderRules.pluginEvents(context: Context, allowOpen: Boolean, extended: Boolean): List<String> = buildList {
    val configuration = payload()
    if (mode == CardCommand.MODE) return@buildList
    if (mode == CardKind.OPTION.wire) add("option · %ti_id · %ti_value")
    if (mode == CardKind.ITEM.wire) {
        for (gesture in Gesture.entries) {
            if (gesture == Gesture.EXPANDED_TAP || gesture == Gesture.CARD_TAP) continue
            if (gesture == Gesture.TAP && configuration.isDisabled("compact_visible")) continue
            if (gesture == Gesture.DISMISS && (!extended || !active("on_dismiss"))) continue
            if (gesture == Gesture.TIMEOUT && (!extended || configuration.stringValue("on_timeout").isBlank())) continue
            val actions = configuration[gesture.field] ?: Gestures.default(gesture, surface)
            val action = Gestures.hostAction(actions, "preview", gesture, allowOpen)
            if (actions.dynamic() || action.target == "${gesture.wire}:preview") add(gesture.wire)
        }
    }
    if (mode == CardKind.BRIEF.wire && configuration.stringValue("card_tap").isNotBlank()) {
        val actions = configuration.stringValue("card_tap")
        val action = Gestures.hostAction(actions, "preview", Gesture.CARD_TAP, allowOpen)
        if (actions.dynamic() || action.target == "${Gesture.CARD_TAP.wire}:preview") add(Gesture.CARD_TAP.wire)
    }
    if (surface) {
        if (mode == CardKind.BRIEF.wire) add(context.getString(KitR.string.inline_tap_when_the_card_page_opens_cb44317a))
        add("shown")
        add("hidden")
        add("expanded_tap")
        if ("exp_input" in configuration) add("input · %ti_value")
        if (hasButtons) add("button · %ti_id · %ti_value")
        if (active("on_page")) add("page · %ti_value")
    }
    if (active("on_expire")) add("expire")
}
