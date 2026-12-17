package pl.nes0x.taskerislandintergration

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.Reader

internal fun Reader.readDocument(context: Context): String = buildString {
    val buffer = CharArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        require(length + count <= BuilderJson.MAX_DOCUMENT_CHARS) { context.getString(R.string.inline_file_too_large_dc04ba32) }
        append(buffer, 0, count)
    }
}

@Composable
internal fun JsonDialog(builderState: BuilderState, locked: Boolean, command: String?, close: () -> Unit) {
    val context = LocalContext.current
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    val scope = rememberCoroutineScope()
    val input = builderState.editingJson ?: builderState.rejectedSource ?: remember { builderState.json().toString(2) }
    var error by remember { mutableStateOf("") }
    var discard by remember { mutableStateOf(false) }
    fun edit(value: String) {
        builderState.editingJson = value
        error = ""
        discard = false
    }
    fun export(): String {
        val jsonObject = BuilderJson.parse(input)
        BuilderJson.checkLists(parseConfiguration(jsonObject))
        jsonObject.remove("token")
        return jsonObject.toString()
    }
    var pending by builderState::pendingFile
    fun documentOperation(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message.orEmpty()
            }
        }
    }
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val document = pending
        pending = ""
        if (uri != null && document.isNotEmpty()) documentOperation {
            withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(document) }
            }
        }
    }
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) documentOperation {
            val document = withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { it.readDocument(context) }
            }
            edit(document)
        }
    }
    AlertDialog(onDismissRequest = close, title = { Text(context.getString(R.string.builder_json_dialog_title)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(context.getString(R.string.inline_export_excludes_the_token_im_ca5153a6))
            OutlinedTextField(input, ::edit, maxLines = 8, label = { Text(context.getString(R.string.builder_json_field_label)) })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { clipboard.primaryClip?.getItemAt(0)?.text?.let { edit(it.toString()) } }) { Text(context.getString(R.string.inline_paste_2e1acf23)) }
                for (prefix in listOf("", "json:")) TextButton(onClick = {
                    runCatching { clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), prefix + export())) }
                        .onFailure { error = it.message.orEmpty() }
                }) { Text(if (prefix.isEmpty()) context.getString(R.string.inline_copy_9aafa61c) else context.getString(R.string.builder_send_intent_button)) }
            }
            FlowRow {
                TextButton(onClick = { read.launch(arrayOf("*/*")) }) { Text(context.getString(R.string.inline_open_file_18ec11d2)) }
                TextButton(onClick = {
                    runCatching { pending = export(); write.launch("island.json") }.onFailure { error = it.message.orEmpty() }
                }) { Text(context.getString(R.string.inline_save_file_14bfef85)) }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        Button(onClick = {
            runCatching {
                val next = BuilderState()
                next.importJson(context, input, builderState.mode.takeIf { locked }, command, discard)
                val errors = next.rules().errors(context)
                require(errors.isEmpty()) { errors.joinToString() }
                val identifier = builderState.projectIdentifier.takeIf { next.mode == builderState.mode }
                val token = builderState.values["token"]
                builderState.importJson(context, input, acceptUnknown = discard)
                builderState.acknowledgeUnknown()
                builderState.values.remove("token")
                if (token != null) builderState.values["token"] = token
                builderState.projectIdentifier = identifier
                close()
            }.onFailure {
                error = it.message.orEmpty()
                discard = error.startsWith(context.getString(R.string.inline_unsupported_fields_8f387403))
            }
        }) { Text(if (discard) context.getString(R.string.inline_skip_these_fields_46bfbaba) else context.getString(R.string.inline_import_580ed47d)) }
    }, dismissButton = { TextButton(onClick = close) { Text(context.getString(R.string.inline_cancel_369629f8)) } })
}

