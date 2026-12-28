package pl.nes0x.taskerislandintegration.ui

import pl.nes0x.taskerislandintegration.design.HostTextButton
import pl.nes0x.taskerislandintegration.design.HostActionTarget
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.validation.modeLabelResource
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.CommandDialog
import pl.nes0x.taskerislandintegration.builder.EssentialsButton
import pl.nes0x.taskerislandintegration.builder.VisibilityHelp
import pl.nes0x.taskerislandintegration.builder.currentConnection
import pl.nes0x.taskerislandintegration.design.appListItemMotion
import pl.nes0x.taskerislandintegration.host.Connection
import pl.nes0x.taskerislandintegration.host.instructions
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.ui.settings.HostWarning

@Composable
internal fun IslandScreen(onCreate: () -> Unit) {
    val context = LocalContext.current
    val version = IslandBridge.version
    val items = remember(version) {
        IslandEntries.kinds.flatMap { kind ->
            val occurrences = mutableMapOf<String, Int>()
            IslandStore.load(context, kind).map { entry ->
                val key = entry.stringValue("key")
                val occurrence = occurrences.getOrDefault(key, 0)
                occurrences[key] = occurrence + 1
                Triple("entry:$kind:$occurrence:$key", kind, entry)
            }
        }
    }
    var pending by remember { mutableStateOf<IslandConfiguration?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().testTag("saved_island_items"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "connection") {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(if (IslandBridge.connected) R.string.main_essentials_connected else R.string.main_connect_essentials),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    HostWarning()
                    val connection = currentConnection()
                    if (connection != Connection.CONNECTED) {
                        Text(connection.instructions(context))
                        EssentialsButton()
                    }
                }
            }
        }
        item(key = "create") {
            HostActionTarget(KitR.string.plugin_open_builder) { target ->
                Button(onClick = onCreate, modifier = target.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(KitR.string.plugin_open_builder)) }
            }
        }
        item(key = "separator") { HorizontalDivider() }
        if (items.isEmpty()) {
            item(key = "empty") {
                Column(appListItemMotion(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    HostTranslatableText(R.string.main_saved_items_empty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HostTranslatableText(R.string.main_navigation_tip, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            item(key = "count") {
                Text(
                    pluralStringResource(R.plurals.saved_items_count, items.size, items.size),
                    modifier = appListItemMotion(),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        itemsIndexed(items, key = { _, row -> row.first }) { index, (rowKey, kind, item) ->
            val title = item.stringValue("title").ifBlank { item.stringValue("text") }.ifBlank { item.stringValue("key") }
            Column(appListItemMotion(Modifier.fillMaxWidth().testTag(rowKey))) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    headlineContent = { Text(title) },
                    supportingContent = {
                        val type = modeLabelResource(kind)?.let(context::getString) ?: kind
                        val id = item.stringValue("key")
                        Text(if (title == id) type else "$type · $id")
                    },
                    trailingContent = {
                        HostTextButton(R.string.main_remove, onClick = {
                            pending = mapOf(CardCommand.FIELD to CardCommand.REMOVE.wire, "kind" to kind, "key" to item.stringValue("key"))
                        })
                    },
                )
                if (IslandBridge.connected) VisibilityHelp(kind, item)
                else if (index < items.lastIndex) HorizontalDivider()
            }
        }
        if (items.isNotEmpty()) item(key = "clear") {
            HostTextButton(R.string.main_remove_all_items,
                onClick = { pending = mapOf(CardCommand.FIELD to CardCommand.CLEAR.wire) },
                modifier = appListItemMotion(),
            )
        }
    }
    pending?.let { CommandDialog(it) { pending = null } }
}
