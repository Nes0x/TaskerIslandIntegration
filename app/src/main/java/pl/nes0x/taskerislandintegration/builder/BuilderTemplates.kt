package pl.nes0x.taskerislandintegration.builder

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.tasker.TaskerProfile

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
        BuilderTemplate(R.string.profile_charging, R.string.template_charging_desc, R.drawable.ic_plugin_action, R.string.template_charging_json),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TemplateDialog(mode: String, onDismiss: () -> Unit, onLoad: (String, TaskerProfile?) -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(if (mode == "brief") 1 else 0) }
    val sections = templateGroups.map { it.title } + R.string.template_profiles
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp).widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(0.76f),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.inline_templates_319428a4), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.inline_close_573daf18)) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sections.forEachIndexed { index, title ->
                        FilterChip(
                            selected = selected == index,
                            onClick = { selected = index },
                            label = { Text(stringResource(title)) },
                        )
                    }
                }
                key(selected) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (selected == templateGroups.size) {
                            TaskerProfileList()
                        } else {
                            TemplateCaption(R.string.template_intro)
                            templateGroups[selected].templates.forEach { template ->
                                val json = stringResource(template.json)
                                TemplateRow(template.title, template.description, template.icon) {
                                    onLoad(json, TaskerProfile.entries.firstOrNull { it.templateJson == template.json })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TemplateCaption(@StringRes text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun TemplateRow(
    @StringRes title: Int,
    @StringRes description: Int,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
