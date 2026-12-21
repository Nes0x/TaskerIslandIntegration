package pl.nes0x.taskerislandintegration.builder

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.configuration.validation.MODES
import pl.nes0x.taskerislandintegration.configuration.validation.modeLabelResource
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.tasker.IslandEventFilter
import pl.nes0x.taskerislandintegration.tasker.PluginIcon
import pl.nes0x.taskerislandintegration.tasker.PluginProtocol
import pl.nes0x.taskerislandintegration.tasker.SEND_ACTION
import pl.nes0x.taskerislandintegration.tasker.TaskerEvents
import pl.nes0x.taskerislandintegration.ui.FieldTitle
import pl.nes0x.taskerislandintegration.ui.openingAllowed

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BuilderBasics(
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
internal fun BuilderGroupSurface(content: @Composable ColumnScope.() -> Unit) {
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
internal fun BuilderExport(builderState: BuilderState, rules: BuilderRules, canExport: Boolean, plugin: Boolean, onJsonCopy: () -> Unit) {
    val context = LocalContext.current
    val configuration = rules.payload()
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
        val pretty = remember(builderState, rules) { builderState.json(configuration).toString(2) }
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
