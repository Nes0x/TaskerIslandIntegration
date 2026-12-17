package pl.nes0x.taskerislandintergration

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.island.sdk.HostGrantStore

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
            IslandTheme(theme) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplicationScreen(theme: AppTheme, builder: BuilderState, onThemeChange: (AppTheme) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val destinations = listOf(R.string.main_tab_island, R.string.main_tab_builder, R.string.main_tab_settings)
    BackHandler(enabled = tab == 1 && builder.step == 0) { tab = 0 }
    Scaffold(
        topBar = {
            if (tab != 1) TopAppBar(
                title = { Text(if (tab == 0) "Tasker Island" else stringResource(R.string.main_preferences)) },
            )
        },
        bottomBar = {
            if (tab != 1) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                destinations.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { DestinationIcon(index) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            when (tab) {
                0 -> IslandScreen(onCreate = { tab = 1 })
                1 -> Column(Modifier.fillMaxSize()) {
                    if (builder.step == 0) TextButton(onClick = { tab = 0 }, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(stringResource(R.string.main_back_to_island))
                    }
                    Box(Modifier.weight(1f)) { BuilderScreen(builder) }
                }
                2 -> SettingsScreen(theme, onThemeChange)
            }
        }
    }
}

@Composable
private fun DestinationIcon(index: Int) {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val unit = size.width / 24f
        val stroke = Stroke(width = 1.8f * unit)
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        when (index) {
            0 -> {
                drawRoundRect(tint, topLeft = point(2f, 7f),
                    size = androidx.compose.ui.geometry.Size(20f * unit, 10f * unit),
                    cornerRadius = CornerRadius(5f * unit), style = stroke)
                drawCircle(tint, radius = 1.5f * unit, center = point(7f, 12f))
                drawLine(tint, point(11f, 12f), point(17f, 12f), stroke.width)
            }
            1 -> {
                drawRoundRect(tint, topLeft = point(4f, 4f),
                    size = androidx.compose.ui.geometry.Size(16f * unit, 16f * unit),
                    cornerRadius = CornerRadius(3f * unit), style = stroke)
                drawLine(tint, point(8f, 12f), point(16f, 12f), stroke.width)
                drawLine(tint, point(12f, 8f), point(12f, 16f), stroke.width)
            }
            else -> {
                for ((y, x) in listOf(6f to 9f, 12f to 15f, 18f to 10f)) {
                    drawLine(tint, point(3f, y), point(21f, y), stroke.width)
                    drawCircle(tint, radius = 2.4f * unit, center = point(x, y))
                }
            }
        }
    }
}

