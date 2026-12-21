package pl.nes0x.taskerislandintegration.configuration

/**
 * Gesty zgłaszane przez hosta (Essentials). `field` to pole w specyfikacji elementu, a `wire`
 * to nazwa gestu w actionId ("<wire>:<key>") i w zdarzeniu dla Taskera (%gesture).
 */
enum class Gesture(val field: String, val wire: String) {
    TAP("tap", "tap"),
    CARD_TAP("card_tap", "card_tap"),
    LONG_PRESS("long_press", "long"),
    EXPANDED_TAP("expanded_tap", "expanded_tap"),
    OPEN("on_open", "open"),
    DISMISS("on_dismiss", "dismiss"),
    TIMEOUT("on_timeout", "timeout");

    companion object {
        fun fromWire(wireName: String): Gesture? = entries.firstOrNull { it.wire == wireName }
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

    /** Domyślne akcje: wszystko do Taskera; wyjątek: tap w elemencie z widokiem rozwiniętym zostaje po stronie hosta. */
    fun default(gesture: Gesture, expandable: Boolean): String =
        if (gesture == Gesture.TAP && expandable) "default" else "callback"

}
