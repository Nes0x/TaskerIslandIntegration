package pl.nes0x.taskerislandintergration

import com.sameerasw.island.sdk.IslandAction
import com.sameerasw.island.sdk.IslandActionType

/**
 * Gesty zgłaszane przez hosta (Essentials). `field` to pole w specyfikacji elementu, a `wire`
 * to nazwa gestu w actionId ("<wire>:<key>") i w zdarzeniu dla Taskera (%gesture).
 */
enum class Gesture(val field: String, val wire: String) {
    TAP("tap", "tap"),
    LONG_PRESS("long_press", "long"),
    EXPANDED_TAP("expanded_tap", "expanded_tap"),
    OPEN("on_open", "open"),
    DISMISS("on_dismiss", "dismiss"),
    TIMEOUT("on_timeout", "timeout");

    companion object {
        fun fromWire(wireName: String): Gesture? = values().firstOrNull { it.wire == wireName }
    }
}

/**
 * JEDNO miejsce, które decyduje, co się dzieje po geście.
 *
 * Zasada: host (Essentials) NIGDY nie dostaje akcji NONE ani OPEN_APP "z własnej inicjatywy".
 * NONE oznacza u hosta "zrób swoje domyślne" (m.in. otwórz aplikację providera), więc
 * wszystko, co ma być "nic", wysyłamy jako CALLBACK "ignore:<key>", który sami połykamy.
 *
 * Tokeny listy akcji (łączone przez "+" lub ","):
 *   callback (tasker)  zdarzenie dla Taskera
 *   ignore (none)      nic; połknij gest
 *   default            jedyny sposób na oddanie gestu hostowi (rozwiń/zwiń po Essentials)
 *   expand, expand:<key>, collapse   (pojedyncze: wykonuje host natywnie, bez limitu)
 *   open_app           otwiera aplikację (tylko gdy jawnie poprosisz ORAZ włączysz bezpiecznik w aplikacji; inaczej = callback)
 *   dismiss, remove, peek, keep_alive, clear   (wykonujemy po stronie providera)
 */
object Gestures {
    /**
     * Rozbija listę na tokeny. Dopóki bezpiecznik "allow_open" jest wyłączony (domyślnie),
     * open_app/open zamieniają się w callback: Tasker dostaje zdarzenie, aplikacja się nie otwiera.
     */
    fun tokens(actionList: String, allowOpen: Boolean): List<String> =
        actionList.split("+", ",").map { it.trim() }.filter { it.isNotEmpty() }.map {
            val name = it.substringBefore(':')
            when (val lower = name.lowercase()) {
                "tasker" -> "callback"
                "none" -> "ignore"
                "open", "open_app" -> if (allowOpen) "open_app" else "callback"
                else -> lower + it.removePrefix(name)
            }
        }.distinct()

    private fun shouldIgnore(actionTokens: List<String>) =
        actionTokens.isEmpty() || actionTokens.all { it.equals("ignore", true) || it.equals("none", true) }

    /** Domyślne akcje: wszystko do Taskera; wyjątek: tap w elemencie z widokiem rozwiniętym zostaje po stronie hosta. */
    fun default(gesture: Gesture, expandable: Boolean): String =
        if (gesture == Gesture.TAP && expandable) "default" else "callback"

    /** Akcja wykonywana przez samego hosta, bez udziału naszego kodu (niezawodna, bez limitów). */
    private fun nativeAction(token: String, key: String): IslandAction? {
        val normalizedToken = token.lowercase()
        return when {
            normalizedToken == "default" -> IslandAction(IslandActionType.NONE)
            normalizedToken == "collapse" -> IslandAction(IslandActionType.COLLAPSE)
            normalizedToken == "expand" -> IslandAction(IslandActionType.EXPAND_ITEM, key)
            normalizedToken.startsWith("expand:") -> IslandAction(IslandActionType.EXPAND_ITEM, token.substringAfter(":"))
            else -> null
        }
    }

    private fun ignoredAction(key: String) = IslandAction(IslandActionType.CALLBACK, "ignore:$key")

    /** Akcja, którą oddajemy hostowi dla pigułki/linii. */
    fun hostAction(actionList: String, key: String, gesture: Gesture, allowOpen: Boolean = false): IslandAction {
        val actionTokens = tokens(actionList, allowOpen)
        if (shouldIgnore(actionTokens)) return ignoredAction(key)
        if (actionTokens.size == 1) nativeAction(actionTokens[0], key)?.let { return it }
        return IslandAction(IslandActionType.CALLBACK, "${gesture.wire}:$key")
    }
}
