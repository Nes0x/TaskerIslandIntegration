package pl.nes0x.taskerislandintergration

import com.sameerasw.island.sdk.IslandSurfaceKey
import org.json.JSONArray

internal object IslandEntries {
    const val MAX_REQUEST_CHARS = 400_000
    private const val MAX_REQUEST_FIELDS = 64
    private val limits = mapOf("item" to 6, "brief" to 4, "attach" to 1, "option" to 12)
    private val commandFields = setOf("action", "token", "json", "peek", "peek_ms", "expand", "merge", "expire_s", "_exp", "entries")

    val kinds: Set<String> get() = limits.keys

    fun validateInput(raw: IslandConfiguration): IslandConfiguration {
        require(raw.size <= MAX_REQUEST_FIELDS) { localizedText("Za dużo pól wejściowych.", "Too many input fields.") }
        require(raw.entries.sumOf { it.key.length.toLong() + it.value.length } <= MAX_REQUEST_CHARS) {
            localizedText("Za duże dane dla IPC.", "Payload too large for IPC.")
        }
        require(raw.stringValue("token").length <= 256) { localizedText("Nieprawidłowy token.", "Invalid token.") }

        val normalized = raw.toMutableMap()
        val action = normalized.stringValue("action").trim().lowercase()
        normalized["action"]?.let { normalized["action"] = action }
        if (action.isBlank() && targetKind(normalized) == "brief" && "tap" in normalized) {
            normalized.putIfAbsent("brief_tap", normalized.getValue("tap"))
            normalized.remove("tap")
        }
        val mode = if (action.isNotBlank()) "action" else targetKind(normalized)
        val rules = BuilderRules(mode, normalized)
        val allowed = rules.fields.keys + "kind" + (if (action.isBlank()) setOf("action") else emptySet())
        val unknown = normalized.keys - allowed
        require(unknown.isEmpty()) {
            localizedText("Nieobsługiwane pola: ${unknown.sorted().joinToString()}", "Unsupported fields: ${unknown.sorted().joinToString()}")
        }
        val errors = rules.errors(runtime = true)
        require(errors.isEmpty()) { errors.joinToString() }
        return normalized
    }

    fun targetKind(raw: IslandConfiguration): String = raw.stringValue("kind").trim().lowercase().ifEmpty { "item" }.also {
        require(it in kinds) { localizedText("Nieznany rodzaj: $it", "Unknown type: $it") }
    }

    fun targetKey(raw: IslandConfiguration): String = raw.stringValue("key").ifBlank { "default" }.take(40)

    fun validateKey(kind: String, key: String) {
        require(kind != "item" || (!IslandSurfaceKey.isBrief(key) && !IslandSurfaceKey.isAttachment(key))) {
            localizedText("Klucze pigułki nie mogą zaczynać się od brief. ani attach.", "Pill keys cannot start with brief. or attach.")
        }
        require(kind != "option" || '=' !in key) { localizedText("Klucz przełącznika nie może zawierać znaku =.", "Switch keys cannot contain =.") }
    }

    fun batch(raw: IslandConfiguration, now: Long, load: (String) -> List<IslandConfiguration>): Map<String, List<IslandConfiguration>> {
        val array = JSONArray(raw.stringValue("entries"))
        require(array.length() in 1..23) { localizedText("Podaj od 1 do 23 wpisów w entries.", "Provide 1 to 23 items in entries.") }
        val updated = linkedMapOf<String, List<IslandConfiguration>>()
        for (index in 0 until array.length()) {
            val entry = parseConfiguration(array.getJSONObject(index))
            require(entry.stringValue("action").isBlank() && !entry.booleanValue("peek") && !entry.booleanValue("expand")) {
                localizedText("Pakiet aktualizuje wpisy. Polecenia i żądania otwarcia wyślij osobno.", "A batch updates items. Send commands and open requests separately.")
            }
            val kind = targetKind(entry)
            val key = targetKey(entry)
            validateKey(kind, key)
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
        // Explicit feature shutdown must clear inherited triggers before applying the patch.
        if (kind == "item" && input.stringValue("expanded").equals("false", true)) updated.keys.removeAll(::surfaceField)
        if (kind == "brief" && input.stringValue("page").equals("false", true)) {
            updated.keys.removeAll(::surfaceField)
            updated.remove("tap")
        }
        updated.putAll(input)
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