@Composable
private fun IslandScreen(onCreate: () -> Unit) {
    val context = LocalContext.current
    val version = IslandBridge.version
    val items = remember(version) {
        IslandEntries.kinds.flatMap { kind -> IslandStore.load(context, kind).map { kind to it } }
    }
    var confirmClear by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(if (IslandBridge.connected) R.string.main_essentials_connected else R.string.main_connect_essentials),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(IslandBridge.essentials.description(context), style = MaterialTheme.typography.bodySmall)
                if (!IslandBridge.connected) {
                    Text(stringResource(R.string.main_essentials_setup))
                }
            }
        }
        Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.plugin_open_builder))
        }
        HorizontalDivider()
        Text(pluralStringResource(R.plurals.saved_items_count, items.size, items.size), style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty()) {
            Text(stringResource(R.string.main_saved_items_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items.forEach { (kind, item) ->
            key(kind, item.stringValue("key")) {
                val title = item.stringValue("title").ifBlank { item.stringValue("text") }.ifBlank { item.stringValue("key") }
                Column(Modifier.fillMaxWidth()) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                        headlineContent = { Text(title) },
                        supportingContent = { Text("${modeLabelResource(kind)?.let(context::getString) ?: kind} · ${item.stringValue("key")}") },
                        trailingContent = {
                            TextButton(onClick = {
                                IslandBridge.handle(context, mapOf("action" to "remove", "kind" to kind, "key" to item.stringValue("key")))
                            }) { Text(stringResource(R.string.main_remove)) }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
        if (items.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text(stringResource(R.string.main_remove_all_items)) }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.main_delete_items_title)) },
            text = { Text(stringResource(R.string.main_delete_items_body)) },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.main_cancel)) } },
            confirmButton = {
                Button(onClick = {
                    confirmClear = false
                    IslandBridge.handle(context, mapOf("action" to "clear"))
                }) { Text(stringResource(R.string.main_remove_all)) }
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
    var status by rememberSaveable { mutableStateOf("") }
    var section by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = section != null) { section = null }
    val sections = listOf(
        Triple("appearance", stringResource(R.string.main_appearance), stringResource(R.string.main_appearance_summary)),
        Triple("host", stringResource(R.string.main_host), stringResource(R.string.main_host_summary)),
        Triple("api", stringResource(R.string.main_api), stringResource(R.string.main_api_summary)),
        Triple("diagnostics", stringResource(R.string.main_diagnostics), stringResource(R.string.main_diagnostics_summary)),
        Triple("updates", stringResource(R.string.main_updates), stringResource(R.string.main_updates_summary)),
        Triple("about", stringResource(R.string.main_about), stringResource(R.string.main_about_summary)),
    )
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (section == null) {
            sections.forEach { (id, title, description) ->
                ListItem(
                    headlineContent = { Text(title) },
                    supportingContent = { Text(description) },
                    trailingContent = { Text("›", style = MaterialTheme.typography.headlineSmall) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.clickable { section = id },
                )
                HorizontalDivider()
            }
        } else {
            TextButton(onClick = { section = null }) { Text(stringResource(R.string.main_back_to_settings)) }
            Text(sections.first { it.first == section }.second, style = MaterialTheme.typography.headlineSmall)
        }
        if (section == "appearance") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.main_app_theme), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTheme.entries.forEach { option ->
                        FilterChip(selected = theme == option, onClick = { onThemeChange(option) }, label = { Text(stringResource(option.label)) })
                    }
                }
            }
        }
        if (section == "api") Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(token, {
                if (it.length <= 256) {
                    token = it
                    if (it.isNotBlank()) IslandStore.setToken(context, it)
                }
            },
                label = { Text(stringResource(R.string.main_api_token)) }, supportingText = { Text(stringResource(R.string.main_api_token_description)) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { token = IslandStore.rotateToken(context) }) {
                Text(stringResource(R.string.main_generate_token))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.main_allow_unauthenticated), Modifier.weight(1f))
                Switch(allowUnauthenticated, {
                    allowUnauthenticated = it
                    IslandStore.setAllowUnauthenticatedAccess(context, it)
                })
            }
            Text(stringResource(R.string.main_unauthenticated_warning), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.main_allow_open_app), Modifier.weight(1f))
                Switch(allowOpen, { allowOpen = it; IslandStore.setAllowOpen(context, it); IslandBridge.republish(context) })
            }
            Text(stringResource(R.string.main_open_app_note), style = MaterialTheme.typography.bodySmall)
        }
        if (section == "host") HostAccessPanel(initiallyExpanded = true)
        if (section == "diagnostics") ExpandablePanel(stringResource(R.string.main_manual_json_test), initiallyExpanded = true) {
            OutlinedTextField(json, { json = it }, label = { Text(stringResource(R.string.main_paste_configuration)) }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
            Button(enabled = json.isNotBlank(), onClick = {
                status = runCatching {
                    IslandBridge.handle(context, parseConfiguration(context, json.trim().removePrefix("json:")))
                    context.getString(if (IslandBridge.connected) R.string.main_sent_to_essentials else R.string.main_essentials_disconnected)
                }.getOrElse { context.getString(R.string.main_configuration_error, it.message.orEmpty()) }
            }) { Text(stringResource(R.string.main_send_test)) }
            if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall)
        }
        if (section == "diagnostics") ExpandablePanel(stringResource(R.string.main_event_log)) {
            if (IslandBridge.log.isEmpty()) Text(stringResource(R.string.main_no_events), style = MaterialTheme.typography.bodySmall)
            IslandBridge.log.take(15).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (section == "updates") UpdatePanel(initiallyExpanded = true)
        if (section == "about") ExpandablePanel(stringResource(R.string.main_licenses_source)) {
            Text(stringResource(R.string.main_copyright))
            Text(stringResource(R.string.main_gpl_notice))
            Text("https://github.com/Nes0x/TaskerIslandIntegration")
            val license = remember(context) { context.assets.open("licenses/GPL-3.0.txt").bufferedReader().use { it.readText() } }
            val thirdParty = remember(context) { context.assets.open("licenses/THIRD_PARTY_NOTICES.md").bufferedReader().use { it.readText() } }
            Text(license, style = MaterialTheme.typography.bodySmall)
            Text(thirdParty, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HostAccessPanel(initiallyExpanded: Boolean = false) {
    val context = LocalContext.current
    val grantStore = remember(context) { HostGrantStore(context) }
    val info = IslandBridge.previewHostInfo
    var grants by remember(info) { mutableStateOf(grantStore.granted()) }
    var revokePackage by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(grantStore) {
        grants = grantStore.granted()
        onPauseOrDispose {}
    }

    ExpandablePanel(stringResource(R.string.main_essentials_access), initiallyExpanded = initiallyExpanded) {
        Text(IslandBridge.essentials.description(context))
        Text(if (info == null) stringResource(R.string.main_no_active_connection) else stringResource(R.string.main_connected_schema, info.hostSchema))
        if (info != null) {
            Text(stringResource(if (info.supportsAttachments) R.string.main_host_supports_attachments else R.string.main_host_no_attachments),
                style = MaterialTheme.typography.bodySmall)
        }
        if (grants.isEmpty()) {
            Text(stringResource(R.string.main_approve_host), style = MaterialTheme.typography.bodySmall)
        }
        grants.forEach { (packageName, fingerprint) ->
            Text(packageName, style = MaterialTheme.typography.titleSmall)
            Text(fingerprint, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { revokePackage = packageName }) { Text(stringResource(R.string.main_revoke_access)) }
        }
    }

    revokePackage?.let { packageName ->
        AlertDialog(
            onDismissRequest = { revokePackage = null },
            title = { Text(stringResource(R.string.main_revoke_title)) },
            text = { Text(stringResource(R.string.main_revoke_body)) },
            confirmButton = {
                TextButton(onClick = {
                    IslandBridge.revokeHost(context, packageName)
                    grants = grantStore.granted()
                    revokePackage = null
                }) { Text(stringResource(R.string.main_revoke_access)) }
            },
            dismissButton = { TextButton(onClick = { revokePackage = null }) { Text(stringResource(R.string.main_cancel)) } },
        )
    }
}
