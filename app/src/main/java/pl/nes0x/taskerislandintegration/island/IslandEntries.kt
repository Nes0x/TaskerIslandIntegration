package pl.nes0x.taskerislandintegration

import android.content.Context
import com.sameerasw.island.sdk.IslandSurfaceKey

internal object IslandEntries {
    const val MAX_REQUEST_CHARS = 400_000
    const val MAX_REQUEST_FIELDS = 64
    private val limits = mapOf("item" to 6, "brief" to 4, "attach" to 1, "option" to 12)
    private val commandFields = setOf("action", "token", "json", "peek", "peek_ms", "expand", "merge", "expire_s", "_exp", "entries")

    val kinds: Set<String> get() = limits.keys

    fun validateInput(context: Context, raw: IslandConfiguration): IslandConfiguration {
        require(raw.size <= MAX_REQUEST_FIELDS) { context.getString(R.string.inline_too_many_input_fields_3ec04918) }
        require(raw.entries.sumOf { it.key.length.toLong() + it.value.length } <= MAX_REQUEST_CHARS) {
            context.getString(R.string.inline_payload_too_large_for_ipc_19cbeff0)
        }
        require(raw.stringValue("token").length <= 256) { context.getString(R.string.inline_invalid_token_adc51146) }

        val normalized = raw.toMutableMap()
        val action = normalized.stringValue("action").trim().lowercase()
        normalized["action"]?.let { normalized["action"] = action }
        val mode = if (action.isNotBlank()) "action" else targetKind(context, normalized)
        if (mode == "brief") normalized.normalizeBriefTap()
        if (action == "clear" && normalized.stringValue("kind").isBlank()) normalized.remove("kind")
        val rules = BuilderRules(mode, normalized)
        val allowed = rules.fields.keys + "kind" + (if (action.isBlank()) setOf("action") else emptySet())
        val unknown = normalized.keys - allowed
        require(unknown.isEmpty()) {
            context.getString(R.string.inline_unsupported_fields_1_s_83004d87, unknown.sorted().joinToString())
        }
        val errors = rules.errors(context, runtime = true)
        require(errors.isEmpty()) { errors.joinToString() }
        return normalized
    }

    fun targetKind(context: Context, raw: IslandConfiguration): String = raw.normalizedKind().also {
        require(it in kinds) { context.getString(R.string.inline_unknown_type_1_s_3e255b07, it) }
    }

    fun targetKey(raw: IslandConfiguration): String = raw.stringValue("key").ifBlank { "default" }.take(40)

    fun validateKey(context: Context, kind: String, key: String) {
        require(kind != "item" || (!IslandSurfaceKey.isBrief(key) && !IslandSurfaceKey.isAttachment(key))) {
            context.getString(R.string.inline_pill_keys_cannot_start_with_73925d19)
        }
        require(kind != "option" || '=' !in key) { context.getString(R.string.inline_switch_keys_cannot_contain_53832a4b) }
    }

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
        val limit = limits.getValue(kind)
        return buildList(limit) {
            add(updated)
            for (entry in entries) {
                if (size == limit) break
                if (entry["key"] != key) add(entry)
            }
        }
    }
}
