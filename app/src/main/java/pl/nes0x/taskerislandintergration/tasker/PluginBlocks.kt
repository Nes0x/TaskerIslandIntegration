package pl.nes0x.taskerislandintergration

internal enum class TaskerBlockType { CREATE, COMMAND, QUERY, EVENT, STATE }

internal enum class TaskerBlock(val type: TaskerBlockType, val operation: String, val label: Int) {
    IslandAction(TaskerBlockType.COMMAND, "unified", R.string.plugin_island_action),
    IslandQuery(TaskerBlockType.QUERY, "unified_query", R.string.plugin_island_query),
    Pill(TaskerBlockType.CREATE, "item", R.string.plugin_pill),
    Brief(TaskerBlockType.CREATE, "brief", R.string.plugin_brief),
    Attachment(TaskerBlockType.CREATE, "attach", R.string.plugin_attachment),
    Option(TaskerBlockType.CREATE, "option", R.string.plugin_option),
    Expand(TaskerBlockType.COMMAND, "expand", R.string.plugin_expand),
    Collapse(TaskerBlockType.COMMAND, "collapse", R.string.plugin_collapse),
    Peek(TaskerBlockType.COMMAND, "peek", R.string.plugin_peek),
    Remove(TaskerBlockType.COMMAND, "remove", R.string.plugin_remove),
    Clear(TaskerBlockType.COMMAND, "clear", R.string.plugin_clear),
    Batch(TaskerBlockType.COMMAND, "batch", R.string.plugin_batch),
    Json(TaskerBlockType.COMMAND, "json", R.string.plugin_json),
    Installed(TaskerBlockType.QUERY, "installed", R.string.plugin_installed),
    Connected(TaskerBlockType.QUERY, "connected", R.string.plugin_connected),
    Version(TaskerBlockType.QUERY, "version", R.string.plugin_version),
    Fork(TaskerBlockType.QUERY, "isfork", R.string.plugin_fork),
    Active(TaskerBlockType.QUERY, "active", R.string.plugin_active),
    Items(TaskerBlockType.QUERY, "items", R.string.plugin_items),
    Tap(TaskerBlockType.EVENT, "tap", R.string.plugin_tap),
    LongPress(TaskerBlockType.EVENT, "long", R.string.plugin_longpress),
    Button(TaskerBlockType.EVENT, "button", R.string.plugin_button),
    Input(TaskerBlockType.EVENT, "input", R.string.plugin_input),
    Shown(TaskerBlockType.EVENT, "shown", R.string.plugin_shown),
    Hidden(TaskerBlockType.EVENT, "hidden", R.string.plugin_hidden),
    Dismiss(TaskerBlockType.EVENT, "dismiss", R.string.plugin_dismiss),
    Expire(TaskerBlockType.EVENT, "expire", R.string.plugin_expire),
    Page(TaskerBlockType.EVENT, "page", R.string.plugin_page),
    Switch(TaskerBlockType.EVENT, "option", R.string.plugin_switch),
    Timeout(TaskerBlockType.EVENT, "timeout", R.string.plugin_timeout),
    AnyEvent(TaskerBlockType.EVENT, "any", R.string.plugin_anyevent),
    InstalledState(TaskerBlockType.STATE, "installed", R.string.plugin_installedstate),
    ConnectedState(TaskerBlockType.STATE, "connected", R.string.plugin_connectedstate),
    ForkState(TaskerBlockType.STATE, "isfork", R.string.plugin_forkstate),
    ActiveState(TaskerBlockType.STATE, "active", R.string.plugin_activestate),
    ;

    val legacyAction get() = type == TaskerBlockType.CREATE ||
        (type == TaskerBlockType.COMMAND && this !in setOf(IslandAction, Json)) ||
        (type == TaskerBlockType.QUERY && this != IslandQuery)

    val activity get() = "${PluginEditor::class.java.name.substringBeforeLast('.')}.Edit$name"
}

// Store the selected query independently of the visible, localized label.
internal enum class IslandQueryType(val block: TaskerBlock, val label: Int) {
    Installed(TaskerBlock.Installed, R.string.query_installed),
    Connected(TaskerBlock.Connected, R.string.query_connected),
    Version(TaskerBlock.Version, R.string.query_version),
    Fork(TaskerBlock.Fork, R.string.query_fork),
    Active(TaskerBlock.Active, R.string.query_active),
    Items(TaskerBlock.Items, R.string.query_items),
    ;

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

class EditIslandAction : PluginEditor(TaskerBlock.IslandAction)
class EditIslandQuery : PluginEditor(TaskerBlock.IslandQuery)
class EditPill : PluginEditor(TaskerBlock.Pill)
class EditBrief : PluginEditor(TaskerBlock.Brief)
class EditAttachment : PluginEditor(TaskerBlock.Attachment)
class EditOption : PluginEditor(TaskerBlock.Option)
class EditExpand : PluginEditor(TaskerBlock.Expand)
class EditCollapse : PluginEditor(TaskerBlock.Collapse)
class EditPeek : PluginEditor(TaskerBlock.Peek)
class EditRemove : PluginEditor(TaskerBlock.Remove)
class EditClear : PluginEditor(TaskerBlock.Clear)
class EditBatch : PluginEditor(TaskerBlock.Batch)
class EditJson : PluginEditor(TaskerBlock.Json)
class EditInstalled : PluginEditor(TaskerBlock.Installed)
class EditConnected : PluginEditor(TaskerBlock.Connected)
class EditVersion : PluginEditor(TaskerBlock.Version)
class EditFork : PluginEditor(TaskerBlock.Fork)
class EditActive : PluginEditor(TaskerBlock.Active)
class EditItems : PluginEditor(TaskerBlock.Items)
class EditTap : PluginEditor(TaskerBlock.Tap)
class EditLongPress : PluginEditor(TaskerBlock.LongPress)
class EditButton : PluginEditor(TaskerBlock.Button)
class EditInput : PluginEditor(TaskerBlock.Input)
class EditShown : PluginEditor(TaskerBlock.Shown)
class EditHidden : PluginEditor(TaskerBlock.Hidden)
class EditDismiss : PluginEditor(TaskerBlock.Dismiss)
class EditExpire : PluginEditor(TaskerBlock.Expire)
class EditPage : PluginEditor(TaskerBlock.Page)
class EditSwitch : PluginEditor(TaskerBlock.Switch)
class EditTimeout : PluginEditor(TaskerBlock.Timeout)
class EditAnyEvent : PluginEditor(TaskerBlock.AnyEvent)
class EditInstalledState : PluginEditor(TaskerBlock.InstalledState)
class EditConnectedState : PluginEditor(TaskerBlock.ConnectedState)
class EditForkState : PluginEditor(TaskerBlock.ForkState)
class EditActiveState : PluginEditor(TaskerBlock.ActiveState)