@Composable
internal fun LibraryDialog(builderState: BuilderState, locked: Boolean, command: String?, close: () -> Unit) {
    val context = LocalContext.current
    val library = remember { BuilderLibrary(context) }
    var projects by remember { mutableStateOf(library.list()) }
    var name by remember { mutableStateOf(projects.find { it.identifier == builderState.projectIdentifier }?.name.orEmpty()) }
    var query by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(if (locked) builderState.mode else "") }
    var deleting by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    fun change(action: () -> Unit) {
        runCatching { action(); projects = library.list(); error = "" }.onFailure { error = it.message.orEmpty() }
    }
    fun load(json: String, identifier: String?) = change {
        val token = builderState.values["token"]
        try {
            builderState.importJson(context, json, builderState.mode.takeIf { locked }, command)
        } catch (_: IllegalArgumentException) {
            builderState.editingJson = json
            builderState.dialog = "import"
            return@change
        }
        if (token != null) builderState.values["token"] = token
        builderState.projectIdentifier = identifier
        builderState.step = 0
        close()
    }
    val saved = IslandEntries.kinds.filter { !locked || mode == it }.associateWith { IslandStore.load(context, it) }
    val available = projects.filter { (!locked || it.mode == builderState.mode) &&
        (command == null || JSONObject(it.json).optString("action") == command) }
    val types = available.map { it.mode }.toSet() + saved.filterValues { it.isNotEmpty() }.keys
    val valid = name.isNotBlank() && builderState.unsupported.isEmpty() && builderState.errors(context).isEmpty()
    AlertDialog(onDismissRequest = close, title = { Text(context.getString(R.string.inline_library_7fbb546c)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(context.getString(R.string.inline_saved_locally_without_token_1ac3d92c))
            OutlinedTextField(name, { name = it }, label = { Text(context.getString(R.string.inline_project_name_4dfc9d1b)) })
            FlowRow {
                TextButton(enabled = valid, onClick = { change {
                    builderState.projectIdentifier = library.save(name, builderState.mode, builderState.json().toString())
                } }) { Text(context.getString(R.string.inline_save_as_new_b866dc44)) }
                builderState.projectIdentifier?.let { identifier ->
                    TextButton(enabled = valid, onClick = { change { library.save(name, builderState.mode, builderState.json().toString(), identifier) } }) {
                        Text(context.getString(R.string.inline_update_42940a34))
                    }
                }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            if (types.isNotEmpty() || query.isNotEmpty()) {
                OutlinedTextField(query, { query = it }, label = { Text(context.getString(R.string.inline_search_a52581e4)) })
            }
            if (!locked && (types.size > 1 || mode.isNotEmpty())) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (listOf("" to context.getString(R.string.inline_all_b05db1a9)) + MODES.filter { it.first in types }.map { (identifier, label) -> identifier to context.getString(label) }).forEach { (identifier, label) ->
                    FilterChip(mode == identifier, { mode = identifier }, { Text(label) })
                }
            }
            val matches = available.filter { (mode.isBlank() || it.mode == mode) && it.name.contains(query, true) }
            matches.forEach { project ->
                HorizontalDivider()
                TextButton(onClick = { load(project.json, project.identifier) }) { Text(project.name + " · " + (modeLabelResource(project.mode)?.let(context::getString) ?: project.mode)) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (name.isNotBlank() && name != project.name) TextButton(onClick = { change {
                        library.save(name, project.mode, project.json, project.identifier)
                    } }) { Text(context.getString(R.string.inline_rename_3b70a9be)) }
                    TextButton(onClick = { change {
                        library.save(project.name + " (2)", project.mode, project.json)
                    } }) { Text(context.getString(R.string.inline_duplicate_ae837577)) }
                    TextButton(onClick = {
                        if (deleting != project.identifier) deleting = project.identifier else change {
                            library.delete(project.identifier)
                            if (builderState.projectIdentifier == project.identifier) builderState.projectIdentifier = null
                        }
                    }) { Text(if (deleting == project.identifier) context.getString(R.string.inline_confirm_deletion_e53754be) else context.getString(R.string.inline_delete_df25eeee)) }
                }
            }
            val islandMatches = saved.filterKeys { mode.isEmpty() || mode == it }
                .mapValues { (_, entries) -> entries.filter { it.stringValue("key").contains(query, true) } }
            if (islandMatches.values.any { it.isNotEmpty() }) {
                Text(stringResource(R.string.inline_saved_island_entries_0316348b))
                islandMatches.forEach { (kind, entries) ->
                    entries.forEach { item ->
                        TextButton(onClick = { load(BuilderJson.encode(item + ("kind" to kind)).toString(), null) }) {
                            Text((modeLabelResource(kind)?.let(context::getString) ?: kind) + " · " + item.stringValue("key"))
                        }
                    }
                }
            } else if (matches.isEmpty() && (query.isNotBlank() || (!locked && mode.isNotEmpty()))) {
                Text(stringResource(R.string.no_matches))
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text(context.getString(R.string.inline_close_573daf18)) } })
}
