package pl.nes0x.taskerislandintegration

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.island.sdk.HostGrantStore

abstract class MainActivityBase : ComponentActivity() {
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
            var palette by remember { mutableStateOf(IslandStore.palette(this)) }
            var customColor by remember { mutableStateOf(IslandStore.customPaletteColor(this)) }
            var reduceMotion by remember { mutableStateOf(IslandStore.reduceMotion(this)) }
            IslandTheme(theme, palette, customColor, reduceMotion = reduceMotion) {
                Surface {
                    ApplicationScreen(
                        theme, palette, customColor, builder.state, intent.getBooleanExtra(OPEN_INTEGRATION, false),
                        reduceMotion = reduceMotion,
                        onReduceMotionChange = { reduceMotion = it; IslandStore.setReduceMotion(this, it) },
                        onThemeChange = { theme = it; IslandStore.setTheme(this, it) },
                        onPaletteChange = { palette = it; IslandStore.setPalette(this, it) },
                        onCustomColorChange = {
                            customColor = it
                            palette = AppPalette.CUSTOM
                            IslandStore.setCustomPaletteColor(this, it)
                        },
                    )
                    if (!intent.getBooleanExtra(OPEN_INTEGRATION, false)) WhatsNewOnUpdate()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplicationScreen(
    theme: AppTheme, palette: AppPalette, customColor: String, builder: BuilderState, openIntegration: Boolean,
    reduceMotion: Boolean, onReduceMotionChange: (Boolean) -> Unit,
    onThemeChange: (AppTheme) -> Unit, onPaletteChange: (AppPalette) -> Unit, onCustomColorChange: (String) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(if (openIntegration) 2 else 0) }
    BackHandler(enabled = tab == 2 || tab == 1 && builder.step == 0) { tab = 0 }
    val sectionState = rememberSaveable { mutableStateOf(if (openIntegration) "api" else null) }
    val section = sectionState.value
    val nextSection = settingsSections.indexOfFirst { it.id == section } + 1
    Scaffold(
        modifier = when (tab) {
            0 -> Modifier.builderStepSwipe(null, 1, true) { tab = it }
            2 -> Modifier.builderStepSwipe(-1, nextSection.takeIf { it < settingsSections.size }, true) {
                if (it >= 0) sectionState.value = settingsSections[it].id
                else if (section != null) sectionState.value = null else tab = 1
            }
            else -> Modifier
        },
        topBar = {
            if (tab != 1) TopAppBar(
                title = { Text(if (tab == 0) "Tasker Island" else stringResource(R.string.main_tab_settings)) },
            )
        },
        contentWindowInsets = if (tab == 1) {
            ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        } else ScaffoldDefaults.contentWindowInsets,
        bottomBar = {
            if (tab != 1) DockedAppNavigation(selected = tab, onSelect = { tab = it })
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).appPageMotion(tab)) {
            when (tab) {
                0 -> IslandScreen(onCreate = { tab = 1 })
                1 -> BuilderScreen(builder, onBoundary = { tab = it })
                2 -> SettingsScreen(sectionState, theme, palette, customColor, reduceMotion, onReduceMotionChange,
                    onThemeChange, onPaletteChange, onCustomColorChange)
            }
        }
    }
}

@Composable
private fun DockedAppNavigation(selected: Int, onSelect: (Int) -> Unit) {
    val destinations = listOf(R.string.main_tab_island, R.string.main_tab_builder, R.string.main_tab_settings)
    val colors = MaterialTheme.colorScheme
    DockedNavigationSurface(Modifier.testTag("main_navigation")) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup().padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEachIndexed { index, label ->
                val active = selected == index
                val selection = appTabSelection(active)
                val textColor = lerp(colors.onSurfaceVariant, colors.onSecondaryContainer, selection)
                Column(
                    modifier = Modifier.weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(CircleShape)
                        .background(colors.secondaryContainer.copy(alpha = colors.secondaryContainer.alpha * selection))
                        .selectable(selected = active, onClick = { onSelect(index) }, role = Role.Tab)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides textColor) {
                        DestinationIcon(index)
                        Text(
                            stringResource(label),
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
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
        IslandEntries.kinds.flatMap { kind ->
            val occurrences = mutableMapOf<String, Int>()
            IslandStore.load(context, kind).map { entry ->
                val key = entry.stringValue("key")
                val occurrence = occurrences.getOrDefault(key, 0)
                occurrences[key] = occurrence + 1
                Triple("entry:$kind:$occurrence:$key", kind, entry)
            }
        }
    }
    var pending by remember { mutableStateOf<IslandConfiguration?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().testTag("saved_island_items"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "connection") {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(if (IslandBridge.connected) R.string.main_essentials_connected else R.string.main_connect_essentials),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    HostWarning()
                    val connection = currentConnection()
                    if (connection != Connection.CONNECTED) {
                        Text(connection.instructions(context))
                        EssentialsButton()
                    }
                }
            }
        }
        item(key = "create") {
            Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.plugin_open_builder))
            }
        }
        item(key = "separator") { HorizontalDivider() }
        if (items.isEmpty()) {
            item(key = "empty") {
                Column(appListItemMotion(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.main_saved_items_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.main_navigation_tip), style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            item(key = "count") {
                Text(
                    pluralStringResource(R.plurals.saved_items_count, items.size, items.size),
                    modifier = appListItemMotion(),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        itemsIndexed(items, key = { _, row -> row.first }) { index, (rowKey, kind, item) ->
            val title = item.stringValue("title").ifBlank { item.stringValue("text") }.ifBlank { item.stringValue("key") }
            Column(appListItemMotion(Modifier.fillMaxWidth().testTag(rowKey))) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    headlineContent = { Text(title) },
                    supportingContent = {
                        val type = modeLabelResource(kind)?.let(context::getString) ?: kind
                        val id = item.stringValue("key")
                        Text(if (title == id) type else "$type · $id")
                    },
                    trailingContent = {
                        TextButton(onClick = {
                            pending = mapOf("action" to "remove", "kind" to kind, "key" to item.stringValue("key"))
                        }) { Text(stringResource(R.string.main_remove)) }
                    },
                )
                if (IslandBridge.connected) VisibilityHelp(kind, item)
                else if (index < items.lastIndex) HorizontalDivider()
            }
        }
        if (items.isNotEmpty()) item(key = "clear") {
            TextButton(
                onClick = { pending = mapOf("action" to "clear") },
                modifier = appListItemMotion(),
            ) { Text(stringResource(R.string.main_remove_all_items)) }
        }
    }
    pending?.let { CommandDialog(it) { pending = null } }
}

private data class SettingsSection(val id: String, val title: Int, val description: Int, val icon: String)

private val settingsSections = listOf(
    SettingsSection("appearance", R.string.main_appearance, R.string.main_appearance_summary, "appearance"),
    SettingsSection("host", R.string.main_host, R.string.main_host_summary, "connected"),
    SettingsSection("api", R.string.main_api, R.string.main_api_summary, "key"),
    SettingsSection("diagnostics", R.string.main_diagnostics, R.string.main_diagnostics_summary, "query"),
    SettingsSection("updates", R.string.main_updates, R.string.main_updates_summary, "refresh"),
    SettingsSection("about", R.string.main_about, R.string.main_about_summary, "info"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    sectionState: androidx.compose.runtime.MutableState<String?>,
    theme: AppTheme, palette: AppPalette, customColor: String,
    reduceMotion: Boolean, onReduceMotionChange: (Boolean) -> Unit,
    onThemeChange: (AppTheme) -> Unit, onPaletteChange: (AppPalette) -> Unit, onCustomColorChange: (String) -> Unit,
) {
    val context = LocalContext.current
    var savedToken by remember { mutableStateOf(IslandStore.token(context)) }
    var tokenChange by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<IslandConfiguration?>(null) }
    var allowOpen by remember { mutableStateOf(IslandStore.allowOpen(context)) }
    var allowUnauthenticated by remember { mutableStateOf(IslandStore.allowUnauthenticatedAccess(context)) }
    var json by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }
    var section by sectionState
    BackHandler(enabled = section != null) { section = null }
    Column(
        Modifier.fillMaxSize().imePadding().appPageMotion(settingsSections.indexOfFirst { it.id == section } + 1)
            .verticalScroll(key(section) { rememberScrollState() }).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (section == null) {
            settingsSections.forEach { (id, title, description, icon) ->
                ListItem(
                    headlineContent = { Text(stringResource(title)) },
                    supportingContent = { Text(stringResource(description)) },
                    leadingContent = {
                        Box(
                            Modifier.size(36.dp).background(
                                MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.small,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (icon == "appearance" || icon == "info") {
                                BuilderIcon(icon, Modifier.size(22.dp))
                            } else PluginIcon(icon, Modifier.size(22.dp))
                        }
                    },
                    trailingContent = { Text("›", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.clickable { section = id },
                )
                HorizontalDivider()
            }
        } else {
            TextButton(onClick = { section = null }) { Text(stringResource(R.string.main_back_to_settings)) }
            Text(stringResource(settingsSections.first { it.id == section }.title), style = MaterialTheme.typography.headlineSmall)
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
            var chooseCustom by rememberSaveable { mutableStateOf(false) }
            val seed = pickerHexColor(customColor, allowAlpha = false) ?: AppPalette.FOREST.swatch
            Column(Modifier.appExpansionMotion(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.appearance_palette), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppPalette.entries.filter { it.isAvailable }.forEach { option ->
                        val swatch = when {
                            option == AppPalette.CUSTOM -> seed
                            option.swatch != Color.Unspecified -> option.swatch
                            else -> MaterialTheme.colorScheme.primary
                        }
                        FilterChip(
                            selected = palette == option,
                            onClick = { if (option == AppPalette.CUSTOM) chooseCustom = true else onPaletteChange(option) },
                            label = { Text(stringResource(option.label)) },
                            leadingIcon = { Box(Modifier.size(14.dp).background(swatch, CircleShape)) },
                        )
                    }
                }
                if (palette == AppPalette.CUSTOM) {
                    Text(stringResource(R.string.palette_custom_contrast),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.appearance_reduce_motion)) },
                supportingContent = { Text(stringResource(R.string.appearance_reduce_motion_description)) },
                trailingContent = { Switch(checked = reduceMotion, onCheckedChange = null) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.toggleable(value = reduceMotion, role = Role.Switch, onValueChange = onReduceMotionChange),
            )
            if (chooseCustom) CustomColorDialog(
                initial = seed, title = stringResource(R.string.color_custom), allowAlpha = false,
                onDismiss = { chooseCustom = false },
                onConfirm = { color -> onCustomColorChange(colorHex(color)); chooseCustom = false },
            )
        }
        if (section == "api") Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SwitchRow(stringResource(R.string.main_allow_open_app), allowOpen) {
                allowOpen = it
                IslandStore.setAllowOpen(context, it)
                IslandBridge.republish(context)
            }
            Text(stringResource(R.string.main_open_app_note), style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text(stringResource(R.string.main_api_token), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.main_api_token_description))
            ExpandablePanel(stringResource(R.string.manage_token)) {
                var token by remember(savedToken) { mutableStateOf(savedToken) }
                OutlinedTextField(token, { if (it.length <= 256) token = it },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.token_value)) }, shape = IslandInputShape)
                if (token != savedToken) {
                    Button(enabled = token.isNotBlank(), onClick = { tokenChange = token }) {
                        Text(stringResource(R.string.save_token))
                    }
                    TextButton(onClick = { token = savedToken }) { Text(stringResource(R.string.main_cancel)) }
                } else {
                    OutlinedButton(onClick = { tokenChange = "" }) { Text(stringResource(R.string.main_generate_token)) }
                }
            }
            SwitchRow(stringResource(R.string.main_allow_unauthenticated), allowUnauthenticated) {
                allowUnauthenticated = it
                IslandStore.setAllowUnauthenticatedAccess(context, it)
            }
            Text(stringResource(R.string.main_unauthenticated_warning), style = MaterialTheme.typography.bodySmall)
            tokenChange?.let { replacement ->
                AlertDialog(
                    onDismissRequest = { tokenChange = null },
                    title = { Text(stringResource(R.string.change_token)) },
                    text = { Text(stringResource(R.string.token_warning)) },
                    confirmButton = {
                        Button(onClick = {
                            if (replacement.isEmpty()) IslandStore.rotateToken(context) else IslandStore.setToken(context, replacement)
                            savedToken = IslandStore.token(context)
                            tokenChange = null
                        }) { Text(stringResource(R.string.inline_change_de2d4f3d)) }
                    },
                    dismissButton = { TextButton(onClick = { tokenChange = null }) { Text(stringResource(R.string.main_cancel)) } },
                )
            }
        }
        if (section == "host") HostAccessPanel()
        if (section == "diagnostics") ExpandablePanel(stringResource(R.string.main_manual_json_test), initiallyExpanded = true) {
            OutlinedTextField(json, { json = it; status = "" }, label = { Text(stringResource(R.string.main_paste_configuration)) }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth(), shape = IslandInputShape)
            Button(enabled = json.isNotBlank(), onClick = {
                pending = runCatching { parseConfiguration(context, json.trim().removePrefix("json:")) - "token" }.getOrNull()
                status = if (pending == null) context.getString(R.string.review_json) else ""
            }) { Text(stringResource(R.string.review_test)) }
            pending?.let { CommandDialog(it) { pending = null } }
            if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall)
        }
        if (section == "diagnostics") ExpandablePanel(stringResource(R.string.main_event_log)) {
            if (IslandBridge.log.isEmpty()) Text(stringResource(R.string.main_no_events), style = MaterialTheme.typography.bodySmall)
            IslandBridge.log.take(15).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (section == "updates") UpdatePanel()
        if (section == "about") {
            WhatsNewAboutButton()
            Text(stringResource(R.string.main_copyright))
            Text(stringResource(R.string.main_gpl_notice))
            Text("https://github.com/Nes0x/TaskerIslandIntegration")
            ExpandablePanel(stringResource(R.string.licenses)) {
                for (file in listOf("GPL-3.0.txt", "THIRD_PARTY_NOTICES.md")) {
                    val text = remember(context, file) { context.assets.open("licenses/$file").bufferedReader().use { it.readText() } }
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun HostWarning() {
    if (IslandBridge.essentials.publisher == Publisher.UNKNOWN) {
        Text(stringResource(R.string.essentials_unknown_publisher), color = MaterialTheme.colorScheme.error)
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FieldTitle(stringResource(if (info == null) R.string.main_no_active_connection else R.string.main_essentials_connected),
            listOfNotNull(IslandBridge.essentials.takeUnless { it.publisher == Publisher.ABSENT }?.description(context),
                info?.let { context.getString(R.string.main_connected_schema, it.hostSchema) }).joinToString("\n"))
        HostWarning()
        if (info != null) {
            Text(stringResource(if (info.supportsAttachments) R.string.main_host_supports_attachments else R.string.main_host_no_attachments),
                style = MaterialTheme.typography.bodySmall)
        }
        val connection = currentConnection()
        if (connection != Connection.CONNECTED) Text(connection.instructions(context))
        EssentialsButton()
        grants.forEach { (packageName, fingerprint) ->
            FieldTitle(packageName, context.getString(R.string.signature_detail, fingerprint))
            OutlinedButton(onClick = { revokePackage = packageName }) { Text(stringResource(R.string.main_revoke_access)) }
        }
    }

    revokePackage?.let { packageName ->
        AlertDialog(
            onDismissRequest = { revokePackage = null },
            title = { Text(stringResource(R.string.main_revoke_title)) },
            text = { Text("$packageName\n" + stringResource(R.string.main_revoke_body)) },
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
