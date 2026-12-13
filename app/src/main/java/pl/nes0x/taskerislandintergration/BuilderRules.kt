package pl.nes0x.taskerislandintergration

import org.json.JSONArray
import org.json.JSONObject

private val booleanValues = setOf("true", "false", "yes", "no", "tak", "nie", "0", "1")
private val variable = Regex("%[A-Za-z][A-Za-z0-9_]*")
internal fun String.dynamic() = variable.containsMatchIn(this)

internal val surfaceFields = setOf("expanded_tap", "input_action", "input_clear", "on_shown", "on_hidden",
    "on_page", "expanded_timeout_s", "on_timeout", "expand", "page_header", "page_height", "brief_tap")
internal fun surfaceField(key: String) = key.startsWith("exp_") || key in surfaceFields

internal class BuilderRules(val mode: String, private val raw: Spec) {
    val schema = modeSchema(mode)
    val fields = schema.fields
    private fun has(key: String) = raw.s(key).isNotBlank()
    private fun off(key: String) = raw.s(key).trim().equals("false", true)
    private fun possible(key: String) = raw.b(key) || raw.s(key).dynamic()
    private val patch = possible("merge")
    private val line = !off("line_visible")
    private val icon = has("emoji") || has("icon_b64")
    private val standard = !off("compact_visible") && (!has("compact_cells") || raw.s("compact_cells").startsWith("%"))
    private val second = !(icon && has("text")) || listOf("emoji","icon_b64","text").any { raw.s(it).dynamic() }
    val surface = when (mode) {
        "brief" -> raw.hasBriefPage()
        "attach" -> true
        "item" -> !off("expanded") && (possible("expanded") || raw.hasExpanded() || patch)
        else -> false
    }

    private fun command(key: String): Boolean {
        val action = raw.s("action")
        return when (key) {
            "action", "token" -> true
            "kind" -> action in setOf("clear", "remove", "collapse", "dismiss", "keep_alive", "open_app")
            "key" -> action !in setOf("", "clear", "batch", "republish")
            "entries" -> action == "batch"
            "peek_ms" -> action == "peek"
            else -> false
        }
    }

    fun active(key: String): Boolean {
        if (key !in fields) return false
        if (mode == "action") return command(key)
        if (surfaceField(key) && !surface) return false
        if (key.startsWith("line_") && key != "line_visible" && !line) return false
        return when (key) {
            "text" -> if (mode == "item") standard else !has("title") || patch || raw.s("title").dynamic()
            "exp_height" -> mode != "brief" || !has("page_height")
            "priority" -> !has("priority_override") || patch
            "tone" -> mode == "item" || icon || has("trailing_text") || has("trailing_icon_b64") || has("trailing_emoji") || patch
            "icon_b64" -> mode != "item" || standard
            "emoji" -> (mode != "item" || standard) && (!has("icon_b64") || raw.s("icon_b64").dynamic())
            "text2" -> standard && second
            "text_tone" -> standard && (has("text") || has("text2") || patch)
            "solo_only" -> standard && (has("text") || patch)
            "text2_tone", "text2_solo_only" -> standard && second && (has("text2") || patch)
            "icon_tone", "icon_solo_only" -> standard && (icon || patch)
            "compact_cells" -> !off("compact_visible")
            "line_emoji" -> !has("line_icon_b64") || raw.s("line_icon_b64").dynamic()
            "trailing_emoji" -> !has("trailing_icon_b64") || raw.s("trailing_icon_b64").dynamic()
            "trailing_tone" -> patch || has("trailing_text") || has("trailing_icon_b64") || has("trailing_emoji")
            "peek", "peek_ms" -> line && !(surface && raw.b("expand")) && (key == "peek" || possible("peek"))
            "on_dismiss" -> possible("dismissible") || (patch && "dismissible" !in raw)
            "on_timeout" -> raw.i("expanded_timeout_s") != 0
            "on_expire" -> raw.s("expire_s").dynamic() || (raw.s("expire_s").toLongOrNull() ?: 0) > 0 || (patch && "expire_s" !in raw)
            "on_page" -> raw.s("exp_pages").startsWith("%") || raw.expandedPages().orEmpty().size > 1 || (patch && "exp_pages" !in raw)
            "input_action", "input_clear", "exp_input_button" -> "exp_input" in raw || patch
            "exp_button_columns" -> has("exp_buttons") || patch
            "exp_progress_label" -> has("exp_progress") || has("exp_pages") || patch
            "beat_offset_ms" -> has("beat_ms") || patch
            "accent" -> mode == "item" || surface
            else -> true
        }
    }

