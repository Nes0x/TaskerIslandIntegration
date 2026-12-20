package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch

private val builderSteps = listOf(R.string.inline_basics_779f6fda, R.string.inline_options_783f05fb, R.string.inline_export_b1c93ae4)
private val builderNavigationShape = RoundedCornerShape(24.dp)
private val builderFooterShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(builderState: BuilderState, onBoundary: ((Int) -> Unit)? = null, onSave: ((IslandConfiguration) -> Unit)? = null) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var dialog by builderState::dialog
    val host = IslandBridge.essentials
    val draft = builderState.rules()
    val rules = draft.forExport(host, builderState.portable)
    val configuration = rules.payload()
    val errors = builderState.errors(context, rules)
    val overlongFields = rules.overlongFields()
    val hasVariables = configuration.values.any { it.dynamic() }
    val supportsCurrentItem = builderState.mode != "attach" || IslandBridge.previewHostInfo?.supportsAttachments == true
    val configurationJson by lazy(LazyThreadSafetyMode.NONE) { builderState.json(configuration) }
    val compact by lazy(LazyThreadSafetyMode.NONE) { configurationJson.toString().replace("\\/", "/") }
    val canExport = errors.isEmpty() && builderState.unsupported.isEmpty()
    val allowOpen = openingAllowed()
    val attachmentNotice = if (supportsCurrentItem) null else {
        if (IslandBridge.connected) stringResource(R.string.help_unsupported)
        else currentConnection().instructions(context)
    }
    val feedback = collectBuilderFeedback(
        context, builderState, rules, configuration, allowOpen, errors, overlongFields, isPluginEditor = onSave != null,
        attachmentNotice = attachmentNotice,
        skipsExtendedFields = draft.payload().keys.any { it in extendedFields && it !in configuration },
    )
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
    val hasPreview = builderState.mode != "action"
    var previewExpanded by rememberSaveable { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf(false) }
    LaunchedEffect(dialog) {
        // A saved draft from the old UI may still point at its preview dialog.
        if (dialog == "preview") {
            dialog = ""
            previewExpanded = true
        }
    }

    fun report(operation: BuilderOperation, resource: Int, attention: Boolean = false) {
        builderState.report(operation, listOf(context.getString(resource)), attention)
    }

    fun finishTest(command: IslandCommand, result: CommandResult?) {
        builderState.reportTest(context, command, result)
        reviewing = false
    }

    fun goTo(step: Int) {
        builderState.step = step
        scope.launch { scroll.scrollTo(0) }
    }

    // The same step history applies to the standalone builder and Tasker plugin.
    // On the first step, leave Back to the surrounding activity/screen.
    BackHandler(enabled = dialog.isEmpty() && !reviewing && (previousStep != null || hasPreview && previewExpanded)) {
        if (hasPreview && previewExpanded) previewExpanded = false
        else previousStep?.let(::goTo)
    }

    fun copy(extra: Boolean) {
        val text = if (extra) "json:$compact" else configurationJson.toString(2).replace("\\/", "/")
        scope.launch {
            if (text.length > MAX_TASKER_RESULT_BYTES / 2) {
                report(BuilderOperation.COPY, R.string.tasker_size_reduce, attention = true)
                return@launch
            }
            try {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Tasker Island Integration", text)))
            } catch (_: android.os.TransactionTooLargeException) {
                report(BuilderOperation.COPY, R.string.tasker_size_reduce, attention = true)
                return@launch
            }
            report(BuilderOperation.COPY, if (extra) R.string.inline_tasker_extra_copied_7bd412db else R.string.inline_json_copied_4e2e2521)
        }
    }

    if (reviewing) {
        if (hasVariables || !supportsCurrentItem) {
            if (supportsCurrentItem && hasVariables && configuration.canSendLiteralPreview() &&
                remember(context, configuration) { runCatching { IslandCommand.parse(context, configuration) }.isSuccess }
            ) {
                CommandDialog(configuration, literalPreviewMode = builderState.mode, onResult = ::finishTest) { reviewing = false }
            } else {
                BuilderPreviewOnlyDialog(
                    builderState.mode, configuration, hasVariables,
                    attachmentUnavailable = !supportsCurrentItem,
                    close = { reviewing = false },
                )
            }
        } else {
            CommandDialog(configuration, onResult = ::finishTest) { reviewing = false }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("builder_screen")
            .builderStepSwipe(
                previousStep ?: onBoundary?.let { -1 },
                nextStep ?: onBoundary?.let { -2 },
                enabled = dialog.isEmpty() && !reviewing,
            ) { target ->
                when (target) {
                    -1 -> if (previewExpanded) previewExpanded = false else onBoundary?.invoke(0)
                    -2 -> onBoundary?.invoke(2)
                    else -> goTo(target)
                }
            },
        topBar = {
            if (onBoundary != null && builderState.step == 0) {
                TextButton(onClick = { onBoundary(0) }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(stringResource(R.string.main_back_to_island))
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // Paint through the navigation inset, while keeping only the actions above it or the IME.
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("builder_footer"),
                shape = builderFooterShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 4.dp,
            ) {
                Box(
                    Modifier.windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.displayCutout).union(WindowInsets.ime)
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    ).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        Modifier.widthIn(max = FloatingNavigationMaxWidth).fillMaxWidth().padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (previousStep != null) {
                            TextButton(onClick = { goTo(previousStep) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                                Text(context.getString(R.string.inline_back_bd6aff21))
                            }
                        }
                        Button(
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            enabled = builderState.step != 2 || canExport,
                            onClick = {
                                when {
                                    nextStep != null -> goTo(nextStep)
                                    onSave != null -> onSave(configuration)
                                    else -> copy(extra = true)
                                }
                            },
                        ) { Text(nextLabel, textAlign = TextAlign.Center) }
                    }
                }
            }
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            // Reserve room for the form even when the pinned preview is open.
            val detailsMaxHeight = (maxHeight * 0.44f).coerceIn(0.dp, 280.dp)
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(Modifier.widthIn(max = FloatingNavigationMaxWidth).fillMaxWidth()) {
                        FloatingNavigationSurface(Modifier.testTag("builder_top_navigation"), shape = builderNavigationShape) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                                val progress = context.getString(
                                    R.string.inline_step_1_s_of_2_s_3_s_fcf6c614,
                                    stepPosition + 1, steps.size, context.getString(builderSteps[builderState.step]),
                                )
                                BuilderStepTabs(steps, builderState.step, progress, onSelect = ::goTo)
                                HorizontalDivider(
                                    Modifier.padding(horizontal = 8.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (hasPreview) {
                                        BuilderPreviewRow(builderState.mode, configuration, previewExpanded,
                                            onToggle = { previewExpanded = !previewExpanded }, modifier = Modifier.weight(1f))
                                    } else {
                                        ReviewBeforeAddingButton(enabled = canExport, modifier = Modifier.weight(1f)) { reviewing = true }
                                    }
                                    BuilderFeedbackButton(feedback) { dialog = "feedback" }
                                }
                                androidx.compose.animation.AnimatedVisibility(visible = hasPreview && previewExpanded) {
                                    BuilderPreviewDetails(builderState.mode, configuration, rules.surface,
                                        detailsMaxHeight, canTest = canExport) { reviewing = true }
                                }
                            }
                        }
                        BuilderFeedbackHighlight(feedback, enabled = dialog.isEmpty() && !reviewing) {
                            dialog = "feedback"
                        }
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().testTag("builder_form")
                        .verticalScroll(scroll).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (builderState.step == 2) 16.dp else 24.dp),
                ) {
                    when (builderState.step) {
                        0 -> BuilderBasics(
                            builderState, rules,
                            onSelect = { dialog = it },
                            onChangeMode = { mode ->
                                if (builderState.draft().isEmpty()) {
                                    builderState.reset(mode)
                                    goTo(0)
                                } else dialog = "mode/$mode"
                            },
                        )
                        1 -> BuilderOptions(builderState, rules)
                        2 -> BuilderExport(builderState, rules, configuration, configurationJson.toString(2), canExport, onSave != null) {
                            copy(extra = false)
                        }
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
        TaskerProfileSaveDialog(profile, close = { exportProfile = null }, onResult = {
            report(BuilderOperation.PROFILE, it, attention = it !in setOf(R.string.profile_saved, R.string.profile_private_saved))
        })
    }

    when (dialog) {
        "feedback" -> BuilderFeedbackDialog(
            feedback, builderState, connectionHelp = !supportsCurrentItem && !IslandBridge.connected,
            integrationHelp = !allowOpen && builderState.requestsAppOpening(configuration),
            onCorrectJson = { dialog = "import" }, close = { dialog = "" },
        )
        "library" -> LibraryDialog(builderState) { dialog = "" }
        "import" -> JsonDialog(builderState) { builderState.editingJson = null; dialog = "" }
        "templates" -> TemplateDialog(builderState.mode, onDismiss = { dialog = "" }) { json, profile ->
            val result = builderState.load(context, json)
            dialog = ""
            if (result.startsWith(context.getString(R.string.inline_invalid_json_959b6058))) {
                builderState.report(BuilderOperation.IMPORT, listOf(result), attention = true)
            } else {
                builderState.clearFeedback(BuilderOperation.IMPORT)
                goTo(0)
                if (builderState.unsupported.isEmpty()) profileOffer = profile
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
                    goTo(0)
                }) { Text(stringResource(R.string.inline_clear_7c4091b8)) }
            },
        )
    }
}

