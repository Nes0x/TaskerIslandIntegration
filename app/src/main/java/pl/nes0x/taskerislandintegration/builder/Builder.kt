package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.launch

private val builderSteps = listOf(R.string.inline_basics_779f6fda, R.string.inline_options_783f05fb, R.string.inline_export_b1c93ae4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(builderState: BuilderState, onSave: ((IslandConfiguration) -> Unit)? = null) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dialog by builderState::dialog
    val rules = builderState.rules()
    val draft = rules.payload()
    val host = IslandBridge.essentials
    val configuration = if (builderState.mode == "item" && !builderState.portable) host.compatible(draft) else draft
    val errors = builderState.errors(context, rules)
    val overlongFields = rules.overlongFields()
    val hasVariables = configuration.values.any { it.dynamic() }
    val supportsCurrentItem = builderState.mode != "attach" || IslandBridge.previewHostInfo?.supportsAttachments == true
    val configurationJson by lazy(LazyThreadSafetyMode.NONE) { builderState.json(configuration) }
    val compact by lazy(LazyThreadSafetyMode.NONE) { configurationJson.toString().replace("\\/", "/") }
    val canExport = errors.isEmpty() && builderState.unsupported.isEmpty()
    val steps = if (builderState.mode == "action") listOf(0, 2) else listOf(0, 1, 2)
    val previousStep = steps.getOrNull(steps.indexOf(builderState.step) - 1)
    val nextStep = steps.getOrNull(steps.indexOf(builderState.step) + 1)
    val stepPosition = steps.indexOf(builderState.step).coerceAtLeast(0)
    val nextLabel = when (nextStep) {
        1 -> context.getString(R.string.inline_next_options_3f640b78)
        2 -> context.getString(R.string.inline_next_export_040f0665)
        else -> if (onSave != null) context.getString(R.string.inline_save_in_tasker_c1017bcf) else context.getString(R.string.inline_copy_for_tasker_6c1fd501)
    }
    val scroll = rememberScrollState()

    fun notify(message: String) {
        snackbars.currentSnackbarData?.dismiss()
        scope.launch { snackbars.showSnackbar(message) }
    }

    fun goTo(step: Int) {
        builderState.step = step
        scope.launch { scroll.scrollTo(0) }
    }

    // The same step history applies to the standalone builder and Tasker plugin.
    // On the first step, leave Back to the surrounding activity/screen.
    BackHandler(enabled = previousStep != null && dialog.isEmpty()) {
        previousStep?.let(::goTo)
    }

    fun copy(extra: Boolean) {
        val text = if (extra) "json:$compact" else configurationJson.toString(2).replace("\\/", "/")
        scope.launch {
            if (text.length > MAX_TASKER_RESULT_BYTES / 2) {
                notify(context.getString(R.string.tasker_size_reduce))
                return@launch
            }
            try {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Tasker Island Integration", text)))
            } catch (_: android.os.TransactionTooLargeException) {
                notify(context.getString(R.string.tasker_size_reduce))
                return@launch
            }
            notify(if (extra) context.getString(R.string.inline_tasker_extra_copied_7bd412db) else context.getString(R.string.inline_json_copied_4e2e2521))
        }
    }

    var reviewing by remember { mutableStateOf(false) }
    if (reviewing) {
        if (hasVariables || !supportsCurrentItem) {
            if (supportsCurrentItem && hasVariables && configuration.canSendLiteralPreview() &&
                remember(context, configuration) { runCatching { IslandCommand.parse(context, configuration) }.isSuccess }
            ) {
                CommandDialog(configuration, literalPreviewMode = builderState.mode) { reviewing = false }
            } else {
                BuilderPreviewOnlyDialog(
                    builderState.mode, configuration, hasVariables,
                    close = { reviewing = false },
                )
            }
        } else {
            CommandDialog(configuration) { reviewing = false }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = {
            // The footer owns the remaining keyboard space; Scaffold already reserves its full height.
            Surface(
                modifier = Modifier.imePadding(),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (builderState.step == 2) {
                        ReviewBeforeAddingButton(enabled = canExport) { reviewing = true }
                        Spacer(Modifier.height(6.dp))
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (previousStep != null) TextButton(onClick = { goTo(previousStep) }) { Text(context.getString(R.string.inline_back_bd6aff21)) }
                        Button(
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            enabled = builderState.step != 2 || canExport,
                            onClick = {
                                when {
                                    nextStep != null -> goTo(nextStep)
                                    onSave != null -> onSave(configuration)
                                    else -> copy(extra = true)
                                }
                            },
                        ) { Text(nextLabel) }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val progress = context.getString(R.string.inline_step_1_s_of_2_s_3_s_fcf6c614,
                    stepPosition + 1, steps.size, context.getString(builderSteps[builderState.step]))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    steps.forEach { step ->
                        val selected = builderState.step == step
                        if (selected) FilledTonalButton(
                            onClick = { goTo(step) },
                            modifier = Modifier.weight(1f).semantics { stateDescription = progress },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { Text(context.getString(builderSteps[step]), style = MaterialTheme.typography.labelMedium) }
                        else TextButton(
                            onClick = { goTo(step) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { Text(context.getString(builderSteps[step]), style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(if (builderState.step == 2) 16.dp else 24.dp),
            ) {
                if (builderState.step == 2 && builderState.mode == "attach" && IslandBridge.previewHostInfo?.supportsAttachments != true) {
                    if (IslandBridge.connected) Text(stringResource(R.string.help_unsupported))
                    else {
                        Text(currentConnection().instructions(context))
                        EssentialsButton()
                    }
                }
                if (!builderState.portable && !host.extended && builderState.mode == "item" && draft.keys.any { it in extendedFields }) {
                    Text(context.getString(R.string.inline_export_and_test_skip_unsuppo_911281cb))
                }
                if (builderState.unsupported.isNotEmpty()) {
                    Text(context.getString(R.string.inline_unsupported_fields_8f387403) + " · " + builderState.unsupported.joinToString())
                    if (builderState.rejectedSource != null) {
                        TextButton(onClick = { dialog = "import" }) { Text(context.getString(R.string.inline_correct_json_03f12043)) }
                    } else {
                        TextButton(onClick = builderState::acknowledgeUnknown) { Text(context.getString(R.string.inline_skip_these_fields_46bfbaba)) }
                    }
                }
                errors.distinct().forEach { error ->
                    val field = rules.fields.values.firstOrNull {
                        error == context.getString(R.string.inline_check_field_1_s_7c59a4e9, it.key)
                    }
                    val basic = field in rules.schema.basic
                    if (field != null && field.key in overlongFields && basic && builderState.step == 0) return@forEach
                    if (field?.key == "action" && draft["action"].isNullOrBlank()) return@forEach
                    val message = if (field == null) error else {
                        val group = if (basic) builderSteps[0] else rules.schema.groups.first { field in it.fields }.title
                        val label = context.getString(field.label)
                        val reason = rules.characterLimit(field.key)?.takeIf { field.key in overlongFields }?.let {
                            context.getString(R.string.inline_field_too_long, it)
                        } ?: context.getString(R.string.inline_check_field_1_s_7c59a4e9, label)
                        if (field.key in overlongFields) "${context.getString(group)} · $label · $reason"
                        else "${context.getString(group)} · $reason"
                    }
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
                when (builderState.step) {
                    0 -> BuilderBasics(builderState, rules, onSelect = { dialog = it })
                    1 -> BuilderOptions(builderState, rules)
                    2 -> BuilderExport(builderState, rules, configuration, configurationJson.toString(2), canExport, onSave != null) {
                        copy(extra = false)
                    }
                }
                if (builderState.step != 2 && builderState.mode != "action") {
                    ExpandablePanel(context.getString(R.string.inline_live_preview_approximate_bcee1a01), icon = "peek", card = true) {
                        ComponentPreview(builderState.mode, configuration, true)
                    }
                }
            }
        }
    }

    if (dialog.startsWith("mode/")) AlertDialog(
        onDismissRequest = { dialog = "" },
        title = { Text(context.getString(R.string.inline_change_type_76b6f152)) },
        text = { Text(context.getString(R.string.inline_unsaved_changes_will_be_lost_b7b9e089)) },
        confirmButton = { Button(onClick = { builderState.reset(dialog.substringAfter("/")); dialog = "" }) {
            Text(context.getString(R.string.inline_change_de2d4f3d))
        } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text(context.getString(R.string.inline_cancel_369629f8)) } },
    )
    var profileOffer by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    var exportProfile by rememberSaveable { mutableStateOf<TaskerProfile?>(null) }
    profileOffer?.let { profile ->
        AlertDialog(
            onDismissRequest = { profileOffer = null },
            title = { Text(stringResource(R.string.profile_offer_title)) },
            text = { Text(stringResource(R.string.profile_offer_description)) },
            confirmButton = {
                TextButton(onClick = {
                    profileOffer = null
                    exportProfile = profile
                }) { Text(stringResource(R.string.profile_offer_save)) }
            },
            dismissButton = {
                TextButton(onClick = { profileOffer = null }) { Text(stringResource(R.string.profile_offer_skip)) }
            },
        )
    }
    exportProfile?.let { profile ->
        TaskerProfileSaveDialog(profile, close = { exportProfile = null }, onResult = { notify(context.getString(it)) })
    }

    when (dialog) {
        "library" -> LibraryDialog(builderState) { dialog = "" }
        "import" -> JsonDialog(builderState) { builderState.editingJson = null; dialog = "" }
        "templates" -> TemplateDialog(builderState.mode, onDismiss = { dialog = "" }) { json, profile ->
            builderState.load(context, json).also { result ->
                if (!result.startsWith(context.getString(R.string.inline_invalid_json_959b6058))) {
                    dialog = ""
                    goTo(0)
                    if (builderState.unsupported.isNotEmpty()) notify(result)
                    else profileOffer = profile
                }
            }
        }
        "reset" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(stringResource(R.string.inline_clear_the_form_a14da88f)) },
            text = { Text(stringResource(R.string.inline_this_will_discard_the_values_00fc9f66)) },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text(stringResource(R.string.main_cancel)) } },
            confirmButton = {
                Button(onClick = {
                    builderState.reset(builderState.mode)
                    dialog = ""
                }) { Text(stringResource(R.string.inline_clear_7c4091b8)) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuilderBasics(builderState: BuilderState, rules: BuilderRules, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    BuilderGroupSurface {
        FieldTitle(stringResource(R.string.inline_what_would_you_like_to_creat_0fafd524), stringResource(R.string.inline_fields_accept_tasker_variabl_9c6e5bab))
        var showModes by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { showModes = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                BuilderIcon(builderState.mode)
                Spacer(Modifier.width(12.dp))
                Text(modeLabelResource(builderState.mode)?.let(context::getString) ?: builderState.mode, Modifier.weight(1f))
                Text("⌄")
            }
            DropdownMenu(expanded = showModes, onDismissRequest = { showModes = false }) {
                MODES.forEach { (identifier, name) ->
                    DropdownMenuItem(
                        text = { Text(context.getString(name)) },
                        leadingIcon = { BuilderIcon(identifier) },
                        onClick = {
                            showModes = false
                            if (identifier != builderState.mode) {
                                if (builderState.draft().isEmpty()) builderState.reset(identifier) else onSelect("mode/$identifier")
                            }
                        },
                    )
                }
            }
        }
        Text(modeDescription(builderState.mode), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { onSelect("templates") }, modifier = Modifier.fillMaxWidth()) {
            PluginIcon("items", Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(context.getString(R.string.inline_start_with_a_template_db97a523))
        }
        ExpandablePanel(context.getString(R.string.inline_more_ways_to_start_025aa8ea), showDivider = false) {
            OutlinedButton(onClick = { onSelect("library") }, modifier = Modifier.fillMaxWidth()) {
                Text(context.getString(R.string.inline_library_7fbb546c))
            }
            OutlinedButton(onClick = { onSelect("import") }, modifier = Modifier.fillMaxWidth()) {
                Text(context.getString(R.string.inline_import_json_8fd15d8a))
            }
        }
    }
    BuilderGroupSurface {
        Text(stringResource(R.string.builder_content_section), style = MaterialTheme.typography.titleSmall)
        rules.schema.basic.filter { rules.visibleInForm(it.key) }.forEach { field ->
            key(builderState.mode, field.key) { FieldEditor(field, builderState, rules, quick = true) }
        }
    }
    if (rules.inputKeys.any { it != "kind" && it != "token" }) {
        TextButton(onClick = { onSelect("reset") }) { Text(context.getString(R.string.inline_clear_form_54b7be48)) }
    }
}

@Composable
private fun BuilderGroupSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
    }
}

@Composable
private fun BuilderOptions(builderState: BuilderState, rules: BuilderRules) {
    val context = LocalContext.current
    val draft = builderState.values
    val switches = when (builderState.mode) {
        "item" -> listOf("expanded", "compact_visible", "line_visible", "peek", "expand")
        "brief" -> listOf("page")
        else -> emptyList()
    }
    if (switches.isNotEmpty()) BuilderGroupSurface {
        Text(stringResource(R.string.builder_visibility_section), style = MaterialTheme.typography.titleSmall)
        switches.forEach { field ->
            // Expansion suppresses peek in the payload, not the choice in the editor.
            val canChooseLine = field == "peek" && !draft.isDisabled("line_visible")
            if (canChooseLine || rules.visibleInForm(field)) {
                key(field) { FieldEditor(rules.fields.getValue(field), builderState, rules, showFieldIcon = false) }
            }
        }
        if (builderState.mode == "item") {
            if (rules.surface && !draft.isDisabled("line_visible")) BuilderHint(R.string.after_send_choose_one)
            afterSendLineHint(draft)?.let { BuilderHint(it) }
        }
        visibilityConflict(builderState.mode, draft)?.let { BuilderHint(it) }
    }
    if (!openingAllowed() && builderState.requestsAppOpening(rules.payload())) {
        BuilderHint(R.string.inline_open_app_falls_back_to_callb_cbf1e6f1)
        IntegrationButton()
    }
    val groups = rules.schema.groups.sortedBy { group ->
        group.title in setOf(R.string.inline_general_4847f71b, R.string.inline_updates_and_expiry_4c74f8c2, R.string.builder_update_item)
    }.mapNotNull { group ->
        val category = builderOptionCategory(group.title)
        if (category == BuilderOptionCategory.PANEL && !hasPanelOptions(rules)) return@mapNotNull null
        val fields = group.fields.filter {
            it.key != "token" && it.key !in switches && it.key in rules.schema.advanced && rules.visibleInForm(it.key) &&
                (builderState.portable || IslandBridge.essentials.extended || it.key !in extendedFields)
        }
        val guidance = groupConflicts(group.title, draft, rules)
        val advancedBriefTap = builderState.mode == "brief" && rules.surface && group.title == R.string.inline_brief_tap_and_page_e1639034
        if (fields.isEmpty() && guidance.isEmpty() && !advancedBriefTap) null
        else OptionGroupContent(group, fields, guidance, advancedBriefTap)
    }
    val shownCategories = mutableSetOf<BuilderOptionCategory>()
    groups.forEach { content ->
        val category = builderOptionCategory(content.group.title)
        if (category == null) {
            BuilderOptionGroup(content, builderState, rules, nested = false)
        } else if (shownCategories.add(category)) {
            val (title, icon) = when (category) {
                BuilderOptionCategory.PILL -> R.string.builder_pill_options to "item"
                BuilderOptionCategory.BRIEF -> R.string.builder_brief_options to "brief"
                BuilderOptionCategory.PANEL -> when (builderState.mode) {
                    "brief" -> if (rules.surface) R.string.builder_brief_panel_options to "brief"
                        else R.string.builder_brief_custom_content to "brief"
                    "attach" -> R.string.inline_attachment_below_player_aa9133c0 to "attach"
                    else -> R.string.builder_expanded_options to "peek"
                }
            }
            key(builderState.mode, category) {
                ExpandablePanel(stringResource(title), icon = icon, card = true) {
                    val subgroups = groups.filter { builderOptionCategory(it.group.title) == category }
                    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                        subgroups.forEachIndexed { index, subgroup ->
                            BuilderOptionGroup(subgroup, builderState, rules, nested = true, showDivider = index < subgroups.lastIndex)
                        }
                    }
                }
            }
        }
    }
    if (builderState.mode == "item" && !IslandBridge.essentials.extended) {
        ExpandablePanel(stringResource(R.string.compatibility), initiallyExpanded = builderState.portable, card = true) {
            SwitchRow(stringResource(R.string.inline_target_nes0x_fork_0b0ef689), builderState.portable) { builderState.portable = it }
            Text(stringResource(R.string.portable_explanation))
        }
    }
}

private data class OptionGroupContent(
    val group: BuilderGroup,
    val fields: List<BuilderField>,
    val guidance: List<Int>,
    val advancedBriefTap: Boolean,
)

@Composable
private fun BuilderOptionGroup(
    content: OptionGroupContent,
    builderState: BuilderState,
    rules: BuilderRules,
    nested: Boolean,
    showDivider: Boolean = false,
) {
    val (group, fields, guidance, advancedBriefTap) = content
    val title = when (group.title) {
        R.string.inline_general_4847f71b -> R.string.tasker_data
        R.string.inline_pill_4b10a36b -> R.string.builder_pill_appearance
        R.string.inline_attachment_below_player_aa9133c0 -> R.string.builder_player_lighting
        else -> group.title
    }
    key(builderState.mode, group.title) {
        ExpandablePanel(
            stringResource(title),
            icon = when (group.title) {
                R.string.builder_update_item -> "refresh"
                R.string.inline_pill_4b10a36b -> "appearance"
                R.string.builder_pill_position_priority -> "shape"
                R.string.inline_brief_tap_and_page_e1639034, R.string.builder_panel_gestures -> "tap"
                R.string.builder_brief_page, R.string.builder_view_pages -> "page"
                R.string.builder_view_input -> "input"
                R.string.inline_buttons_b1d42693 -> "button"
                R.string.builder_view_events -> "event"
                R.string.inline_attachment_below_player_aa9133c0 -> "appearance"
                else -> groupIcon(group)
            },
            card = !nested,
            showDivider = showDivider,
            nested = nested,
        ) {
            guidance.forEach { BuilderHint(it) }
            if (group.title == R.string.inline_pill_4b10a36b && fields.any { it.options == TONES }) {
                BuilderHint(R.string.pill_text_colors_from_essentials)
            }
            fields.forEach { field -> key(field.key) { FieldEditor(field, builderState, rules, showFieldIcon = false) } }
            if (advancedBriefTap) {
                ExpandablePanel(
                    stringResource(R.string.inline_advanced_card_tap_actions_3978858d),
                    icon = "action",
                    showDivider = false,
                    nested = true,
                ) {
                    ActionEditor(builderState.values["brief_tap"].orEmpty(), rules.actions("brief_tap")) { builderState.setField("brief_tap", it) }
                }
            }
        }
    }
}

@Composable
private fun BuilderHint(message: Int) {
    Text(stringResource(message), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BuilderExport(builderState: BuilderState, rules: BuilderRules, configuration: IslandConfiguration, pretty: String, canExport: Boolean, plugin: Boolean, onJsonCopy: () -> Unit) {
    val context = LocalContext.current
    val allowOpen = openingAllowed()
    val warnings = builderState.warnings(context, allowOpen, rules)
    val extended = builderState.portable || IslandBridge.essentials.extended
    val events = builderState.events(context, allowOpen, rules).filter { extended || it !in setOf("timeout", "dismiss") }
    val pluginEvents = rules.pluginEvents(context, allowOpen, extended)
    var previewEvent by remember(builderState.mode) { mutableStateOf("") }
    Text(configurationSummary(builderState.mode, configuration), style = MaterialTheme.typography.titleMedium)
    BuilderHint(if (plugin) R.string.export_save_does_not_run else R.string.export_copy_does_not_send)

    if (builderState.mode == "action") {
        commandDescription(configuration.stringValue("action"))?.let { Text(stringResource(it)) }
    }
    if (builderState.mode != "action") {
        ExpandablePanel(
            stringResource(R.string.export_preview_section),
            initiallyExpanded = true,
            icon = "peek",
            card = true,
        ) {
            ComponentPreview(builderState.mode, configuration, includeSurface = false, showCaption = false)
            if (configuration.values.any { it.dynamic() }) {
                BuilderHint(R.string.export_preview_tasker_values)
            }
            if (builderState.mode == "brief" && configuration.stringValue("shape") == "square") {
                BuilderHint(R.string.brief_shape_pair_hint)
            }
            if (builderState.mode in VIEW && rules.surface) {
                Text(stringResource(R.string.inline_view_preview_29c42fe5), style = MaterialTheme.typography.labelLarge)
                SurfaceBody(configuration.surfaceKey(builderState.mode), builderState.mode, configuration, info = IslandBridge.previewHostInfo) { gesture, actions, identifier, value ->
                    previewEvent = listOfNotNull(
                        IslandEventFilter.fromGesture(gesture)?.let { context.getString(it.label) } ?: gesture,
                        identifier.takeIf { it.isNotBlank() }, value.takeIf { it.isNotBlank() },
                        actions.takeIf { it.isNotBlank() }?.let { actionSummary(context, it) },
                    ).joinToString(" · ")
                }
                if (previewEvent.isNotBlank()) Text(previewEvent, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    val visibleIssue = visibilityConflict(builderState.mode, builderState.values)
        ?: if (builderState.mode == "item") afterSendLineHint(builderState.values)?.takeIf {
            it in setOf(
                R.string.line_hint_add_content, R.string.warn_expand_priority, R.string.line_hint_disabled,
                R.string.line_hint_host_controls, R.string.after_send_variable_conflict,
            )
        } else null
    visibleIssue?.let { BuilderHint(it) }
    val remainingWarnings = warnings.distinct().filterNot { it == visibleIssue?.let(context::getString) }
    if (remainingWarnings.isNotEmpty()) {
        ExpandablePanel(context.getString(R.string.inline_warnings_1_s_ccf2942d, remainingWarnings.size), icon = "warning", card = true) {
            remainingWarnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (!allowOpen && builderState.requestsAppOpening(configuration)) IntegrationButton()
        }
    }
    if (pluginEvents.isNotEmpty() || events.isNotEmpty()) {
        ExpandablePanel(context.getString(R.string.inline_events_sent_to_tasker_48afbac4), icon = "event", card = true) {
            if (pluginEvents.isNotEmpty()) {
                FieldTitle(stringResource(R.string.inline_tasker_plugin_3f4a6469),
                    PluginProtocol.eventVariableHelp(context) + "\n\n" + pluginEvents.joinToString("\n"))
                pluginEvents.forEach { event ->
                    val gesture = event.substringBefore(" · ")
                    Text(IslandEventFilter.fromGesture(gesture)?.let { stringResource(it.label) } ?: gesture)
                }
            }
            if (events.isNotEmpty()) {
                FieldTitle(stringResource(R.string.intent_events),
                    "${TaskerEvents.ACTION}\n%kind · %key · %gesture · %id · %value · %data\n\n" +
                        events.joinToString("\n"))
            }
        }
    }
    ExpandablePanel(context.getString(R.string.inline_show_json_ab3dcc66), icon = "json", card = true) {
        FieldTitle(stringResource(R.string.inline_configuration_details_6695a488),
            IslandBridge.essentials.description(context) + "\n" + stringResource(R.string.inline_active_fields_681a355f) +
                " · " + (configuration.keys - "token").joinToString())
        SelectionContainer { Text(pretty, style = MaterialTheme.typography.bodySmall) }
        TextButton(onClick = onJsonCopy, enabled = canExport) { Text(context.getString(R.string.inline_copy_json_only_a917d7f1)) }
    }
    if (!plugin) ExpandablePanel(context.getString(R.string.inline_set_up_tasker_df0571ea), icon = "action", card = true) {
        if (!IslandStore.allowUnauthenticatedAccess(context)) Text(stringResource(R.string.send_token_note))
        Text(context.getString(R.string.inline_add_system_send_intent_and_p_8a092722))
        SelectionContainer {
            val setupDetails = listOf(
                context.getString(R.string.tasker_setup_action_label) to SEND_ACTION,
                context.getString(R.string.tasker_setup_package_label) to "pl.nes0x.taskerislandintergration",
                context.getString(R.string.tasker_setup_class_label) to "pl.nes0x.taskerislandintergration.SendReceiver",
                context.getString(R.string.tasker_setup_target_label) to context.getString(R.string.tasker_setup_broadcast_receiver),
            ).joinToString("\n") { (label, value) -> "$label  $value" }
            Text(setupDetails, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReviewBeforeAddingButton(enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.review_test),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun BuilderPreviewOnlyDialog(
    mode: String,
    configuration: IslandConfiguration,
    hasVariables: Boolean,
    close: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.review_test)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasVariables) {
                    Text(
                        stringResource(if (mode == "action") R.string.review_command_not_run else R.string.review_sample_warning),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(stringResource(R.string.review_audio_unavailable))
                }
                if (mode == "action") Text(configurationSummary(mode, configuration))
                else if (hasVariables) {
                    if (mode != "attach") Text(stringResource(R.string.review_literal_unavailable))
                    BuilderSamplePreview(mode, configuration)
                } else ComponentPreview(mode, configuration, includeSurface = false)
            }
        },
        confirmButton = {
            TextButton(onClick = close) { Text(stringResource(R.string.inline_close_573daf18)) }
        },
    )
}

@Composable
internal fun BuilderSamplePreview(mode: String, configuration: IslandConfiguration) {
    val example = stringResource(R.string.review_sample_value)
    val preview = remember(configuration, example) { configuration.withSampleValues(example) }
    ComponentPreview(
        mode, preview,
        includeSurface = preview.keys.any { it.startsWith("exp_") && it != "exp_scrollable" },
        showCaption = false,
    )
}
