package pl.nes0x.taskerislandintergration

/** Boundary between Tasker's string extras and the operations executed by IslandBridge. */
internal class IslandCommand private constructor(val input: IslandConfiguration) {
    enum class Action(val wire: String) {
        SET(""), CLEAR("clear"), REMOVE("remove"), EXPAND("expand"), COLLAPSE("collapse"),
        DISMISS("dismiss"), OPEN_APP("open_app"), KEEP_ALIVE("keep_alive"), PEEK("peek"),
        REPUBLISH("republish"), BATCH("batch"),
    }

    val target = IslandEntries.targetKind(input)
    val key = IslandEntries.targetKey(input)
    val action = actions[input.stringValue("action")] ?: error(
        localizedText("Nieznana akcja: ${input.stringValue("action")}", "Unknown action: ${input.stringValue("action")}"),
    )
    val surfaceKey get() = surfaceKeyFor(target, key)

    // A missing kind means all kinds only for clear. Other commands default to item.
    val clearTargets: Set<String>
        get() = if (input.stringValue("kind").isBlank()) IslandEntries.kinds else setOf(target)

    companion object {
        private val actions = Action.entries.associateBy { it.wire }
        fun parse(input: IslandConfiguration) = IslandCommand(IslandEntries.validateInput(input))
    }
}
