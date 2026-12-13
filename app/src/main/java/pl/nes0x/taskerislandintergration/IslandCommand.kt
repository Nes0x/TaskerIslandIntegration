package pl.nes0x.taskerislandintergration

/** Boundary between Tasker's string extras and the operations executed by IslandBridge. */
internal class IslandCommand private constructor(val input: Spec) {
    enum class Action(val wire: String) {
        SET(""), CLEAR("clear"), REMOVE("remove"), EXPAND("expand"), COLLAPSE("collapse"),
        DISMISS("dismiss"), OPEN_APP("open_app"), KEEP_ALIVE("keep_alive"), PEEK("peek"),
        REPUBLISH("republish"), BATCH("batch"),
    }

    val target = IslandEntries.targetKind(input)
    val key = IslandEntries.targetKey(input)
    val action = actions[input.s("action")] ?: error(
        tr("Nieznana akcja: ${input.s("action")}", "Unknown action: ${input.s("action")}"),
    )
    val surfaceKey get() = surfaceKeyFor(target, key)

    // A missing kind means all kinds only for clear. Other commands default to item.
    val clearTargets: Set<String>
        get() = if (input.s("kind").isBlank()) IslandEntries.kinds else setOf(target)

    companion object {
        private val actions = Action.entries.associateBy { it.wire }
        fun parse(input: Spec) = IslandCommand(IslandEntries.validateInput(input))
    }
}
