package pl.nes0x.taskerislandintegration.events

import pl.nes0x.taskerislandintegration.R

// Persisted event filter values are shared by the Tasker editor and event handling.
internal enum class IslandEventFilter(val gesture: String, val label: Int) {
    Any("", R.string.event_any),
    Tap("tap", R.string.event_tap),
    CardTap("card_tap", R.string.event_card_tap),
    LongPress("long", R.string.event_long),
    BackgroundTap("expanded_tap", R.string.event_background_tap),
    Open("open", R.string.event_open),
    Button("button", R.string.event_button),
    Input("input", R.string.event_input),
    Page("page", R.string.event_page),
    Switch("option", R.string.event_switch),
    Shown("shown", R.string.event_shown),
    Hidden("hidden", R.string.event_hidden),
    Dismiss("dismiss", R.string.event_dismiss),
    Timeout("timeout", R.string.event_timeout),
    Expire("expire", R.string.event_expire),
    ;

    companion object {
        const val FIELD = "event_filter"
        fun fromGesture(gesture: String) = entries.firstOrNull { it.gesture == gesture }
    }
}