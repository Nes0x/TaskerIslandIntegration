package pl.nes0x.taskerislandintergration

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

// Share vector assets between Tasker discovery and Compose; adjacent labels provide accessibility.
@Composable
internal fun PluginIcon(name: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    val resource = when (name) {
        "item" -> R.drawable.ic_plugin_item
        "brief" -> R.drawable.ic_plugin_brief
        "attach" -> R.drawable.ic_plugin_attach
        "option" -> R.drawable.ic_plugin_option
        "action" -> R.drawable.ic_plugin_action
        "query" -> R.drawable.ic_plugin_query
        "event" -> R.drawable.ic_plugin_event
        "expand" -> R.drawable.ic_plugin_expand
        "collapse" -> R.drawable.ic_plugin_collapse
        "peek" -> R.drawable.ic_plugin_peek
        "remove" -> R.drawable.ic_plugin_remove
        "clear" -> R.drawable.ic_plugin_clear
        "batch" -> R.drawable.ic_plugin_batch
        "json" -> R.drawable.ic_plugin_json
        "installed" -> R.drawable.ic_plugin_installed
        "connected" -> R.drawable.ic_plugin_connected
        "version" -> R.drawable.ic_plugin_version
        "fork" -> R.drawable.ic_plugin_fork
        "active" -> R.drawable.ic_plugin_active
        "items" -> R.drawable.ic_plugin_items
        "tap" -> R.drawable.ic_plugin_tap
        "long" -> R.drawable.ic_plugin_long
        "background" -> R.drawable.ic_plugin_background
        "open" -> R.drawable.ic_plugin_open
        "button" -> R.drawable.ic_plugin_button
        "input" -> R.drawable.ic_plugin_input
        "page" -> R.drawable.ic_plugin_page
        "dismiss" -> R.drawable.ic_plugin_dismiss
        "time" -> R.drawable.ic_plugin_time
        "expire" -> R.drawable.ic_plugin_expire
        "refresh" -> R.drawable.ic_plugin_refresh
        "ignore" -> R.drawable.ic_plugin_ignore
        "key" -> R.drawable.ic_plugin_key
        "save" -> R.drawable.ic_plugin_save
        "history" -> R.drawable.ic_plugin_history
        else -> R.drawable.ic_plugin_action
    }
    Icon(painterResource(resource), contentDescription = null, modifier = modifier.size(24.dp), tint = tint)
}

internal fun blockIcon(block: TaskerBlock): String = when (block) {
    TaskerBlock.IslandAction -> "action"
    TaskerBlock.IslandQuery -> "query"
    TaskerBlock.Pill -> "item"
    TaskerBlock.Brief -> "brief"
    TaskerBlock.Attachment -> "attach"
    TaskerBlock.Option -> "option"
    TaskerBlock.Expand -> "expand"
    TaskerBlock.Collapse -> "collapse"
    TaskerBlock.Peek -> "peek"
    TaskerBlock.Remove -> "remove"
    TaskerBlock.Clear -> "clear"
    TaskerBlock.Batch -> "batch"
    TaskerBlock.Json -> "json"
    TaskerBlock.Installed -> "installed"
    TaskerBlock.Connected -> "connected"
    TaskerBlock.Version -> "version"
    TaskerBlock.Fork -> "fork"
    TaskerBlock.Active -> "active"
    TaskerBlock.Items -> "items"
    TaskerBlock.Tap -> "tap"
    TaskerBlock.LongPress -> "long"
    TaskerBlock.Button -> "button"
    TaskerBlock.Input -> "input"
    TaskerBlock.Shown -> "expand"
    TaskerBlock.Hidden -> "collapse"
    TaskerBlock.Dismiss -> "dismiss"
    TaskerBlock.Expire -> "expire"
    TaskerBlock.Page -> "page"
    TaskerBlock.Switch -> "option"
    TaskerBlock.Timeout -> "time"
    TaskerBlock.AnyEvent -> "event"
    TaskerBlock.InstalledState -> "installed"
    TaskerBlock.ConnectedState -> "connected"
    TaskerBlock.ForkState -> "fork"
    TaskerBlock.ActiveState -> "active"
}

internal fun eventIcon(gesture: String): String = when (gesture) {
    "tap" -> "tap"
    "long" -> "long"
    "expanded_tap" -> "background"
    "open" -> "open"
    "button" -> "button"
    "input" -> "input"
    "page" -> "page"
    "option" -> "option"
    "shown" -> "expand"
    "hidden" -> "collapse"
    "dismiss" -> "dismiss"
    "timeout" -> "time"
    "expire" -> "expire"
    else -> "event"
}

internal fun commandIcon(action: String): String = when (action) {
    "remove", "clear", "expand", "collapse", "dismiss", "peek", "batch" -> action
    "keep_alive" -> "time"
    "republish" -> "refresh"
    "open_app", "open" -> "open"
    "callback", "tasker" -> "event"
    "ignore", "none" -> "ignore"
    else -> "action"
}
