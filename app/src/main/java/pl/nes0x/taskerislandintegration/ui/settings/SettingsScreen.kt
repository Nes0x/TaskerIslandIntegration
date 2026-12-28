package pl.nes0x.taskerislandintegration.ui.settings

import pl.nes0x.taskerislandintegration.design.HostTextButton
import pl.nes0x.taskerislandintegration.design.HostOutlinedButton
import pl.nes0x.taskerislandintegration.design.HostActionTarget
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import pl.nes0x.taskerislandintegration.translation.TranslationSettingsSheet
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sameerasw.island.sdk.HostGrantStore
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.design.ConfirmationDialog
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.CommandDialog
import pl.nes0x.taskerislandintegration.builder.EssentialsButton
import pl.nes0x.taskerislandintegration.builder.currentConnection
import pl.nes0x.taskerislandintegration.design.AppPalette
import pl.nes0x.taskerislandintegration.design.AppTheme
import pl.nes0x.taskerislandintegration.design.BuilderIcon
import pl.nes0x.taskerislandintegration.design.CustomColorDialog
import pl.nes0x.taskerislandintegration.design.DesignIcon
import pl.nes0x.taskerislandintegration.design.ExpandablePanel
import pl.nes0x.taskerislandintegration.design.FieldTitle
import pl.nes0x.taskerislandintegration.design.IslandInputShape
import pl.nes0x.taskerislandintegration.design.SwitchRow
import pl.nes0x.taskerislandintegration.design.appExpansionMotion
import pl.nes0x.taskerislandintegration.design.appPageMotion
import pl.nes0x.taskerislandintegration.design.colorHex
import pl.nes0x.taskerislandintegration.design.pickerHexColor
import pl.nes0x.taskerislandintegration.host.Connection
import pl.nes0x.taskerislandintegration.host.Publisher
import pl.nes0x.taskerislandintegration.host.instructions
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.ui.WhatsNewAboutButton
import pl.nes0x.taskerislandintegration.updates.UpdatePanel

internal data class SettingsSection(val id: String, val title: Int, val description: Int, val icon: String)

