package pl.nes0x.taskerislandintegration.island

import android.content.Context
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.cardContentFields
import pl.nes0x.taskerislandintegration.configuration.entryLimits
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.normalizeBriefTap
import pl.nes0x.taskerislandintegration.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.surfaceField
import pl.nes0x.taskerislandintegration.configuration.targetKey
import pl.nes0x.taskerislandintegration.configuration.validation.targetKind
import pl.nes0x.taskerislandintegration.configuration.validation.validateKey

internal object IslandEntries {
    private val commandFields = setOf("action", "token", "json", "peek", "peek_ms", "expand", "merge", "expire_s", "_exp", "entries")

    val kinds: Set<String> get() = entryLimits.keys

    fun batch(context: Context, raw: IslandConfiguration, now: Long, load: (String) -> List<IslandConfiguration>): Map<String, List<IslandConfiguration>> {
        val array = ConfigurationJson.array(raw.stringValue("entries"))
        require(array.length() in 1..ConfigurationJson.BATCH_LIMIT) { context.getString(R.string.inline_provide_1_to_23_items_in_ent_543d4c5e) }
        val updated = linkedMapOf<String, List<IslandConfiguration>>()
        for (index in 0 until array.length()) {
            val entry = parseConfiguration(array.getJSONObject(index)).toMutableMap()
            require(entry.stringValue("action").isBlank() && !entry.booleanValue("peek") && !entry.booleanValue("expand")) {
                context.getString(R.string.inline_a_batch_updates_items_send_c_480f1bba)
            }
            val kind = targetKind(context, entry)
            if (kind == "brief") entry.normalizeBriefTap()
            val key = targetKey(entry)
            validateKey(context, kind, key)
            updated[kind] = upsert(updated[kind] ?: load(kind), kind, key, entry, now)
        }
        return updated
    }

    fun expiry(configuration: IslandConfiguration): Long = configuration["_exp"]?.toLongOrNull() ?: Long.MAX_VALUE

    fun isLive(configuration: IslandConfiguration, now: Long): Boolean = expiry(configuration) > now

    class Publication(
        val live: Map<String, List<IslandConfiguration>>,
        val changes: Map<String, List<IslandConfiguration>>,
        val expired: List<Pair<String, IslandConfiguration>>,
        val nextExpiry: Long?,
    )

    // Preserve entry identity for pending peek/expand requests and callback order across kinds.
    fun publication(now: Long, load: (String) -> List<IslandConfiguration>): Publication {
        val changes = mutableMapOf<String, List<IslandConfiguration>>()
        val expired = mutableListOf<Pair<String, IslandConfiguration>>()
        var next = Long.MAX_VALUE
        val live = kinds.associateWith { kind ->
            val entries = load(kind)
            var retained: MutableList<IslandConfiguration>? = null
            entries.forEachIndexed { index, entry ->
                val deadline = expiry(entry)
                if (deadline <= now) {
                    if (retained == null) retained = entries.subList(0, index).toMutableList()
                    expired.add(kind to entry)
                } else {
                    retained?.add(entry)
                    next = minOf(next, deadline)
                }
            }
            retained?.also { changes[kind] = it } ?: entries
        }
        return Publication(live, changes, expired, next.takeUnless { it == Long.MAX_VALUE })
    }

    fun upsert(entries: List<IslandConfiguration>, kind: String, key: String, input: IslandConfiguration, now: Long): List<IslandConfiguration> {
        val previous = if (input.booleanValue("merge")) {
            entries.firstOrNull { it["key"] == key && isLive(it, now) }.orEmpty()
        } else {
            emptyMap()
        }
        val updated = LinkedHashMap(previous)
        updated.putAll(input)
        // Raw SEND and legacy bundles can include inactive fields alongside an explicit shutdown.
        if (kind == "item" && input.isDisabled("expanded")) updated.keys.removeAll(::surfaceField)
        if (kind == "brief" && input.isDisabled("page")) {
            // The card can still draw its own content, including fields inherited by a merge.
            val card = if ("draws_content" in input) updated else previous
            val content = if (card.booleanValue("draws_content")) card.filterKeys { it in cardContentFields } else emptyMap()
            updated.keys.removeAll(::surfaceField)
            updated.putAll(content)
            updated.remove("tap")
        }
        updated.keys.removeAll(commandFields)
        updated["key"] = key
        val seconds = input.stringValue("expire_s").trim().toLongOrNull()
        if (seconds == null) previous["_exp"]?.let { updated["_exp"] = it }
        if (seconds != null && seconds > 0) {
            val maxSeconds = (Long.MAX_VALUE - now) / 1000
            updated["_exp"] = (now + seconds.coerceAtMost(maxSeconds) * 1000).toString()
        }
        val limit = entryLimits.getValue(kind)
        return buildList(limit) {
            add(updated)
            for (entry in entries) {
                if (size == limit) break
                if (entry["key"] != key) add(entry)
            }
        }
    }
}
