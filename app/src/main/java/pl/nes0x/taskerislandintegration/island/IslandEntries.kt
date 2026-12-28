package pl.nes0x.taskerislandintegration.island

import android.content.Context
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.BriefTapPolicy
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.EntryLifetime
import pl.nes0x.islandkit.cards.configuration.EntryRules
import pl.nes0x.islandkit.cards.configuration.EntryUpdate
import pl.nes0x.islandkit.cards.configuration.ConfigurationJson
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.entryLimits
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.targetKey
import pl.nes0x.islandkit.cards.configuration.validation.targetKind
import pl.nes0x.islandkit.cards.configuration.validation.validateKey

internal object IslandEntries {
    private val rules = EntryRules(BriefTapPolicy.PAGE_ONLY)
    val kinds: Set<String> get() = entryLimits.keys

    fun expiry(configuration: IslandConfiguration) = EntryLifetime.expiry(configuration)
    fun isLive(configuration: IslandConfiguration, now: Long) = EntryLifetime.isLive(configuration, now)

    fun publication(now: Long, load: (String) -> List<IslandConfiguration>) = EntryLifetime.publication(now, load)

    fun upsert(
        entries: List<IslandConfiguration>,
        kind: String,
        key: String,
        input: IslandConfiguration,
        now: Long,
    ) = rules.upsert(entries, EntryUpdate(kind, key, input), now)

    fun batch(context: Context, raw: IslandConfiguration, now: Long, load: (String) -> List<IslandConfiguration>): Map<String, List<IslandConfiguration>> {
        val array = ConfigurationJson.array(raw.stringValue("entries"))
        require(array.length() in 1..ConfigurationJson.BATCH_LIMIT) { context.getString(R.string.inline_provide_1_to_23_items_in_ent_543d4c5e) }
        val updates = (0 until array.length()).asSequence().map { index ->
            val entry = parseConfiguration(array.getJSONObject(index))
            require(entry.stringValue(CardCommand.FIELD).isBlank() && !entry.booleanValue("peek") && !entry.booleanValue("expand")) {
                context.getString(R.string.inline_a_batch_updates_items_send_c_480f1bba)
            }
            val kind = targetKind(context, entry)
            val key = targetKey(entry)
            validateKey(context, kind, key)
            EntryUpdate(kind, key, entry)
        }
        return rules.batch(updates, now, load)
    }
}
