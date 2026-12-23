package pl.nes0x.taskerislandintegration.tasker

import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import pl.nes0x.taskerislandintegration.design.DesignIcon

// Share vector assets between Tasker discovery and Compose; adjacent labels provide accessibility.
@Composable
internal fun PluginIcon(name: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    DesignIcon(name, modifier, tint)
}

internal fun blockIcon(block: TaskerBlock): String = when (block) {
    TaskerBlock.IslandAction -> "action"
    TaskerBlock.IslandQuery -> "query"
    TaskerBlock.Json -> "json"
    TaskerBlock.AnyEvent -> "event"
    TaskerBlock.InstalledState -> "installed"
    TaskerBlock.ConnectedState -> "connected"
    TaskerBlock.ForkState -> "fork"
    TaskerBlock.ActiveState -> "active"
}

internal fun eventIcon(gesture: String): String = when (gesture) {
    "tap" -> "tap"
    "card_tap" -> "tap"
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

