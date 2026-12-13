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
        val buttons = data.getJSONArray("buttons")
        val rows = data.getJSONArray("rows")
        val values = data.getJSONObject("values")
        val unknown = data.optJSONArray("unknown") ?: JSONArray()
        state.reset(data.getString("mode"))
        state.restoreValues(values, List(unknown.length()) { unknown.getString(it) }, data.optString("rejected").ifBlank { null })
        state.graphicalJson = data.optBoolean("graphical")
        state.step = data.getInt("step")
        state.projectIdentifier = data.optString("project").ifBlank { null }
        state.portable = data.optBoolean("portable")
        for (index in 0 until buttons.length()) {
            val buttonValues = buttons.getJSONArray(index)
            state.buttons.add(SurfaceButton(buttonValues.getString(0), buttonValues.getString(1), buttonValues.getString(2), buttonValues.getString(3)))
        }
        for (index in 0 until rows.length()) {
            val row = rows.getJSONArray(index)
            state.rows.add(BuilderRow(row.getString(0), row.getString(1)))
        }
        recovery = file
        true
    }.getOrDefault(false)
}
