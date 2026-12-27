package pl.nes0x.taskerislandintegration.builder

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperation
import pl.nes0x.taskerislandintegration.builder.feedback.collectBuilderFeedback
import pl.nes0x.taskerislandintegration.builder.preview.BuilderPreviewOnlyDialog
import pl.nes0x.taskerislandintegration.builder.preview.canSendLiteralPreview
import pl.nes0x.islandkit.cards.configuration.CardCommand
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
import pl.nes0x.taskerislandintegration.design.appPageMotion
import pl.nes0x.taskerislandintegration.host.instructions
import pl.nes0x.taskerislandintegration.builder.preview.TaskerIslandPreviewRenderer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(
    builderState: BuilderState,
    onExit: () -> Unit,
    onBoundary: ((Int) -> Unit)? = null,
    onSave: ((IslandConfiguration) -> Unit)? = null,
    profileContent: (@Composable () -> Unit)? = null,
    onTemplateLoaded: (String) -> Unit = {},
    taskerExport: @Composable (BuilderState, BuilderRules, Boolean) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var dialog by builderState::activeDialog

    val draft = builderState.rules()
    val rules = remember(draft) { draft.forExport() }
    val configuration = rules.payload()
    val locale = LocalConfiguration.current.locales
    val errors = remember(context, locale, rules) { builderState.issues(context, rules) }
    val overlongFields = remember(rules) { rules.overlongFields() }
    val hasVariables = remember(rules) { configuration.values.any { it.dynamic() } }
    val supportsCurrentItem = builderState.mode != CardKind.ATTACH.wire || IslandBridge.previewHostInfo?.supportsAttachments == true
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
                skipsExtendedFields = draft.payload() != configuration,
            )
        }
    }
    val hasPreview = builderState.mode != CardCommand.MODE
    val steps = builderSteps(hasPreview)
    val previousStep = steps.getOrNull(steps.indexOf(builderState.step) - 1)
    val nextStep = steps.getOrNull(steps.indexOf(builderState.step) + 1)
    val nextLabel = stringResource(when {
        nextStep != null -> KitR.string.builder_next
        onSave != null -> R.string.inline_save_in_tasker_c1017bcf
        else -> R.string.inline_copy_for_tasker_6c1fd501
    })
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
    var previewExpanded by rememberSaveable { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf(false) }
    LaunchedEffect(dialog) {
        // A saved draft from the old UI may still point at its preview dialog.
        if (dialog == BuilderDialog.Preview) {
            dialog = BuilderDialog.Closed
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

    val backAction = builderBackAction(activeOption, activeSubgroup, hasPreview, previewExpanded, previousStep)
    fun backStep() {
        when (backAction) {
            BuilderBackAction.OptionSubgroup, BuilderBackAction.OptionList -> goBackInOptions()
            BuilderBackAction.CollapsePreview -> previewExpanded = false
            BuilderBackAction.PreviousStep -> previousStep?.let(::goTo)
            BuilderBackAction.Exit -> onExit()
        }
    }

    BackHandler(enabled = dialog == BuilderDialog.Closed && !reviewing && backAction != BuilderBackAction.Exit) { backStep() }

    fun copy(extra: Boolean) {
        val json = builderState.json(configuration)
        val text = (if (extra) "json:$json" else json.toString(2)).replace("\\/", "/")
        scope.launch {
            if (text.length > MAX_TASKER_RESULT_BYTES / 2) {
                report(BuilderOperation.COPY, R.string.tasker_size_reduce, attention = true)
                return@launch
            }
            try {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(context.getString(R.string.app_name), text)))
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

    BuilderLayout(
        step = builderState.step,
        hasPreview = hasPreview,
        onStep = ::goTo,
        formScroll = formScroll,
        expanded = previewExpanded,
        onExpand = { previewExpanded = it },
        feedback = feedback,
        highlightEnabled = dialog == BuilderDialog.Closed && !reviewing,
        onFeedback = { dialog = BuilderDialog.Feedback },
        insets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.builderStepSwipe(
            previousStep ?: onBoundary?.let { -1 },
            nextStep ?: onBoundary?.let { -2 },
            enabled = dialog == BuilderDialog.Closed && !reviewing,
        ) { target ->
            when (target) {
                -1 -> if (previewExpanded) previewExpanded = false else onBoundary?.invoke(0)
                -2 -> onBoundary?.invoke(2)
                else -> if (activeOption != null && target == previousStep) goBackInOptions() else goTo(target)
            }
        },
        formModifier = Modifier.appPageMotion(builderState.step * 3 + when {
            activeSubgroup != null -> 2
            activeOption != null -> 1
            else -> 0
        }),
        dock = {
            BuilderDock(
                canGoBack = backAction != BuilderBackAction.Exit,
                nextLabel = nextLabel,
                nextEnabled = nextStep != null || canExport,
                onExit = onExit,
                onBack = ::backStep,
                // Expanded previews and commands already offer review in the top panel.
                onTest = if (hasPreview && !previewExpanded) ({ reviewing = true }) else null,
                testEnabled = canExport,
                testDescription = stringResource(R.string.review_test),
                onNext = {
                    when {
                        nextStep != null -> goTo(nextStep)
                        onSave != null -> onSave(configuration)
                        else -> copy(extra = true)
                    }
                },
            )
        },
        preview = { modifier, maxHeight, scrollState ->
            TaskerPreviewPanel(
                builderState, configuration, rules.surface, feedback, TaskerIslandPreviewRenderer,
                modifier, maxHeight, scrollState, canExport, previewExpanded,
                onToggle = { previewExpanded = !previewExpanded },
                onReview = { reviewing = true },
            )
        },
    ) {
        when (builderState.step) {
            0 -> BuilderBasicsContent(
                builderState, rules, TaskerIslandPreviewRenderer,
                onSelect = { dialog = it },
                onChangeMode = { mode ->
                    if (builderState.draft().isEmpty()) {
                        builderState.reset(mode)
                        goTo(0)
                    } else dialog = BuilderDialog.ChangeMode(mode)
                },
            )
            1 -> BuilderOptions(
                builderState, rules, activeOption, activeSubgroup,
                supportsExtended = false,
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

    BuilderDialogs(
        builderState, feedback, supportsCurrentItem, allowOpen, configuration, ::goTo,
        profileContent = profileContent,
        onTemplateLoaded = onTemplateLoaded,
    )
}
