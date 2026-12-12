package pl.nes0x.taskerislandintergration

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
internal fun JsonDialog(st: BuilderState, locked: Boolean, command: String?, close: () -> Unit) {
    val context = LocalContext.current
    val clip = context.getSystemService(ClipboardManager::class.java)
    val scope = rememberCoroutineScope()
    val input = st.editingJson ?: st.rejectedSource ?: remember { st.json().toString(2) }
    var error by remember { mutableStateOf("") }
    var discard by remember { mutableStateOf(false) }
    fun edit(value: String) {
        st.editingJson = value
        error = ""
        discard = false
    }
    fun export(): String {
        val obj = BuilderJson.parse(input)
        BuilderJson.checkLists(jsonToSpec(obj))
        obj.remove("token")
        return obj.toString()
    }
    var pending by st::pendingFile
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(pending) }
                }
            }.onFailure { error = it.message.orEmpty() }
        }
    }
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use {
                        val buffer = CharArray(1_000_001)
                        var size = 0
                        while (size < buffer.size) {
                            val count = it.read(buffer, size, buffer.size - size)
                            if (count < 0) break
                            size += count
                        }
                        require(size < buffer.size) { tr("Plik jest za duży", "File too large") }
                        String(buffer, 0, size)
                    }
                }
            }.onSuccess(::edit).onFailure { error = it.message.orEmpty() }
        }
    }
    AlertDialog(onDismissRequest = close, title = { Text("JSON") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(tr("Eksport pomija token. Zmiany zatwierdzasz przy imporcie.", "Export excludes the token. Import applies your edits."))
            OutlinedTextField(input, ::edit, maxLines = 8, label = { Text("JSON / json:") })
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(onClick = { clip.primaryClip?.getItemAt(0)?.text?.let { edit(it.toString()) } }) { Text(tr("Wklej", "Paste")) }
                for (prefix in listOf("", "json:")) TextButton(onClick = {
                    runCatching { clip.setPrimaryClip(ClipData.newPlainText("JSON", prefix + export())) }
                        .onFailure { error = it.message.orEmpty() }
                }) { Text(if (prefix.isEmpty()) tr("Kopiuj", "Copy") else "Send Intent") }
            }
            Row {
                TextButton(onClick = { read.launch(arrayOf("*/*")) }) { Text(tr("Otwórz plik", "Open file")) }
                TextButton(onClick = {
                    runCatching { pending = export(); write.launch("island.json") }.onFailure { error = it.message.orEmpty() }
                }) { Text(tr("Zapisz plik", "Save file")) }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        Button(onClick = {
            runCatching {
                val next = BuilderState()
                next.importJson(input, st.mode.takeIf { locked }, command, discard)
                val errors = next.rules().errors()
                require(errors.isEmpty()) { errors.joinToString() }
                val id = st.projectId.takeIf { next.mode == st.mode }
                val token = st.values["token"]
                st.importJson(input, acceptUnknown = discard)
                st.acknowledgeUnknown()
                st.values.remove("token")
                if (token != null) st.values["token"] = token
                st.projectId = id
                close()
            }.onFailure {
                error = it.message.orEmpty()
                discard = error.startsWith(tr("Nieobsługiwane pola", "Unsupported fields"))
            }
        }) { Text(if (discard) tr("Pomiń te pola", "Skip these fields") else tr("Importuj", "Import")) }
    }, dismissButton = { TextButton(onClick = close) { Text(tr("Anuluj", "Cancel")) } })
}

@Composable
internal fun LibraryDialog(st: BuilderState, locked: Boolean, command: String?, close: () -> Unit) {
    val ctx = LocalContext.current
    val library = remember { BuilderLibrary(ctx) }
    var projects by remember { mutableStateOf(library.list()) }
    var name by remember { mutableStateOf(projects.find { it.id == st.projectId }?.name.orEmpty()) }
    var query by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(if (locked) st.mode else "") }
    var deleting by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    fun change(action: () -> Unit) {
        runCatching { action(); projects = library.list(); error = "" }.onFailure { error = it.message.orEmpty() }
    }
    fun load(json: String, id: String?) = change {
        val token = st.values["token"]
        try {
            st.importJson(json, st.mode.takeIf { locked }, command)
        } catch (_: IllegalArgumentException) {
            st.editingJson = json
            st.dialog = "import"
            return@change
        }
        if (token != null) st.values["token"] = token
        st.projectId = id
        st.step = 0
        close()
    }
    val valid = name.isNotBlank() && st.unsupported.isEmpty() && st.errors().isEmpty()
    AlertDialog(onDismissRequest = close, title = { Text(tr("Biblioteka", "Library")) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("Zapis lokalny bez tokenu i publikacji.", "Saved locally without token or publication."))
            OutlinedTextField(name, { name = it }, label = { Text(tr("Nazwa projektu", "Project name")) })
            Row {
                TextButton(enabled = valid, onClick = { change {
                    st.projectId = library.save(name, st.mode, st.json().toString())
                } }) { Text(tr("Zapisz jako nowy", "Save as new")) }
                st.projectId?.let { id ->
                    TextButton(enabled = valid, onClick = { change { library.save(name, st.mode, st.json().toString(), id) } }) {
                        Text(tr("Aktualizuj", "Update"))
                    }
                }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            OutlinedTextField(query, { query = it }, label = { Text(tr("Szukaj", "Search")) })
            if (!locked) Row(Modifier.horizontalScroll(rememberScrollState())) {
                (listOf("" to tr("Wszystkie", "All")) + MODES).forEach { (id, label) ->
                    FilterChip(mode == id, { mode = id }, { Text(label) })
                }
            }
            projects.filter { (mode.isBlank() || it.mode == mode) && it.name.contains(query, true) &&
                (command == null || JSONObject(it.json).optString("action") == command) }.forEach { project ->
                HorizontalDivider()
                TextButton(onClick = { load(project.json, project.id) }) { Text(project.name + " · " + modeLabel(project.mode)) }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(enabled = name.isNotBlank(), onClick = { change {
                        library.save(name, project.mode, project.json, project.id)
                    } }) { Text(tr("Zmień nazwę", "Rename")) }
                    TextButton(onClick = { change {
                        library.save(project.name + " (2)", project.mode, project.json)
                    } }) { Text(tr("Duplikuj", "Duplicate")) }
                    TextButton(onClick = {
                        if (deleting != project.id) deleting = project.id else change {
                            library.delete(project.id)
                            if (st.projectId == project.id) st.projectId = null
                        }
                    }) { Text(if (deleting == project.id) tr("Potwierdź usunięcie", "Confirm deletion") else tr("Usuń", "Delete")) }
                }
            }
            Text(tr("Zapisane na wyspie", "Saved island entries"))
            IslandEntries.kinds.filter { mode.isEmpty() || mode == it }.forEach { kind ->
                Store.load(ctx, kind).filter { it.s("key").contains(query, true) }.forEach { item ->
                    TextButton(onClick = { load(BuilderJson.encode(item + ("kind" to kind)).toString(), null) }) {
                        Text(modeLabel(kind) + " · " + item.s("key"))
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text(tr("Zamknij", "Close")) } })
}
