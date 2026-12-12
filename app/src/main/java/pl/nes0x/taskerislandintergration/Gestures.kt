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
        fun fromWire(w: String): Gesture? = values().firstOrNull { it.wire == w }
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
    fun tokens(list: String, allowOpen: Boolean): List<String> =
        list.split("+", ",").map { it.trim() }.filter { it.isNotEmpty() }.map {
            val name = it.substringBefore(':')
            when (val lower = name.lowercase()) {
                "tasker" -> "callback"
                "none" -> "ignore"
                "open", "open_app" -> if (allowOpen) "open_app" else "callback"
                else -> lower + it.removePrefix(name)
            }
        }.distinct()

    private fun isSwallow(t: List<String>) =
        t.isEmpty() || t.all { it.equals("ignore", true) || it.equals("none", true) }

    /** Domyślne akcje: wszystko do Taskera; wyjątek: tap w elemencie z widokiem rozwiniętym zostaje po stronie hosta. */
    fun default(g: Gesture, expandable: Boolean): String =
        if (g == Gesture.TAP && expandable) "default" else "callback"

    /** Akcja wykonywana przez samego hosta, bez udziału naszego kodu (niezawodna, bez limitów). */
    private fun native(tok: String, key: String): IslandAction? {
        val v = tok.lowercase()
        return when {
            v == "default" -> IslandAction(IslandActionType.NONE)
            v == "collapse" -> IslandAction(IslandActionType.COLLAPSE)
            v == "expand" -> IslandAction(IslandActionType.EXPAND_ITEM, key)
            v.startsWith("expand:") -> IslandAction(IslandActionType.EXPAND_ITEM, tok.substringAfter(":"))
            else -> null
        }
    }

    private fun swallow(key: String) = IslandAction(IslandActionType.CALLBACK, "ignore:$key")

    /** Akcja, którą oddajemy hostowi dla pigułki/linii. */
    fun hostAction(list: String, key: String, g: Gesture, allowOpen: Boolean = false): IslandAction {
        val t = tokens(list, allowOpen)
        if (isSwallow(t)) return swallow(key)
        if (t.size == 1) native(t[0], key)?.let { return it }
        return IslandAction(IslandActionType.CALLBACK, "${g.wire}:$key")
    }
}
