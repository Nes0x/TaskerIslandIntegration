package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import android.os.Bundle
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.targetKey
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.Publisher
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.storage.IslandStore

internal fun queryResult(context: Context, block: TaskerBlock, configuration: IslandConfiguration): Bundle? {
    val operation = if (block == TaskerBlock.IslandQuery) {
        requireNotNull(IslandQueryType.from(configuration)) {
            context.getString(KitR.string.plugin_query_prompt)
        }.operation
    } else block.operation
    val result = status(context, operation, configuration)
    return result.takeIf { block.type == TaskerBlockType.QUERY || it.getString("%ti_$operation") == "true" }
}

private fun status(context: Context, operation: String, configuration: IslandConfiguration): Bundle {
    val host by lazy(LazyThreadSafetyMode.NONE) { EssentialsHost.detect(context) }
    val now = System.currentTimeMillis()
    val kindFilter = configuration.stringValue("kind")
    fun activeKeys() = IslandEntries.kinds.asSequence()
        .filter { kindFilter.isBlank() || it == kindFilter }
        .flatMap { IslandStore.load(context, it) }
        .filter { IslandEntries.isLive(it, now) }
        .map { it.stringValue("key") }
    return Bundle().apply {
        if (operation == "items") {
            activeKeys().forEachIndexed { index, key -> putString("%ti_items${index + 1}", key) }
        } else {
            val value = when (operation) {
                "installed" -> (host.publisher != Publisher.ABSENT).toString()
                "connected" -> IslandBridge.connected.toString()
                "version" -> host.version
                "isfork" -> "false" // Legacy profiles remain readable but the state is retired.
                "active" -> (targetKey(configuration) in activeKeys()).toString()
                else -> error(context.getString(R.string.invalid_tasker_query))
            }
            putString("%ti_${operation}", value)
        }
    }
}