    fun actions(field: String) = ACTION_HELP.keys.filter { token ->
        when (token) {
            "expand" -> mode == "item" && surface
            "peek" -> mode == "item" && line
            "collapse", "dismiss" -> mode == "item" || (mode == "brief" && surface)
            "keep_alive" -> surface && mode != "attach"
            "default" -> field == "brief_tap" || (mode == "item" && Gesture.entries.any { it.field == field })
            else -> true
        }
    }

    val inputKeys get() = raw.keys

    // A rules instance belongs to one draft. Validation, preview and export share its JSON.
    private val normalized by lazy(LazyThreadSafetyMode.NONE) { buildPayload() }
    fun payload(): Spec = normalized

    private fun buildPayload(): Spec {
        val result = raw.filterKeys(::active).toMutableMap()
        if (mode !in setOf("action", "item")) result["kind"] = mode
        // The line inherits legacy compact content even when the pill is custom.
        if (mode == "item" && !standard && line) {
            if (!has("line_start") && has("text")) result["line_start"] = raw.s("text")
            if (!has("line_icon_b64") && !has("line_emoji") && icon) {
                val source = if (has("icon_b64")) "icon_b64" else "emoji"
                result["line_$source"] = raw.s(source)
            }
        }
        if ("compact_cells" in result) {
            raw.compactCellSpecs()?.let { cells ->
                val array = JSONArray(result.s("compact_cells"))
                cells.forEachIndexed { index, cell ->
                    if (cell.s("icon_b64").isNotBlank() && !cell.s("icon_b64").dynamic()) {
                        array.getJSONObject(index).remove("emoji")
                    }
                }
                result["compact_cells"] = array.toString()
            }
        }
        if (result["action"] == "batch" && result.s("entries").trimStart().startsWith("[")) {
            normalizeBatch(result.s("entries"))?.let { result["entries"] = it }
        }
        return result
    }

