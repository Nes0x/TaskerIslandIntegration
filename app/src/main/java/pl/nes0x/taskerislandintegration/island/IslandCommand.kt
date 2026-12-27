package pl.nes0x.taskerislandintegration.island

import android.content.Context
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.hasExpanded
import pl.nes0x.islandkit.cards.configuration.isDisabled
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.targetKey
import pl.nes0x.islandkit.cards.configuration.validation.targetKind
import pl.nes0x.islandkit.cards.configuration.validation.validateInput
import pl.nes0x.taskerislandintegration.host.surfaceKeyFor
import pl.nes0x.taskerislandintegration.host.Delivery

/** Boundary between Tasker's string extras and the operations executed by IslandBridge. */
internal class IslandCommand private constructor(context: Context, val input: IslandConfiguration) {
    val target = targetKind(context, input)
    val key = targetKey(input)
    val action = CardCommand.fromWire(input.stringValue(CardCommand.FIELD)) ?: error(
        context.getString(R.string.inline_unknown_action_1_s_d764d85a, input.stringValue(CardCommand.FIELD)),
    )
    val surfaceKey get() = surfaceKeyFor(target, key)

    // A missing kind means all kinds only for clear. Other commands default to item.
    val clearTargets: Set<String>
        get() = if (input.stringValue("kind").isBlank()) IslandEntries.kinds else setOf(target)

    companion object {
        fun parse(context: Context, input: IslandConfiguration) =
            IslandCommand(context, validateInput(context, input))
    }
}

/** Local prerequisites only. Essentials does not confirm whether it rendered the result. */
internal fun IslandCommand.displayRequestIssue(item: IslandConfiguration?): Delivery? = when {
    action != CardCommand.EXPAND && action != CardCommand.PEEK -> null
    target != CardKind.ITEM.wire -> Delivery.WRONG_TYPE
    item == null -> Delivery.MISSING
    action == CardCommand.EXPAND && !item.hasExpanded() -> Delivery.NO_VIEW
    action == CardCommand.PEEK && item.isDisabled("line_visible") -> Delivery.NO_LINE
    else -> null
}
