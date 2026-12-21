package pl.nes0x.taskerislandintegration.island

import android.content.Context
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.hasExpanded
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.targetKey
import pl.nes0x.taskerislandintegration.configuration.validation.targetKind
import pl.nes0x.taskerislandintegration.configuration.validation.validateInput
import pl.nes0x.taskerislandintegration.host.surfaceKeyFor

/** Boundary between Tasker's string extras and the operations executed by IslandBridge. */
internal class IslandCommand private constructor(context: Context, val input: IslandConfiguration) {
    enum class Action(val wire: String) {
        SET(""), CLEAR("clear"), REMOVE("remove"), EXPAND("expand"), COLLAPSE("collapse"),
        DISMISS("dismiss"), OPEN_APP("open_app"), KEEP_ALIVE("keep_alive"), PEEK("peek"),
        REPUBLISH("republish"), BATCH("batch"),
    }

    val target = targetKind(context, input)
    val key = targetKey(input)
    val action = actions[input.stringValue("action")] ?: error(
        context.getString(R.string.inline_unknown_action_1_s_d764d85a, input.stringValue("action")),
    )
    val surfaceKey get() = surfaceKeyFor(target, key)

    // A missing kind means all kinds only for clear. Other commands default to item.
    val clearTargets: Set<String>
        get() = if (input.stringValue("kind").isBlank()) IslandEntries.kinds else setOf(target)

    companion object {
        private val actions = Action.entries.associateBy { it.wire }
        fun parse(context: Context, input: IslandConfiguration) =
            IslandCommand(context, validateInput(context, input))
    }
}

/** Local prerequisites only. Essentials does not confirm whether it rendered the result. */
internal fun IslandCommand.displayRequestIssue(item: IslandConfiguration?): Delivery? = when {
    action !in setOf(IslandCommand.Action.EXPAND, IslandCommand.Action.PEEK) -> null
    target != "item" -> Delivery.WRONG_TYPE
    item == null -> Delivery.MISSING
    action == IslandCommand.Action.EXPAND && !item.hasExpanded() -> Delivery.NO_VIEW
    action == IslandCommand.Action.PEEK && item.isDisabled("line_visible") -> Delivery.NO_LINE
    else -> null
}
