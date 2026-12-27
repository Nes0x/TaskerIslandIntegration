package pl.nes0x.taskerislandintegration.tasker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import pl.nes0x.taskerislandintegration.design.PluginGlyph
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.events.IslandEventFilter
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.events
import pl.nes0x.taskerislandintegration.builder.openingAllowed
import pl.nes0x.taskerislandintegration.builder.pluginEvents
import pl.nes0x.taskerislandintegration.design.ExpandablePanel
import pl.nes0x.taskerislandintegration.design.FieldTitle
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules

@Composable
internal fun TaskerBuilderExport(builderState: BuilderState, rules: BuilderRules, plugin: Boolean) {
    val context = LocalContext.current
    val allowOpen = openingAllowed()

    fun describeEvent(event: String): String {
        val filter = IslandEventFilter.fromGesture(event.substringBefore(" · ")) ?: return event
        return context.getString(R.string.tasker_event_details, context.getString(filter.label), event)
    }

    val events = builderState.events(context, allowOpen, rules).filterNot { it in setOf("timeout", "dismiss") }
    val pluginEvents = rules.pluginEvents(context, allowOpen, false)
    if (pluginEvents.isNotEmpty() || events.isNotEmpty()) {
        ExpandablePanel(context.getString(R.string.inline_events_sent_to_tasker_48afbac4), icon = "event", card = true) {
            if (pluginEvents.isNotEmpty()) {
                FieldTitle(
                    stringResource(R.string.inline_tasker_plugin_3f4a6469),
                    PluginProtocol.eventVariableHelp(context) + "\n\n" + pluginEvents.joinToString("\n", transform = ::describeEvent),
                )
                pluginEvents.forEach { event ->
                    val gesture = event.substringBefore(" · ")
                    Text(IslandEventFilter.fromGesture(gesture)?.let { stringResource(it.label) } ?: gesture)
                }
            }
            if (events.isNotEmpty()) {
                FieldTitle(
                    stringResource(R.string.intent_events),
                    "${TaskerEvents.ACTION}\n%kind · %key · %gesture · %id · %value · %data\n\n" + events.joinToString("\n", transform = ::describeEvent),
                )
            }
        }
    }
    if (!plugin) ExpandablePanel(context.getString(R.string.inline_set_up_tasker_df0571ea), icon = PluginGlyph.ACTION.wire, card = true) {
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