    private fun normalizeBatch(value: String): String? = runCatching {
        val array = JSONArray(value)
        require(array.length() in 1..23)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val entry = jsonToSpec(obj).toMutableMap()
            require(entry.s("action").isBlank() && !entry.b("expand") && !entry.b("peek") && "token" !in entry)
            if (entry.s("kind").dynamic()) continue
            val kind = IslandEntries.targetKind(entry)
            if (kind == "brief" && "tap" in entry) {
                entry["brief_tap"] = entry.briefTap()
                entry.remove("tap")
            }
            val rules = BuilderRules(kind, entry)
            require(entry.keys.all { it == "kind" || it in rules.fields })
            array.put(i, BuilderJson.encode(rules.payload(), obj))
        }
        array.toString()
    }.getOrNull()

    private fun validBatch(m: Spec, runtime: Boolean): Boolean = runCatching {
        val array = JSONArray(requireNotNull(normalizeBatch(m.s("entries"))))
        for (i in 0 until array.length()) {
            val entry = jsonToSpec(array.getJSONObject(i))
            if (!runtime && entry.s("kind").dynamic()) continue
            val rules = BuilderRules(IslandEntries.targetKind(entry), entry)
            require(rules.errors(runtime).isEmpty())
        }
        if (runtime || !m.s("entries").dynamic()) IslandEntries.batch(m, 0) { emptyList() }
    }.isSuccess

    fun errors(runtime: Boolean = false): List<String> = buildList {
        val m = payload()
        fun invalid(k: String) { add(tr("Sprawdź pole $k", "Check field $k")) }
        if (mode == "action" && m.s("action").isBlank()) invalid("action")
        if (m["action"] == "batch" && m.s("entries").isBlank()) invalid("entries")
        if (m["action"] in setOf("collapse","dismiss","keep_alive") && m["kind"] in setOf("option","attach")) invalid("kind")
        if (runtime && m.s("action").dynamic()) invalid("action")
        if (m.s("key").length > 40 && (!m.s("key").dynamic() || runtime)) invalid("key")
        if (!m.s("key").dynamic() && mode != "action") {
            runCatching { IslandEntries.validateKey(mode, IslandEntries.targetKey(m)) }.onFailure { add(it.message.orEmpty()) }
        }
        for ((k,v) in m) {
            val f = fields[k] ?: continue
            if (v.isEmpty() && (m.b("merge") || f.type != BuilderFieldType.CHOICE)) continue
            if (v.dynamic() && !v.trimStart().startsWith("[")) {
                if (runtime && (k in BuilderJson.lists || f.type !in setOf(BuilderFieldType.TEXT, BuilderFieldType.MULTI, BuilderFieldType.GESTURE))) invalid(k)
                continue
            }
            val valid = when (f.type) {
                BuilderFieldType.INT -> when (k) {
                    "expire_s" -> v.toLongOrNull()?.let { it >= 0 } == true
                    "expanded_timeout_s" -> m.i(k) in 0..86400
                    "exp_progress" -> m.i(k) in 0..100
                    "peek_ms" -> m.i(k) == 0 || m.i(k) in 1000..8000
                    "page_height", "exp_height" -> m.i(k) in (if (mode == "attach") 40..240 else 80..640)
                    else -> m.i(k) != null
                }
                BuilderFieldType.DECIMAL -> v.toFloatOrNull()?.let { it.isFinite() && (k != "beat_ms" || it in 250f..2000f) } == true
                BuilderFieldType.BOOL -> v.lowercase() in booleanValues
                BuilderFieldType.CHOICE -> v.lowercase() in f.options
                BuilderFieldType.GESTURE -> Gestures.tokens(v, true).all { it in ACTION_HELP || (it.startsWith("expand:") && it.length > 7) }
                BuilderFieldType.COLOR -> (k == "exp_bg" && v.equals("host", true)) || colorInt(v) != null
                else -> when (k) {
                    "compact_cells" -> m.compactCellSpecs()?.all { cell ->
                        val tone = cell.s("tone")
                        val solo = cell.s("solo_only")
                        (tone.isBlank() || tone in TONES || (!runtime && tone.dynamic())) &&
                            (solo.isBlank() || solo.lowercase() in booleanValues || (!runtime && solo.dynamic()))
                    } == true
                    "exp_pages" -> m.expandedPages()?.all { page ->
                        "exp_progress" !in page || (!runtime && page.s("exp_progress").dynamic()) || page.i("exp_progress") in 0..100
                    } == true
                    "entries" -> validBatch(m, runtime)
                    "exp_buttons", "exp_rows" -> runCatching { BuilderJson.checkLists(mapOf(k to v)) }.isSuccess
                    else -> true
                }
            }
            if (!valid) invalid(k)
        }
        if (m.keys.any { it in BuilderJson.lists }) {
            val unknown = mutableListOf<String>()
            runCatching { BuilderJson.cleanLists(m.toMutableMap(), unknown, "") }
                .onFailure { add(tr("Sprawdź listy", "Check lists") + " · " + it.message.orEmpty().take(100)) }
            if (unknown.isNotEmpty()) add(tr("Nieobsługiwane pola", "Unsupported fields") + " · " + unknown.joinToString())
        }
        if (JSONObject(m).toString().length > 400_000) add(tr("Za duże dane dla IPC", "Payload too large for IPC"))
    }
}

/** Plugin events originate in IslandBridge.act, even for local actions without TAPPED. */
internal fun BuilderRules.pluginEvents(allowOpen: Boolean, extended: Boolean): List<String> = buildList {
    val m = payload()
    if (mode == "action") return@buildList
    if (mode == "option") add("option · %ti_id · %ti_value")
    if (mode == "item") {
        for (gesture in Gesture.entries) {
            if (gesture == Gesture.EXPANDED_TAP) continue
            if (gesture == Gesture.DISMISS && (!extended || !active("on_dismiss"))) continue
            if (gesture == Gesture.TIMEOUT && (!extended || m.s("on_timeout").isBlank())) continue
            val actions = m[gesture.field] ?: Gestures.default(gesture, surface)
            val action = Gestures.hostAction(actions, "preview", gesture, allowOpen)
            if (actions.dynamic() || action.target == "${gesture.wire}:preview") add(gesture.wire)
        }
    }
    if (surface) {
        if (mode == "brief") add("tap · " + tr("Dowolne zdarzenie", "Any event"))
        add("shown")
        add("hidden")
        add("expanded_tap")
        if ("exp_input" in m) add("input · %ti_value")
        if ("exp_buttons" in m) add("button · %ti_id · %ti_value")
        if (active("on_page")) add("page · %ti_value")
    }
    if (active("on_expire")) add("expire")
}
