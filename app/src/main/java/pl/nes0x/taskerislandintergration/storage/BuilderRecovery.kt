package pl.nes0x.taskerislandintergration

import android.content.Context
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Keep potentially large images out of the activity saved-state Binder transaction. */
internal fun BuilderViewModel.snapshot(context: Context, bundle: Bundle) {
    val file = recovery ?: File(context.cacheDir, "builder-${UUID.randomUUID()}").also { recovery = it }
    val values = (state.values.toMap() - "token").toMutableMap()
    values["json"]?.let { raw ->
        if (raw.trim().startsWith("{") || raw.trim().startsWith("json:")) {
            val safe = runCatching { BuilderJson.parse(raw).apply { remove("token") }.toString() }.getOrNull()
            if (safe == null) values.remove("json") else values["json"] = safe
        }
    }
    val data = JSONObject().put("mode", state.mode).put("step", state.step)
        .put("graphical", state.graphicalJson)
        .put("project", state.projectIdentifier).put("portable", state.portable)
        .put("unknown", JSONArray(state.unsupported)).put("rejected", state.rejectedSource)
        .put("values", state.json(values))
        .put("buttons", JSONArray().apply {
            state.buttons.forEach { put(JSONArray(listOf(it.label, it.identifier, it.actions, it.value))) }
        }).put("rows", JSONArray().apply { state.rows.forEach { put(JSONArray(listOf(it.label, it.value))) } })
    runCatching {
        val target = android.util.AtomicFile(file)
        val output = target.startWrite()
        try {
            output.write(data.toString().toByteArray())
            target.finishWrite(output)
        } catch (failure: Exception) {
            target.failWrite(output)
            throw failure
        }
    }.onSuccess { bundle.putString("builder_file", file.name) }
}

internal fun BuilderViewModel.restore(context: Context, bundle: Bundle?): Boolean {
    val name = bundle?.getString("builder_file") ?: return false
    if (!name.matches(Regex("builder-[a-f0-9-]{36}"))) return false
    val file = File(context.cacheDir, name)
    return runCatching {
        val data = JSONObject(android.util.AtomicFile(file).readFully().decodeToString())
        // Decode the entire snapshot before replacing a live draft.
        val mode = data.getString("mode")
        require(mode in IslandEntries.kinds || mode == "action")
        val step = data.getInt("step")
        require(step in 0..2)
        val values = data.getJSONObject("values").apply { remove("token") }
        val unknown = data.optJSONArray("unknown") ?: JSONArray()
        val unsupported = List(unknown.length()) { unknown.getString(it) }
        val buttons = data.getJSONArray("buttons")
        val restoredButtons = List(buttons.length()) { index ->
            val button = buttons.getJSONArray(index)
            SurfaceButton(button.getString(0), button.getString(1), button.getString(2), button.getString(3))
        }
        val rows = data.getJSONArray("rows")
        val restoredRows = List(rows.length()) { index ->
            val row = rows.getJSONArray(index)
            BuilderRow(row.getString(0), row.getString(1))
        }

        state.reset(mode)
        state.restoreValues(values, unsupported, data.optString("rejected").ifBlank { null })
        state.graphicalJson = data.optBoolean("graphical")
        state.step = step
        state.projectIdentifier = data.optString("project").ifBlank { null }
        state.portable = data.optBoolean("portable")
        state.buttons.addAll(restoredButtons)
        state.rows.addAll(restoredRows)
        recovery = file
        true
    }.getOrDefault(false)
}
