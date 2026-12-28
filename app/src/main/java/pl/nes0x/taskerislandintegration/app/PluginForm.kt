package pl.nes0x.taskerislandintegration.tasker.editor

import pl.nes0x.taskerislandintegration.design.HostOutlinedButton
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.configuration.ITEM_KEY_LIMIT
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.configurationMessage
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.app.TaskerBuilderScreen
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.design.IslandInputShape
import pl.nes0x.taskerislandintegration.design.PluginScreenHeader
import pl.nes0x.taskerislandintegration.events.IslandEventFilter
import pl.nes0x.taskerislandintegration.events.essentialsEvents
import pl.nes0x.taskerislandintegration.tasker.TaskerEventFields
import pl.nes0x.taskerislandintegration.tasker.TaskerQueryFields
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.tasker.IslandQueryType
import pl.nes0x.taskerislandintegration.tasker.PluginIcon
import pl.nes0x.taskerislandintegration.tasker.PluginProtocol
import pl.nes0x.taskerislandintegration.tasker.TaskerBlock
import pl.nes0x.taskerislandintegration.tasker.TaskerBlockType
import pl.nes0x.taskerislandintegration.tasker.blockIcon

@Composable
internal fun PluginForm(block: TaskerBlock, state: BuilderState, onExit: () -> Unit, save: (IslandConfiguration) -> Unit) {
    val context = LocalContext.current
    val event = block.type == TaskerBlockType.EVENT
    val values = state.values
    val selectedQuery = IslandQueryType.from(values)
    val operation = if (block == TaskerBlock.IslandQuery) selectedQuery?.operation else block.operation
    val customJson = block == TaskerBlock.Json
    val needsKey = event || operation == "active"
    val key = values["key"].orEmpty()
    val keyTooLong = needsKey && key.length > ITEM_KEY_LIMIT && !key.dynamic()
    var graphical by state::graphicalJson
    var error by remember { mutableStateOf("") }
    if (graphical) {
        TaskerBuilderScreen(state, onExit = onExit, onSave = { configuration ->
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
        PluginScreenHeader(stringResource(block.label), badgeIcon = blockIcon(block))
        if (event) {
            TaskerEventFields(
                values, IslandEventFilter.FIELD, keyTooLong, IslandEntries.kinds,
                PluginProtocol.eventVariableHelp(context), availableEvents = essentialsEvents,
            )
        } else if (block.type == TaskerBlockType.QUERY || block.type == TaskerBlockType.STATE) {
            TaskerQueryFields(
                block, values, keyTooLong, IslandEntries.kinds,
                IslandQueryType.entries.toSet() - IslandQueryType.Fork, "%ti_",
            )
        }
        val retired = block == TaskerBlock.ForkState || selectedQuery == IslandQueryType.Fork ||
            values[IslandEventFilter.FIELD] in setOf("dismiss", "timeout")
        if (retired) HostTranslatableText(R.string.essentials_extended_unsupported, color = MaterialTheme.colorScheme.error)
        if (customJson) {
            OutlinedTextField(values["json"].orEmpty(), { state.setField("json", it); error = "" },
                label = { HostTranslatableText(KitR.string.builder_json_dialog_title) },
                minLines = 5, modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    Text(stringResource(KitR.string.variable_json_hint) + "\n" + stringResource(KitR.string.image_size_variable_help))
                }, shape = IslandInputShape)
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            HostOutlinedButton(KitR.string.plugin_open_builder, onClick = {
                val authorizationToken = values["token"]
                runCatching {
                    state.importJson(context, values["json"].orEmpty().ifBlank { "{}" })
                    if (authorizationToken != null) state.setField("token", authorizationToken)
                    graphical = true
                }.onFailure { error = it.configurationMessage(context, R.string.review_json) }
            })
        }
        val label = pl.nes0x.taskerislandintegration.app.LocalPluginSaveLabel.current
        pl.nes0x.taskerislandintegration.design.HostActionTarget(label, modifier = Modifier.fillMaxWidth()) { target ->
            Button(
                onClick = { save(values.toMap()) },
                enabled = !keyTooLong && (!customJson || !values["json"].isNullOrBlank()) &&
                    (block != TaskerBlock.IslandQuery || selectedQuery != null) && !retired,
                modifier = target.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                PluginIcon("save", tint = LocalContentColor.current)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(label))
            }
        }
    }
}
