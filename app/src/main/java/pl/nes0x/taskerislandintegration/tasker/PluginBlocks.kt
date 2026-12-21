package pl.nes0x.taskerislandintegration.tasker

import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration

internal enum class TaskerBlockType { COMMAND, QUERY, EVENT, STATE }

internal enum class TaskerBlock(val type: TaskerBlockType, val operation: String, val label: Int) {
    IslandAction(TaskerBlockType.COMMAND, "unified", R.string.plugin_island_action),
    IslandQuery(TaskerBlockType.QUERY, "unified_query", R.string.plugin_island_query),
    Json(TaskerBlockType.COMMAND, "json", R.string.plugin_json),
    AnyEvent(TaskerBlockType.EVENT, "any", R.string.plugin_anyevent),
    InstalledState(TaskerBlockType.STATE, "installed", R.string.plugin_installedstate),
    ConnectedState(TaskerBlockType.STATE, "connected", R.string.plugin_connectedstate),
    ForkState(TaskerBlockType.STATE, "isfork", R.string.plugin_forkstate),
    ActiveState(TaskerBlockType.STATE, "active", R.string.plugin_activestate),
    ;

    val activity get() = "pl.nes0x.taskerislandintergration.Edit$name"
}

// Names are persisted in query_type. Operations also determine Tasker output variables.
internal enum class IslandQueryType(val operation: String, val label: Int) {
    Installed("installed", R.string.query_installed),
    Connected("connected", R.string.query_connected),
    Version("version", R.string.query_version),
    Fork("isfork", R.string.query_fork),
    Active("active", R.string.query_active),
    Items("items", R.string.query_items),
    ;

    val output get() = if (this == Items) "items()" else operation
    val icon get() = if (this == Fork) "fork" else operation

    companion object {
        const val FIELD = "query_type"
        fun from(configuration: IslandConfiguration) =
            entries.firstOrNull { it.name == configuration[FIELD] }
    }
}

// The existing AnyEvent editor is the unified entry point. Empty means no gesture filter.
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
