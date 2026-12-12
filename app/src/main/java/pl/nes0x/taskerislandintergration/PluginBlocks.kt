package pl.nes0x.taskerislandintergration

internal enum class BlockType { CREATE, COMMAND, QUERY, EVENT, STATE }

internal enum class Block(val type: BlockType, val operation: String, val label: Int) {
    Pill(BlockType.CREATE, "item", R.string.plugin_pill),
    Brief(BlockType.CREATE, "brief", R.string.plugin_brief),
    Attachment(BlockType.CREATE, "attach", R.string.plugin_attachment),
    Option(BlockType.CREATE, "option", R.string.plugin_option),
    Expand(BlockType.COMMAND, "expand", R.string.plugin_expand),
    Collapse(BlockType.COMMAND, "collapse", R.string.plugin_collapse),
    Peek(BlockType.COMMAND, "peek", R.string.plugin_peek),
    Remove(BlockType.COMMAND, "remove", R.string.plugin_remove),
    Clear(BlockType.COMMAND, "clear", R.string.plugin_clear),
    Batch(BlockType.COMMAND, "batch", R.string.plugin_batch),
    Json(BlockType.COMMAND, "json", R.string.plugin_json),
    Installed(BlockType.QUERY, "installed", R.string.plugin_installed),
    Connected(BlockType.QUERY, "connected", R.string.plugin_connected),
    Version(BlockType.QUERY, "version", R.string.plugin_version),
    Fork(BlockType.QUERY, "isfork", R.string.plugin_fork),
    Active(BlockType.QUERY, "active", R.string.plugin_active),
    Items(BlockType.QUERY, "items", R.string.plugin_items),
    Tap(BlockType.EVENT, "tap", R.string.plugin_tap),
    LongPress(BlockType.EVENT, "long", R.string.plugin_longpress),
    Button(BlockType.EVENT, "button", R.string.plugin_button),
    Input(BlockType.EVENT, "input", R.string.plugin_input),
    Shown(BlockType.EVENT, "shown", R.string.plugin_shown),
    Hidden(BlockType.EVENT, "hidden", R.string.plugin_hidden),
    Dismiss(BlockType.EVENT, "dismiss", R.string.plugin_dismiss),
    Expire(BlockType.EVENT, "expire", R.string.plugin_expire),
    Page(BlockType.EVENT, "page", R.string.plugin_page),
    Switch(BlockType.EVENT, "option", R.string.plugin_switch),
    Timeout(BlockType.EVENT, "timeout", R.string.plugin_timeout),
    AnyEvent(BlockType.EVENT, "any", R.string.plugin_anyevent),
    InstalledState(BlockType.STATE, "installed", R.string.plugin_installedstate),
    ConnectedState(BlockType.STATE, "connected", R.string.plugin_connectedstate),
    ForkState(BlockType.STATE, "isfork", R.string.plugin_forkstate),
    ActiveState(BlockType.STATE, "active", R.string.plugin_activestate),
    ;

    val activity get() = "${PluginEditor::class.java.name.substringBeforeLast('.')}.Edit$name"
}

class EditPill : PluginEditor(Block.Pill)
class EditBrief : PluginEditor(Block.Brief)
class EditAttachment : PluginEditor(Block.Attachment)
class EditOption : PluginEditor(Block.Option)
class EditExpand : PluginEditor(Block.Expand)
class EditCollapse : PluginEditor(Block.Collapse)
class EditPeek : PluginEditor(Block.Peek)
class EditRemove : PluginEditor(Block.Remove)
class EditClear : PluginEditor(Block.Clear)
class EditBatch : PluginEditor(Block.Batch)
class EditJson : PluginEditor(Block.Json)
class EditInstalled : PluginEditor(Block.Installed)
class EditConnected : PluginEditor(Block.Connected)
class EditVersion : PluginEditor(Block.Version)
class EditFork : PluginEditor(Block.Fork)
class EditActive : PluginEditor(Block.Active)
class EditItems : PluginEditor(Block.Items)
class EditTap : PluginEditor(Block.Tap)
class EditLongPress : PluginEditor(Block.LongPress)
class EditButton : PluginEditor(Block.Button)
class EditInput : PluginEditor(Block.Input)
class EditShown : PluginEditor(Block.Shown)
class EditHidden : PluginEditor(Block.Hidden)
class EditDismiss : PluginEditor(Block.Dismiss)
class EditExpire : PluginEditor(Block.Expire)
class EditPage : PluginEditor(Block.Page)
class EditSwitch : PluginEditor(Block.Switch)
class EditTimeout : PluginEditor(Block.Timeout)
class EditAnyEvent : PluginEditor(Block.AnyEvent)
class EditInstalledState : PluginEditor(Block.InstalledState)
class EditConnectedState : PluginEditor(Block.ConnectedState)
class EditForkState : PluginEditor(Block.ForkState)
class EditActiveState : PluginEditor(Block.ActiveState)
