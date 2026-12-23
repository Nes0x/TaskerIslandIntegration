package pl.nes0x.taskerislandintegration.builder

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperation
import pl.nes0x.taskerislandintegration.builder.feedback.collectBuilderFeedback
import pl.nes0x.taskerislandintegration.builder.preview.BuilderPreviewOnlyDialog
import pl.nes0x.taskerislandintegration.builder.preview.canSendLiteralPreview
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.MAX_TASKER_RESULT_BYTES
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.host.extendedFields
import pl.nes0x.taskerislandintegration.host.forExport
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.island.CommandResult
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.IslandCommand
import pl.nes0x.taskerislandintegration.design.DockedNavigationSurface
import pl.nes0x.taskerislandintegration.design.appPageMotion
import pl.nes0x.taskerislandintegration.host.instructions
import pl.nes0x.taskerislandintegration.builder.preview.TaskerIslandPreviewRenderer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(
    builderState: BuilderState,
    onBoundary: ((Int) -> Unit)? = null,
    onSave: ((IslandConfiguration) -> Unit)? = null,
    profileContent: (@Composable () -> Unit)? = null,
    onTemplateLoaded: (String) -> Unit = {},
    taskerExport: @Composable (BuilderState, BuilderRules, Boolean) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var dialog by builderState::dialog
    val host = IslandBridge.essentials
    val draft = builderState.rules()
    val rules = remember(draft, host, builderState.portable) { draft.forExport(host, builderState.portable) }
    val configuration = rules.payload()
    val locale = LocalConfiguration.current.locales
    val errors = remember(context, locale, rules) { builderState.errors(context, rules) }
    val overlongFields = remember(rules) { rules.overlongFields() }
    val hasVariables = remember(rules) { configuration.values.any { it.dynamic() } }
    val supportsCurrentItem = builderState.mode != "attach" || IslandBridge.previewHostInfo?.supportsAttachments == true
    val canExport = errors.isEmpty() && builderState.unsupported.isEmpty()
    val allowOpen = openingAllowed()
    val attachmentNotice = if (supportsCurrentItem) null else {
        if (IslandBridge.connected) stringResource(R.string.help_unsupported)
        else currentConnection().instructions(context)
    }
    val plugin = onSave != null
    val feedback by remember(context, locale, builderState, draft, rules, allowOpen, plugin, attachmentNotice) {
        derivedStateOf {
            collectBuilderFeedback(
                context, builderState, rules, configuration, allowOpen, errors, overlongFields, isPluginEditor = plugin,
                attachmentNotice = attachmentNotice,
                skipsExtendedFields = draft.payload().keys.any { it in extendedFields && it !in configuration },
            )
        }
    }
    val steps = if (builderState.mode == "action") listOf(0, 2) else listOf(0, 1, 2)
    val previousStep = steps.getOrNull(steps.indexOf(builderState.step) - 1)
    val nextStep = steps.getOrNull(steps.indexOf(builderState.step) + 1)
    val nextLabel = when (nextStep) {
        1 -> context.getString(R.string.inline_next_options_3f640b78)
        2 -> context.getString(R.string.inline_next_export_040f0665)
        else -> if (onSave != null) context.getString(R.string.inline_save_in_tasker_c1017bcf) else context.getString(R.string.inline_copy_for_tasker_6c1fd501)
    }
    val scroll = rememberScrollState()
    val optionsListScroll = key(builderState.mode) { rememberScrollState() }
    var focusedOption by rememberSaveable(builderState.mode) { mutableStateOf<String?>(null) }
    var focusedSubgroup by rememberSaveable(builderState.mode) { mutableStateOf<Int?>(null) }
    val activeOption = focusedOption.takeIf { builderState.step == 1 }
    val activeSubgroup = focusedSubgroup.takeIf { activeOption != null }
    // Keep parent scroll states composed while a more specific page is visible.
    val sectionScroll = activeOption?.let { key(it) { rememberScrollState() } }
    val subgroupScroll = activeSubgroup?.let { key(activeOption, it) { rememberScrollState() } }
    val formScroll = subgroupScroll ?: sectionScroll ?: if (builderState.step == 1) optionsListScroll else scroll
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
        (builderState as? TaskerBuilderState)?.apply {
            testCommand = command.takeIf { result != null }
            commandResult = result
        }
        builderState.reportTest(
            context,
            result?.reviewMessages(context),
            result?.let { it.deliveryCode() != "sent" || it.followUp?.delivery?.let { delivery -> delivery != Delivery.SENT } == true } ?: true,
        )
        reviewing = false
    }

    fun focusOptions(section: String?, subgroup: Int?) {
        focusedOption = section
        focusedSubgroup = subgroup
    }

    fun goBackInOptions() {
        focusOptions(if (activeSubgroup != null) activeOption else null, null)
    }

    fun goTo(step: Int) {
        focusOptions(null, null)
        builderState.step = step
        scope.launch { scroll.scrollTo(0) }
    }

    // The same step history applies to the standalone builder and Tasker plugin.
    // On the first step, leave Back to the surrounding activity/screen.
    BackHandler(enabled = dialog.isEmpty() && !reviewing && (previousStep != null || hasPreview && previewExpanded)) {
        when {
            activeOption != null -> goBackInOptions()
            hasPreview && previewExpanded -> previewExpanded = false
            else -> previousStep?.let(::goTo)
        }
    }

    fun copy(extra: Boolean) {
        val json = builderState.json(configuration)
        val text = (if (extra) "json:$json" else json.toString(2)).replace("\\/", "/")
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
                    else -> if (activeOption != null && target == previousStep) goBackInOptions() else goTo(target)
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
            DockedNavigationSurface(Modifier.testTag("builder_footer")) {
                Row(
                    Modifier.fillMaxWidth().padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (previousStep != null) {
                        TextButton(
                            onClick = { if (activeOption != null) goBackInOptions() else goTo(previousStep) },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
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
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            // Reserve room for the form even when the pinned preview is open.
            val detailsMaxHeight = (maxHeight * 0.36f).coerceIn(0.dp, 240.dp)
            Column(Modifier.fillMaxSize()) {
                BuilderNavigation(
                    builderState, rules, feedback, TaskerIslandPreviewRenderer, steps, detailsMaxHeight, canExport,
                    previewExpanded, onExpand = { previewExpanded = it },
                    highlightEnabled = dialog.isEmpty() && !reviewing,
                    onReview = { reviewing = true }, onStep = ::goTo,
                )
                Column(
                    Modifier.weight(1f).fillMaxWidth().testTag("builder_form")
                        .appPageMotion(builderState.step * 3 + when {
                            activeSubgroup != null -> 2
                            activeOption != null -> 1
                            else -> 0
                        })
                        .verticalScroll(formScroll).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (builderState.step == 2) 16.dp else 24.dp),
                ) {
                    when (builderState.step) {
                        0 -> BuilderBasics(
                            builderState, rules, TaskerIslandPreviewRenderer,
                            onSelect = { dialog = it },
                            onChangeMode = { mode ->
                                if (builderState.draft().isEmpty()) {
                                    builderState.reset(mode)
                                    goTo(0)
                                } else dialog = "mode/$mode"
                            },
                        )
                        1 -> BuilderOptions(
                            builderState, rules, activeOption, activeSubgroup,
                            supportsExtended = IslandBridge.essentials.extended,
                            extendedFields = extendedFields,
                            previewRenderer = TaskerIslandPreviewRenderer,
                            onFocus = ::focusOptions,
                        )
                        2 -> BuilderExport(
                            builderState, rules, IslandBridge.essentials.description(context), canExport,
                            onJsonCopy = { copy(extra = false) },
                            extensionContent = { taskerExport(builderState, rules, plugin) },
                        )
                    }
                }
            }
        }
    }

    BuilderDialogs(
        builderState, feedback, supportsCurrentItem, allowOpen, configuration, ::goTo,
        profileContent = profileContent,
        onTemplateLoaded = onTemplateLoaded,
    )
}
