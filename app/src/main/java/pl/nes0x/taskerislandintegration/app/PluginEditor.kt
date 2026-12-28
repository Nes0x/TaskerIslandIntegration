package pl.nes0x.taskerislandintegration.app

import pl.nes0x.taskerislandintegration.design.HostTextButton
import pl.nes0x.taskerislandintegration.design.HostActionTarget
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.MAX_TASKER_RESULT_BYTES
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.appearance.IslandTheme
import pl.nes0x.taskerislandintegration.builder.BuilderViewModel
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperation
import pl.nes0x.taskerislandintegration.builder.restore
import pl.nes0x.taskerislandintegration.builder.snapshot
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.tasker.IslandQueryType
import pl.nes0x.taskerislandintegration.tasker.PluginProtocol
import pl.nes0x.taskerislandintegration.tasker.AutomationHosts
import pl.nes0x.taskerislandintegration.tasker.TaskerBlock
import pl.nes0x.taskerislandintegration.tasker.checkTaskerEditorImages
import pl.nes0x.taskerislandintegration.tasker.editor.PluginForm

internal val LocalPluginSaveLabel = staticCompositionLocalOf { R.string.inline_save_in_tasker_c1017bcf }

internal fun pluginSaveLabel(caller: String?) = when (caller) {
    AutomationHosts.MACRODROID -> R.string.plugin_save_macrodroid
    AutomationHosts.AUTOMATE -> R.string.plugin_save_automate
    else -> R.string.inline_save_in_tasker_c1017bcf
}

abstract class PluginEditor internal constructor(private val block: TaskerBlock) : LocalizedActivity() {
    private val draft by viewModels<BuilderViewModel>()
    private var saveNotice by mutableStateOf<Int?>(null)
    private var saveWithoutImages by mutableStateOf<IslandConfiguration?>(null)

    override fun onResume() {
        super.onResume()
        IslandBridge.refreshHost(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = draft.state
        if (!draft.initialized) {
            val previous = if (AutomationHosts.accepts(callingPackage)) {
                runCatching { PluginProtocol.read(intent) }.getOrNull()?.takeIf { it.first == block }?.second.orEmpty()
            } else emptyMap()
            if (!draft.restore(this, savedInstanceState)) {
                when {
                    block == TaskerBlock.IslandAction -> {
                        if (previous.isNotEmpty()) state.openExisting(this, previous)
                    }
                    block == TaskerBlock.IslandQuery -> {
                        state.values.putAll(previous)
                        if (previous.isEmpty()) state.setField(IslandQueryType.FIELD, IslandQueryType.Installed.name)
                    }
                    else -> state.values.putAll(previous)
                }
            } else previous["token"]?.let { state.setField("token", it) }
            draft.initialized = true
        }
        // Match the standalone builder: deliver keyboard insets instead of letting the window pan.
        if (block == TaskerBlock.IslandAction || block == TaskerBlock.Json) enableEdgeToEdge()
        setContent {
            IslandTheme(IslandStore.theme(this)) {
                val builderOwnsBottomInset = block == TaskerBlock.IslandAction ||
                    (block == TaskerBlock.Json && state.graphicalJson)
                val safeInsets = if (builderOwnsBottomInset) {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                } else WindowInsets.safeDrawing
                Surface(Modifier.fillMaxSize().windowInsetsPadding(safeInsets)) {
                    CompositionLocalProvider(LocalPluginSaveLabel provides pluginSaveLabel(callingPackage)) {
                        if (block == TaskerBlock.IslandAction) {
                            TaskerBuilderScreen(state, onExit = ::finish, onSave = ::save)
                        } else {
                            PluginForm(block, state, ::finish, ::save)
                        }
                    }
                    val notice = saveNotice
                    if (notice != null) {
                        val cleaned = saveWithoutImages
                        AlertDialog(
                            onDismissRequest = ::dismissSaveNotice,
                            title = { Text(stringResource(if (cleaned == null) R.string.tasker_size_title else R.string.image_size_title)) },
                            text = { HostTranslatableText(notice) },
                            confirmButton = {
                                if (cleaned != null) HostActionTarget(R.string.image_size_save_without) { target ->
                                    Button(modifier = target, onClick = { dismissSaveNotice(); finishSave(cleaned) }) { Text(stringResource(R.string.image_size_save_without)) }
                                } else HostTextButton(KitR.string.inline_close_573daf18, onClick = ::dismissSaveNotice)
                            },
                            dismissButton = {
                                if (cleaned != null) HostTextButton(KitR.string.main_cancel, onClick = ::dismissSaveNotice)
                            },
                        )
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
        // Only an OS-reported supported editor caller may receive the API token.
        if (!AutomationHosts.accepts(callingPackage)) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        val checked = checkTaskerEditorImages(block, configuration)
        if (checked.omitted) {
            saveWithoutImages = checked.configuration
            saveNotice = R.string.image_size_confirm
        } else finishSave(configuration)
    }

    private fun dismissSaveNotice() {
        saveNotice = null
        saveWithoutImages = null
    }

    private fun reportSaveSize() {
        if (block == TaskerBlock.IslandAction || draft.state.graphicalJson) {
            draft.state.report(BuilderOperation.SAVE, listOf(getString(R.string.tasker_size_reduce)), attention = true)
        } else {
            saveNotice = R.string.tasker_size_reduce
        }
    }

    private fun finishSave(configuration: IslandConfiguration) {
        // The image confirmation can finish on a different frame. Check before attaching the token.
        if (!AutomationHosts.accepts(callingPackage)) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        // Check the whole result, including structured Tasker variable metadata, before finish().
        if (configuration.values.sumOf { it.length.toLong() } > MAX_TASKER_RESULT_BYTES / 2) {
            reportSaveSize()
            return
        }
        val intent = PluginProtocol.createConfigurationIntent(this, block, configuration + ("token" to IslandStore.token(this)))
        if (!with(PluginProtocol) { intent.fitsTaskerResultBudget() }) {
            reportSaveSize()
            return
        }
        setResult(RESULT_OK, intent)
        finish()
    }
}
