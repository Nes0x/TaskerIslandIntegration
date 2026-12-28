package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import java.io.File
import java.util.UUID
import org.json.JSONArray
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.ConfigurationJson
import pl.nes0x.islandkit.cards.configuration.SurfaceButton
import pl.nes0x.islandkit.cards.configuration.SurfaceRow
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.island.CommandResult
import pl.nes0x.taskerislandintegration.island.IslandCommand

internal class BuilderViewModel : ViewModel() {
    var recovery: File? = null
    override fun onCleared() { recovery?.delete() }
    var initialized = false
    internal val state = TaskerBuilderState()
}

internal class TaskerBuilderState : BuilderState() {
    init { legacyHostExtensionsEnabled = false }
    internal var testCommand by mutableStateOf<IslandCommand?>(null)
    internal var commandResult by mutableStateOf<CommandResult?>(null)
}

/** Keep potentially large images out of the activity saved-state Binder transaction. */
internal fun BuilderViewModel.snapshot(context: Context, bundle: Bundle) {
    val file = recovery ?: File(context.cacheDir, "builder-${UUID.randomUUID()}").also { recovery = it }
    runCatching {
        val target = android.util.AtomicFile(file)
        val output = target.startWrite()
        try {
            output.write(state.snapshotJson().toByteArray())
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
        state.restoreJson(android.util.AtomicFile(file).readFully().decodeToString())
        recovery = file
        true
    }.getOrDefault(false)
}

// Preserve positional button and row arrays written by previous versions.
private fun BuilderState.snapshotJson(): String {
    val values = (this.values.toMap() - "token").toMutableMap()
    values["json"]?.let { raw ->
        if (raw.trim().startsWith("{") || raw.trim().startsWith("json:")) {
            val safe = runCatching { ConfigurationJson.publicDocument(ConfigurationJson.parse(raw)) }.getOrNull()
            if (safe == null) values.remove("json") else values["json"] = safe
        }
    }
    return ConfigurationJson.document(
        "mode" to mode,
        "step" to step,
        "graphical" to graphicalJson,
        "project" to projectIdentifier,
        "portable" to portable,
        "unknown" to unsupported,
        "rejected" to rejectedSource,
        "values" to json(values),
        "buttons" to buttons.map { listOf(it.label, it.identifier, it.actions, it.value, it.haptic) },
        "rows" to rows.map { listOf(it.label, it.value) },
    )
}

private fun BuilderState.restoreJson(text: String) {
    val data = ConfigurationJson.readDocument(text)
    // Decode the entire snapshot before replacing a live draft.
    val mode = data.getString("mode")
    require(mode in IslandEntries.kinds || mode == CardCommand.MODE)
    val step = data.getInt("step")
    require(step in 0..2)
    val values = data.getJSONObject("values").apply { remove("token") }
    val unknown = data.optJSONArray("unknown") ?: JSONArray()
    val unsupported = List(unknown.length()) { unknown.getString(it) }
    val buttons = data.getJSONArray("buttons")
    val restoredButtons = List(buttons.length()) { index ->
        val button = buttons.getJSONArray(index)
        SurfaceButton(button.getString(0), button.getString(1), button.getString(2), button.getString(3), button.optString(4))
    }
    val rows = data.getJSONArray("rows")
    val restoredRows = List(rows.length()) { index ->
        val row = rows.getJSONArray(index)
        SurfaceRow(row.getString(0), row.getString(1))
    }

    this.reset(mode)
    this.restoreValues(values, unsupported, data.optString("rejected").ifBlank { null })
    this.graphicalJson = data.optBoolean("graphical")
    this.step = step
    this.projectIdentifier = data.optString("project").ifBlank { null }
    this.portable = data.optBoolean("portable")
    this.buttons.addAll(restoredButtons)
    this.rows.addAll(restoredRows)
}
