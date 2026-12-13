package pl.nes0x.taskerislandintergration

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.island.sdk.HostGrantStore

enum class AppTheme(private val polishLabel: String, private val englishLabel: String) {
    SYSTEM("Systemowy", "System"),
    LIGHT("Jasny", "Light"),
    DARK("Ciemny", "Dark");

    val label get() = localizedText(polishLabel, englishLabel)
}

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        IslandBridge.refreshHost(this)
    }

    private val builder by viewModels<BuilderViewModel>()

    override fun onSaveInstanceState(outState: Bundle) {
        builder.snapshot(this, outState)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandBridge.refreshHost(this)
        if (!builder.initialized) {
            builder.restore(this, savedInstanceState)
            builder.initialized = true
        }
        enableEdgeToEdge()
        setContent {
            var theme by remember { mutableStateOf(IslandStore.theme(this)) }
            val dark = when (theme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = if (dark) islandDarkColors else islandLightColors) {
                Surface {
                    ApplicationScreen(theme, builder.state) {
                        theme = it
                        IslandStore.setTheme(this, it)
                    }
                }
            }
        }
    }
}

private val islandLightColors = lightColorScheme(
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

private val islandDarkColors = darkColorScheme(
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
)

private val destinations get() = listOf(localizedText("Wyspa", "Island"), localizedText("Kreator", "Builder"), localizedText("Ustawienia", "Settings"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplicationScreen(theme: AppTheme, builder: BuilderState, onThemeChange: (AppTheme) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("Tasker Island Integration") })
                PrimaryTabRow(selectedTabIndex = tab) {
                    destinations.forEachIndexed { index, label ->
                        Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            when (tab) {
                0 -> IslandScreen(onCreate = { tab = 1 })
                1 -> BuilderScreen(builder)
                2 -> SettingsScreen(theme, onThemeChange)
            }
        }
    }
}

@Composable
private fun IslandScreen(onCreate: () -> Unit) {
    val context = LocalContext.current
    val version = IslandBridge.version
    val items = remember(version) {
        listOf("item", "brief", "attach", "option").flatMap { kind -> IslandStore.load(context, kind).map { kind to it } }
    }
    var confirmClear by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (IslandBridge.connected) localizedText("Essentials połączone", "Essentials connected") else localizedText("Połącz z Essentials", "Connect to Essentials"),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(IslandBridge.essentials.description(), style = MaterialTheme.typography.bodySmall)
                if (!IslandBridge.connected) {
                    Text(localizedText("W Essentials otwórz Island → Island apps, włącz Tasker Island Integration i zatwierdź dostęp.", "In Essentials, open Island → Island apps, enable Tasker Island Integration and approve access."))
                }
                Button(onClick = onCreate) { Text(localizedText("Otwórz kreator", "Open builder")) }
            }
        }
        Text(localizedText("Zapisane elementy (${items.size})", "Saved items (${items.size})"), style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty()) {
            Text(localizedText("Element pojawi się tutaj, gdy wyślesz go z kreatora lub Taskera.", "Items appear here when you send them from the builder or Tasker."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items.forEach { (kind, item) ->
            key(kind, item.stringValue("key")) {
                val title = item.stringValue("title").ifBlank { item.stringValue("text") }.ifBlank { item.stringValue("key") }
                OutlinedCard(Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = { Text(title) },
                        supportingContent = { Text("${modeLabel(kind)} · ${item.stringValue("key")}") },
                        trailingContent = {
                            TextButton(onClick = {
                                IslandBridge.handle(context, mapOf("action" to "remove", "kind" to kind, "key" to item.stringValue("key")))
                            }) { Text(localizedText("Usuń", "Remove")) }
                        },
                    )
                }
            }
        }
        if (items.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text(localizedText("Usuń wszystkie elementy", "Remove all items")) }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(localizedText("Usunąć zapisane elementy?", "Delete saved items?")) },
            text = { Text(localizedText("Usunie wszystkie pigułki, karty Brief, dodatki i przełączniki Tasker Island Integration.", "This removes all Tasker Island Integration pills, Brief cards, attachments and switches.")) },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(localizedText("Anuluj", "Cancel")) } },
            confirmButton = {
                Button(onClick = {
                    confirmClear = false
                    IslandBridge.handle(context, mapOf("action" to "clear"))
                }) { Text(localizedText("Usuń wszystkie", "Remove all")) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(theme: AppTheme, onThemeChange: (AppTheme) -> Unit) {
    val context = LocalContext.current
    var token by remember { mutableStateOf(IslandStore.token(context)) }
    var allowOpen by remember { mutableStateOf(IslandStore.allowOpen(context)) }
    var allowUnauthenticated by remember { mutableStateOf(IslandStore.allowUnauthenticatedAccess(context)) }
    var json by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(localizedText("Motyw aplikacji", "App theme"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTheme.entries.forEach { option ->
                        FilterChip(selected = theme == option, onClick = { onThemeChange(option) }, label = { Text(option.label) })
                    }
                }
            }
        }
        ExpandablePanel(localizedText("Dostęp i integracja", "Access and integration")) {
            OutlinedTextField(token, {
                if (it.length <= 256) {
                    token = it
                    if (it.isNotBlank()) IslandStore.setToken(context, it)
                }
            },
                label = { Text(localizedText("Token API", "API token")) }, supportingText = { Text(localizedText("Generowany automatycznie. Dodaj go do intencji Send Intent; konfiguracje wtyczki Taskera otrzymują go automatycznie. Zmiana tokenu unieważnia zapisane akcje.", "Generated automatically. Include it in Send Intent; Tasker plugin configurations receive it automatically. Rotating it invalidates saved actions.")) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { token = IslandStore.rotateToken(context) }) {
                Text(localizedText("Wygeneruj nowy token", "Generate a new token"))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(localizedText("Zezwalaj na niezaufane intencje bez tokenu", "Allow unauthenticated API intents"), Modifier.weight(1f))
                Switch(allowUnauthenticated, {
                    allowUnauthenticated = it
                    IslandStore.setAllowUnauthenticatedAccess(context, it)
                })
            }
            Text(localizedText("Domyślnie wyłączone. Tryb otwarty pozwala każdej aplikacji wysyłać polecenia i odczytywać dane callbacków. Publiczną akcję TAPPED można podszyć również w trybie zamkniętym.", "Disabled by default. Open mode lets any app send commands and read callback data. The public TAPPED action can still be spoofed in secure mode."), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(localizedText("Zezwalaj wyspie otwierać aplikację", "Allow the island to open the app"), Modifier.weight(1f))
                Switch(allowOpen, { allowOpen = it; IslandStore.setAllowOpen(context, it); IslandBridge.republish(context) })
            }
            Text(localizedText("Dotyczy akcji open_app.", "Applies to open_app."), style = MaterialTheme.typography.bodySmall)
        }
        HostAccessPanel()
        ExpandablePanel(localizedText("Ręczny test JSON", "Manual JSON test")) {
            OutlinedTextField(json, { json = it }, label = { Text(localizedText("Wklej konfigurację", "Paste configuration")) }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
            Button(enabled = json.isNotBlank(), onClick = {
                status = runCatching {
                    IslandBridge.handle(context, parseConfiguration(json.trim().removePrefix("json:")))
                    if (IslandBridge.connected) localizedText("Przekazano do Essentials.", "Sent to Essentials.") else localizedText("Essentials jest rozłączone.", "Essentials is disconnected.")
                }.getOrElse { localizedText("Błąd konfiguracji: ${it.message}", "Configuration error: ${it.message}") }
            }) { Text(localizedText("Wyślij test", "Send test")) }
            if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall)
        }
        ExpandablePanel(localizedText("Dziennik zdarzeń", "Event log")) {
            if (IslandBridge.log.isEmpty()) Text(localizedText("Brak zdarzeń.", "No events."), style = MaterialTheme.typography.bodySmall)
            IslandBridge.log.take(15).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() }
        version?.let { Text("Tasker Island Integration $it", style = MaterialTheme.typography.bodySmall) }
        ExpandablePanel(localizedText("Licencje i kod źródłowy", "Licenses and source")) {
            Text("Copyright (c) 2026 Nes0x · GNU GPL v3")
            Text(localizedText("Bez gwarancji. Możesz rozpowszechniać i modyfikować program na warunkach GPLv3.", "No warranty. You may redistribute and modify this program under GPLv3."))
            Text("https://github.com/Nes0x/TaskerIslandIntegration")
            val license = remember(context) { context.assets.open("licenses/GPL-3.0.txt").bufferedReader().use { it.readText() } }
            val thirdParty = remember(context) { context.assets.open("licenses/THIRD_PARTY_NOTICES.md").bufferedReader().use { it.readText() } }
            Text(license, style = MaterialTheme.typography.bodySmall)
            Text(thirdParty, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HostAccessPanel() {
    val context = LocalContext.current
    val grantStore = remember(context) { HostGrantStore(context) }
    val info = IslandBridge.previewHostInfo
    var grants by remember(info) { mutableStateOf(grantStore.granted()) }
    var revokePackage by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(grantStore) {
        grants = grantStore.granted()
        onPauseOrDispose {}
    }

    ExpandablePanel(localizedText("Dostęp Essentials do Wyspy", "Essentials island access")) {
        Text(IslandBridge.essentials.description())
        Text(if (info == null) localizedText("Brak aktywnego połączenia.", "No active connection.") else localizedText("Połączono z Essentials · SDK ${info.hostSchema}", "Connected to Essentials · SDK ${info.hostSchema}"))
        if (info != null) {
            Text(if (info.supportsAttachments) localizedText("Host obsługuje dodatki audio.", "The host supports audio attachments.") else localizedText("Host nie obsługuje dodatków audio.", "The host does not support audio attachments."),
                style = MaterialTheme.typography.bodySmall)
        }
        if (grants.isEmpty()) {
            Text(localizedText("Zatwierdź Tasker Island Integration na liście aplikacji Wyspy w Essentials.", "Approve Tasker Island Integration in the Essentials island app list."), style = MaterialTheme.typography.bodySmall)
        }
        grants.forEach { (packageName, fingerprint) ->
            Text(packageName, style = MaterialTheme.typography.titleSmall)
            Text(fingerprint, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { revokePackage = packageName }) { Text(localizedText("Cofnij dostęp", "Revoke access")) }
        }
    }

    revokePackage?.let { packageName ->
        AlertDialog(
            onDismissRequest = { revokePackage = null },
            title = { Text(localizedText("Cofnąć dostęp Essentials?", "Revoke Essentials access?")) },
            text = { Text(localizedText("Treści Tasker Island Integration znikną z Wyspy. Aby przywrócić dostęp, włącz ponownie Tasker Island Integration w Essentials i zatwierdź połączenie.", "Tasker Island Integration content will disappear from the island. To restore access, enable Tasker Island Integration in Essentials again and approve the connection.")) },
            confirmButton = {
                TextButton(onClick = {
                    IslandBridge.revokeHost(context, packageName)
                    grants = grantStore.granted()
                    revokePackage = null
                }) { Text(localizedText("Cofnij dostęp", "Revoke access")) }
            },
            dismissButton = { TextButton(onClick = { revokePackage = null }) { Text(localizedText("Anuluj", "Cancel")) } },
        )
    }
}