@Composable
private fun BuilderStepTabs(steps: List<Int>, currentStep: Int, progress: String, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        steps.forEach { step ->
            val selected = currentStep == step
            Box(
                modifier = Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.secondaryContainer else Color.Transparent)
                    .selectable(selected = selected, onClick = { onSelect(step) }, role = Role.Tab)
                    .then(if (selected) Modifier.semantics { stateDescription = progress } else Modifier)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(builderSteps[step]),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuilderBasics(
    builderState: BuilderState,
    rules: BuilderRules,
    onSelect: (String) -> Unit,
    onChangeMode: (String) -> Unit,
) {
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
                            if (identifier != builderState.mode) onChangeMode(identifier)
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
    }
    val groups = rules.schema.groups.sortedBy { group ->
        group.title in setOf(R.string.inline_general_4847f71b, R.string.inline_updates_and_expiry_4c74f8c2, R.string.builder_update_item)
    }.mapNotNull { group ->
        val category = builderOptionCategory(group.title)
        if (category == BuilderOptionCategory.PANEL && !hasPanelOptions(rules)) return@mapNotNull null
        val fields = group.fields.filter {
            it.key != "token" && it.key !in switches && it.key in rules.schema.advanced && rules.visibleInForm(it.key) &&
                (it.key != "tap" || !draft.isDisabled("compact_visible")) &&
                (builderState.portable || IslandBridge.essentials.extended || it.key !in extendedFields)
        }
        if (fields.isEmpty()) null else OptionGroupContent(group, fields)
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
)

@Composable
private fun BuilderOptionGroup(
    content: OptionGroupContent,
    builderState: BuilderState,
    rules: BuilderRules,
    nested: Boolean,
    showDivider: Boolean = false,
) {
    val (group, fields) = content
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
                R.string.inline_pill_4b10a36b, R.string.builder_shared_colors -> "appearance"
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
            fields.forEach { field -> key(field.key) { FieldEditor(field, builderState, rules, showFieldIcon = false) } }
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
    val extended = builderState.portable || IslandBridge.essentials.extended
    val events = builderState.events(context, allowOpen, rules).filter { extended || it !in setOf("timeout", "dismiss") }
    val pluginEvents = rules.pluginEvents(context, allowOpen, extended)
    Text(configurationSummary(builderState.mode, configuration), style = MaterialTheme.typography.titleMedium)

    if (builderState.mode == "action") {
        commandDescription(configuration.stringValue("action"))?.let { Text(stringResource(it)) }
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
internal fun ReviewBeforeAddingButton(enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        Text(stringResource(R.string.review_test), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun BuilderPreviewOnlyDialog(
    mode: String,
    configuration: IslandConfiguration,
    hasVariables: Boolean,
    attachmentUnavailable: Boolean,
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
                }
                if (attachmentUnavailable) Text(stringResource(R.string.review_audio_unavailable))
                if (mode == "action") Text(configurationSummary(mode, configuration))
                else if (hasVariables) {
                    if (!attachmentUnavailable) Text(stringResource(R.string.review_literal_unavailable))
                    BuilderSamplePreview(mode, configuration)
                } else ComponentPreview(mode, configuration, includeSurface = true)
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
        // A Brief card already previews its title. Only show its second surface
        // here when it has separate content. A pill can explicitly enable an empty panel.
        includeSurface = preview.hasExpanded(),
        showCaption = false,
    )
}
