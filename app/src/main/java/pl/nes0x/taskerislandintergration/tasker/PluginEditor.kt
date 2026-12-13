package pl.nes0x.taskerislandintergration

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

abstract class PluginEditor internal constructor(private val block: TaskerBlock) : ComponentActivity() {
    private val command = block.operation.takeIf { block.type == TaskerBlockType.COMMAND && block != TaskerBlock.Json }
    private val draft by viewModels<BuilderViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandBridge.refreshHost(this)
        val state = draft.state
        if (!draft.initialized) {
            val previous = if (callingPackage == "net.dinglisch.android.taskerm") {
                runCatching { PluginProtocol.read(intent) }.getOrNull()?.takeIf { it.first == block }?.second.orEmpty()
            } else emptyMap()
            if (!draft.restore(this, savedInstanceState)) {
                when {
                    block.type == TaskerBlockType.CREATE -> state.openExisting(block.operation, previous)
                    command != null -> {
                        state.reset("action")
                        state.values.putAll(previous + ("action" to command))
                    }
                    else -> state.values.putAll(previous)
                }
            } else previous["token"]?.let { state.setField("token", it) }
            draft.initialized = true
        }
        setContent {
            val dark = when (IslandStore.theme(this)) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            val colors = if (dark) darkColorScheme(
                primary = Color(0xFF90D6C9),
                onPrimary = Color(0xFF003731),
                primaryContainer = Color(0xFF075049),
                onPrimaryContainer = Color(0xFFAAEFE2),
                secondaryContainer = Color(0xFF324B46),
                onSecondaryContainer = Color(0xFFD3E8E3),
                surface = Color(0xFF101715),
                onSurface = Color(0xFFE0ECE8),
                surfaceVariant = Color(0xFF34413E),
                onSurfaceVariant = Color(0xFFBECBC7),
            ) else lightColorScheme(
                primary = Color(0xFF005D56),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFACEFE2),
                onPrimaryContainer = Color(0xFF00201C),
                secondaryContainer = Color(0xFFDCEBE8),
                onSecondaryContainer = Color(0xFF152D29),
                surface = Color(0xFFF7FAF9),
                onSurface = Color(0xFF172120),
                surfaceVariant = Color(0xFFDEE8E5),
                onSurfaceVariant = Color(0xFF3D4946),
            )
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                    if (block.type == TaskerBlockType.CREATE || command != null) {
                        BuilderScreen(state, command, onSave = { save(it - "action") })
                    } else {
                        PluginForm(block, state, ::save)
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        draft.snapshot(this, outState)
        super.onSaveInstanceState(outState)
    }

    private fun save(configuration: IslandConfiguration) {
        // Only the OS-reported Tasker activity caller may receive the API token.
        if (callingPackage != "net.dinglisch.android.taskerm") {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        setResult(RESULT_OK, PluginProtocol.createConfigurationIntent(this, block, configuration + ("token" to IslandStore.token(this))))
        finish()
    }
}

@Composable
private fun PluginForm(block: TaskerBlock, state: BuilderState, save: (IslandConfiguration) -> Unit) {
    val event = block.type == TaskerBlockType.EVENT
    val values = state.values
    val rawKey = "json".takeIf { block == TaskerBlock.Json }
    var graphical by state::graphicalJson
    var error by remember { mutableStateOf("") }
    if (graphical) {
        BuilderScreen(state, freeMode = true, onSave = { configuration ->
            val result = mutableMapOf("json" to state.json(configuration).toString())
            configuration["token"]?.let { result["token"] = it }
            save(result)
        })
        return
    }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(androidx.compose.ui.res.stringResource(block.label), style = MaterialTheme.typography.headlineSmall)
        if (event) {
            Text(localizedText("Puste filtry pasują do każdego zdarzenia tego typu.", "Empty filters match every event of this type."))
            Text("%ti_kind · %ti_key · %ti_gesture · %ti_id · %ti_value · %ti_data")
        } else if (block.type == TaskerBlockType.QUERY || block.type == TaskerBlockType.STATE) {
            Text(if (block == TaskerBlock.Items) "%ti_items()" else "%ti_${block.operation}")
        }
        Text(localizedText("Token dostępu jest automatycznie zapisywany w konfiguracji Taskera.", "The access token is added automatically to this Tasker configuration."))
        if (event || block in setOf(TaskerBlock.Active, TaskerBlock.ActiveState, TaskerBlock.Items)) {
            Text(localizedText("Rodzaj", "Kind"))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (listOf("") + IslandEntries.kinds).forEach { kind ->
                    FilterChip(selected = values["kind"].orEmpty() == kind,
                        onClick = { state.setField("kind", kind) }, label = { Text(kind.ifBlank { "–" }) })
                }
            }
        }
        if (block == TaskerBlock.Dismiss || block == TaskerBlock.Timeout) Text(IslandBridge.essentials.description())
        val fields = buildList {
            if (event || block in setOf(TaskerBlock.Active, TaskerBlock.ActiveState))
                add("key" to localizedText("Klucz", "Key"))
            if (event) add("id" to localizedText("Identyfikator", "ID"))
            if (rawKey != null) add(rawKey to "JSON")
        }
        fields.forEach { (key, label) ->
            OutlinedTextField(values[key].orEmpty(), { state.setField(key, it) }, label = { Text(label) },
                minLines = if (key == rawKey) 5 else 1, singleLine = key != rawKey, modifier = Modifier.fillMaxWidth())
        }
        if (rawKey != null) {
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = {
                val authorizationToken = values["token"]
                runCatching {
                    state.importJson(values[rawKey].orEmpty().ifBlank { "{}" })
                    if (authorizationToken != null) state.setField("token", authorizationToken)
                    graphical = true
                }.onFailure { error = it.message.orEmpty() }
            }) { Text(localizedText("Otwórz kreator", "Open builder")) }
        }
        Button(onClick = { save(values.toMap()) }, enabled = rawKey == null || !values[rawKey].isNullOrBlank()) {
            Text(localizedText("Zapisz w Taskerze", "Save in Tasker"))
        }
    }
}
