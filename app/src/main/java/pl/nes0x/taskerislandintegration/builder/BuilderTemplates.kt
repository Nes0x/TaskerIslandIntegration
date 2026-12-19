package pl.nes0x.taskerislandintegration

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal data class BuilderTemplate(
    @StringRes val title: Int,
    @StringRes val description: Int,
    @DrawableRes val icon: Int,
    @StringRes val json: Int,
)

internal data class TemplateGroup(@StringRes val title: Int, val templates: List<BuilderTemplate>)

internal val templateGroups = listOf(
    TemplateGroup(R.string.template_group_phone, listOf(
        BuilderTemplate(R.string.template_live_battery, R.string.template_live_battery_desc, R.drawable.ic_template_battery, R.string.template_live_battery_json),
        BuilderTemplate(R.string.inline_flashlight_70396801, R.string.template_flashlight_desc, R.drawable.ic_plugin_tap, R.string.preset_flashlight),
        BuilderTemplate(R.string.inline_timer_077434ef, R.string.template_timer_desc, R.drawable.ic_plugin_time, R.string.inline_key_pizza_emoji_text_12_00_l_9277fa38),
        BuilderTemplate(R.string.inline_battery_c7c51a33, R.string.template_low_battery_desc, R.drawable.ic_template_battery, R.string.inline_key_bateria_emoji_text_15_to_ca465857),
    )),
    TemplateGroup(R.string.template_group_brief, listOf(
        BuilderTemplate(R.string.template_brief_battery, R.string.template_brief_battery_desc, R.drawable.ic_template_battery, R.string.template_brief_battery_json),
        BuilderTemplate(R.string.template_room_climate, R.string.template_room_climate_desc, R.drawable.ic_template_thermometer, R.string.template_room_climate_json),
        BuilderTemplate(R.string.template_next_bus, R.string.template_next_bus_desc, R.drawable.ic_template_bus, R.string.template_next_bus_json),
        BuilderTemplate(R.string.template_laundry, R.string.template_laundry_desc, R.drawable.ic_template_washer, R.string.template_laundry_json),
        BuilderTemplate(R.string.inline_brief_buttons_ecea4a88, R.string.template_buttons_desc, R.drawable.ic_plugin_button, R.string.inline_kind_brief_key_dzis_title_to_3306e037),
        BuilderTemplate(R.string.inline_brief_pages_1142ee3d, R.string.template_pages_desc, R.drawable.ic_plugin_page, R.string.inline_kind_brief_key_plan_title_da_a6600a73),
        BuilderTemplate(R.string.inline_brief_tap_and_collapse_4714b95d, R.string.template_light_desc, R.drawable.ic_plugin_tap, R.string.inline_kind_brief_key_swiatlo_title_b1060427),
    )),
    TemplateGroup(R.string.template_group_other, listOf(
        BuilderTemplate(R.string.inline_note_04cdd747, R.string.template_note_desc, R.drawable.ic_plugin_item, R.string.inline_key_notatka_emoji_text_note_df08918e),
        BuilderTemplate(R.string.inline_stream_1a753dd5, R.string.template_stream_desc, R.drawable.ic_plugin_peek, R.string.inline_key_stream_emoji_exp_emoji_e_2d7cd996),
        BuilderTemplate(R.string.inline_attachment_62ed0464, R.string.template_music_desc, R.drawable.ic_plugin_attach, R.string.inline_kind_attach_key_tekst_match_0c572898),
        BuilderTemplate(R.string.inline_option_16dc3084, R.string.template_switch_desc, R.drawable.ic_plugin_option, R.string.inline_kind_option_key_ciche_title_06bca2c9),
        BuilderTemplate(R.string.inline_batch_pill_and_brief_d2d72390, R.string.template_batch_desc, R.drawable.ic_plugin_batch, R.string.inline_action_batch_entries_key_sta_c182c240),
        BuilderTemplate(R.string.inline_remove_flashlight_6aa7b454, R.string.template_remove_desc, R.drawable.ic_plugin_remove, R.string.preset_remove_flashlight),
    )),
)

@Composable
internal fun TemplateDialog(onDismiss: () -> Unit, onLoad: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_plugin_items), contentDescription = null) },
        title = { Text(stringResource(R.string.inline_templates_319428a4)) },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.template_intro), style = MaterialTheme.typography.bodyMedium)
                templateGroups.forEach { group ->
                    Text(
                        stringResource(group.title),
                        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    group.templates.forEach { template ->
                        val json = stringResource(template.json)
                        Surface(
                            onClick = { onLoad(json) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ) {
                                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                        Icon(painterResource(template.icon), contentDescription = null, modifier = Modifier.size(26.dp))
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(stringResource(template.title), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        stringResource(template.description),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.inline_close_573daf18)) } },
    )
}