internal val settingsSections = listOf(
    SettingsSection("appearance", R.string.main_appearance, R.string.main_appearance_summary, "appearance"),
    SettingsSection("host", R.string.main_host, R.string.main_host_summary, "connected"),
    SettingsSection("api", R.string.main_api, R.string.main_api_summary, "key"),
    SettingsSection("diagnostics", R.string.main_diagnostics, R.string.main_diagnostics_summary, "query"),
    SettingsSection("updates", R.string.main_updates, R.string.main_updates_summary, "refresh"),
    SettingsSection("about", R.string.main_about, R.string.main_about_summary, "info"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsScreen(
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
        // ListItem supplies its own vertical padding. Reserve extra spacing for detail forms.
        verticalArrangement = Arrangement.spacedBy(if (section == null) 0.dp else 12.dp),
    ) {
        if (section == null) {
            AppLanguagePicker()
            HorizontalDivider()
            var translations by rememberSaveable { mutableStateOf(false) }
            HostActionTarget(KitR.string.local_translation_title, descriptionRes = KitR.string.local_translation_summary) { target ->
                ListItem(
                    headlineContent = { Text(stringResource(KitR.string.local_translation_title)) },
                    supportingContent = { Text(stringResource(KitR.string.local_translation_summary)) },
                    leadingContent = {
                        Icon(painterResource(KitR.drawable.rounded_translate_24), null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.clickable { translations = true }.then(target),
                )
            }
            if (translations) TranslationSettingsSheet("tasker-island", "Nes0x/TaskerIslandIntegration") { translations = false }
            HorizontalDivider()
            settingsSections.forEach { (id, title, description, icon) ->
                HostActionTarget(title, descriptionRes = description) { target ->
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
                                } else DesignIcon(icon, Modifier.size(22.dp))
                            }
                        },
                        trailingContent = { Text("›", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.clickable { section = id }.then(target),
                    )
                }
                HorizontalDivider()
            }
        } else {
            HostTextButton(R.string.main_back_to_settings, onClick = { section = null })
            HostTranslatableText(settingsSections.first { it.id == section }.title, style = MaterialTheme.typography.headlineSmall)
        }
        if (section == "appearance") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HostTranslatableText(R.string.main_app_theme, style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTheme.entries.forEach { option ->
                        HostActionTarget(option.label) { target ->
                            FilterChip(modifier = target, selected = theme == option, onClick = { onThemeChange(option) },
                                label = { Text(stringResource(option.label)) })
                        }
                    }
                }
            }
            var chooseCustom by rememberSaveable { mutableStateOf(false) }
            val seed = pickerHexColor(customColor, allowAlpha = false) ?: AppPalette.FOREST.swatch
            Column(Modifier.appExpansionMotion(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HostTranslatableText(R.string.appearance_palette, style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppPalette.entries.filter { it.isAvailable }.forEach { option ->
                        val swatch = when {
                            option == AppPalette.CUSTOM -> seed
                            option.swatch != Color.Unspecified -> option.swatch
                            else -> MaterialTheme.colorScheme.primary
                        }
                        HostActionTarget(option.label) { target ->
                            FilterChip(
                                modifier = target,
                                selected = palette == option,
                                onClick = { if (option == AppPalette.CUSTOM) chooseCustom = true else onPaletteChange(option) },
                                label = { Text(stringResource(option.label)) },
                                leadingIcon = { Box(Modifier.size(14.dp).background(swatch, CircleShape)) },
                            )
                        }
                    }
                }
                if (palette == AppPalette.CUSTOM) {
                    HostTranslatableText(R.string.palette_custom_contrast,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HostActionTarget(R.string.appearance_reduce_motion, descriptionRes = R.string.appearance_reduce_motion_description) { target ->
                ListItem(
                    headlineContent = { Text(stringResource(R.string.appearance_reduce_motion)) },
                    supportingContent = { Text(stringResource(R.string.appearance_reduce_motion_description)) },
                    trailingContent = { Switch(checked = reduceMotion, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.toggleable(value = reduceMotion, role = Role.Switch, onValueChange = onReduceMotionChange).then(target),
                )
            }
            if (chooseCustom) CustomColorDialog(
                initial = seed, title = stringResource(KitR.string.color_custom), allowAlpha = false,
                onDismiss = { chooseCustom = false },
                onConfirm = { color -> onCustomColorChange(colorHex(color)); chooseCustom = false },
            )
        }
        if (section == "api") Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SwitchRow(R.string.main_allow_open_app, allowOpen) {
                allowOpen = it
                IslandStore.setAllowOpen(context, it)
                IslandBridge.republish(context)
            }
            HostTranslatableText(R.string.main_open_app_note, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            HostTranslatableText(R.string.main_api_token, style = MaterialTheme.typography.titleMedium)
            HostTranslatableText(R.string.main_api_token_description)
            ExpandablePanel(stringResource(R.string.manage_token), labelRes = R.string.manage_token) {
                var token by remember(savedToken) { mutableStateOf(savedToken) }
                OutlinedTextField(token, { if (it.length <= 256) token = it },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { HostTranslatableText(R.string.token_value) }, shape = IslandInputShape)
                if (token != savedToken) {
                    HostActionTarget(R.string.save_token) { target ->
                        Button(modifier = target, enabled = token.isNotBlank(), onClick = { tokenChange = token }) { Text(stringResource(R.string.save_token)) }
                    }
                    HostTextButton(KitR.string.main_cancel, onClick = { token = savedToken })
                } else {
                    HostOutlinedButton(R.string.main_generate_token, onClick = { tokenChange = "" })
                }
            }
            SwitchRow(R.string.main_allow_unauthenticated, allowUnauthenticated) {
                allowUnauthenticated = it
                IslandStore.setAllowUnauthenticatedAccess(context, it)
            }
            HostTranslatableText(R.string.main_unauthenticated_warning, style = MaterialTheme.typography.bodySmall)
            tokenChange?.let { replacement ->
                ConfirmationDialog(
                    title = R.string.change_token,
                    message = R.string.token_warning,
                    confirmLabel = R.string.inline_change_de2d4f3d,
                    onDismiss = { tokenChange = null },
                ) {
                    if (replacement.isEmpty()) IslandStore.rotateToken(context) else IslandStore.setToken(context, replacement)
                    savedToken = IslandStore.token(context)
                    tokenChange = null
                }
            }
        }
        if (section == "host") HostAccessPanel()
        if (section == "diagnostics") ExpandablePanel(stringResource(R.string.main_manual_json_test), initiallyExpanded = true) {
            OutlinedTextField(json, { json = it; status = "" }, label = { HostTranslatableText(R.string.main_paste_configuration) }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth(), shape = IslandInputShape)
            HostActionTarget(R.string.review_test) { target ->
                Button(modifier = target, enabled = json.isNotBlank(), onClick = {
                    pending = runCatching { parseConfiguration(context, json.trim().removePrefix("json:")) - "token" }.getOrNull()
                    status = if (pending == null) context.getString(R.string.review_json) else ""
                }) { Text(stringResource(R.string.review_test)) }
            }
            pending?.let { CommandDialog(it) { pending = null } }
            if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall)
        }
        if (section == "diagnostics") ExpandablePanel(stringResource(R.string.main_event_log), labelRes = R.string.main_event_log) {
            if (IslandBridge.log.isEmpty()) HostTranslatableText(R.string.main_no_events, style = MaterialTheme.typography.bodySmall)
            IslandBridge.log.take(15).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (section == "updates") UpdatePanel()
        if (section == "about") {
            WhatsNewAboutButton()
            HostTranslatableText(R.string.main_copyright)
            HostTranslatableText(R.string.main_gpl_notice)
            HostTranslatableText(R.string.project_url)
            ExpandablePanel(stringResource(R.string.licenses), labelRes = R.string.licenses) {
                for (file in listOf("GPL-3.0.txt", "THIRD_PARTY_NOTICES.md")) {
                    val text = remember(context, file) { context.assets.open("licenses/$file").bufferedReader().use { it.readText() } }
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
internal fun HostWarning() {
    if (IslandBridge.essentials.publisher == Publisher.UNKNOWN) {
        HostTranslatableText(R.string.essentials_unknown_publisher, color = MaterialTheme.colorScheme.error)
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
            HostOutlinedButton(R.string.main_revoke_access, onClick = { revokePackage = packageName })
        }
    }

    revokePackage?.let { packageName ->
        ConfirmationDialog(
            title = R.string.main_revoke_title,
            message = R.string.main_revoke_body,
            messagePrefix = "$packageName\n",
            confirmLabel = R.string.main_revoke_access,
            onDismiss = { revokePackage = null },
        ) {
            IslandBridge.revokeHost(context, packageName)
            grants = grantStore.granted()
            revokePackage = null
        }
    }
}
