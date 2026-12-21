package pl.nes0x.taskerislandintegration.builder

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderField
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderGroup
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.host.extendedFields
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.tasker.PluginIcon
import pl.nes0x.taskerislandintegration.ui.SwitchRow

private data class OptionsSection(
    val key: String,
    val title: Int,
    val icon: String?,
    val groups: List<OptionGroupContent>,
    val hasSubgroups: Boolean,
) {
    val opensPage: Boolean get() = groups.sumOf { it.fields.size } > 1
}

@Composable
internal fun BuilderOptions(
    builderState: BuilderState,
    rules: BuilderRules,
    focused: String?,
    focusedSubgroup: Int?,
    onFocus: (String?, Int?) -> Unit,
) {
    val draft = builderState.values
    val switches = when (builderState.mode) {
        "item" -> listOf("expanded", "compact_visible", "line_visible", "peek", "expand")
        "brief" -> listOf("page")
        else -> emptyList()
    }
    val sections = optionSections(builderState, rules, switches)
    val selected = sections.firstOrNull { it.key == focused }
    if (selected != null) {
        val subgroup = selected.groups.firstOrNull { selected.hasSubgroups && it.group.title == focusedSubgroup }
        if (subgroup == null) {
            // A host capability change may hide the nested page.
            LaunchedEffect(focusedSubgroup) { if (focusedSubgroup != null) onFocus(selected.key, null) }
        }
        TextButton(
            onClick = { onFocus(if (subgroup != null) selected.key else null, null) },
            modifier = Modifier.testTag("builder_options_back"),
        ) {
            Text(stringResource(if (subgroup == null) R.string.builder_back_to_all_options else R.string.builder_back_to_category))
        }
        Text(
            stringResource(subgroup?.let { optionGroupTitle(it.group) } ?: selected.title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        BuilderGroupSurface {
            when {
                subgroup != null -> OptionFields(subgroup, builderState, rules)
                selected.hasSubgroups -> OptionSubgroups(selected, builderState, rules, animateExpansion = true) {
                    onFocus(selected.key, it)
                }
                else -> OptionFields(selected.groups.single(), builderState, rules)
            }
        }
        return
    }

    // A settings or host change may remove the section while the editor is open.
    LaunchedEffect(focused) { if (focused != null) onFocus(null, null) }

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

    sections.forEach { section ->
        key(section.key) {
            when {
                section.opensPage -> OptionsDestination(section.title, section.icon) { onFocus(section.key, null) }
                section.hasSubgroups -> ExpandablePanel(stringResource(section.title), icon = section.icon, card = true) {
                    OptionSubgroups(section, builderState, rules) { onFocus(section.key, it) }
                }
                else -> BuilderOptionGroup(section.groups.single(), builderState, rules, nested = false)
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

private fun optionSections(builderState: BuilderState, rules: BuilderRules, switches: List<String>): List<OptionsSection> {
    val draft = builderState.values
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

    // Group categories in their existing list order, retaining the nested groups inside the page.
    return groups.groupBy { content ->
        builderOptionCategory(content.group.title)?.name ?: "group/${content.group.title}"
    }.map { (key, members) ->
        val group = members.first().group
        val category = builderOptionCategory(group.title)
        val (title, icon) = when (category) {
            BuilderOptionCategory.PILL -> R.string.builder_pill_options to "item"
            BuilderOptionCategory.BRIEF -> R.string.builder_brief_options to "brief"
            BuilderOptionCategory.PANEL -> when (builderState.mode) {
                "brief" -> if (rules.surface) R.string.builder_brief_panel_options to "brief"
                    else R.string.builder_brief_custom_content to "brief"
                "attach" -> R.string.inline_attachment_below_player_aa9133c0 to "attach"
                else -> R.string.builder_expanded_options to "peek"
            }
            null -> optionGroupTitle(group) to optionGroupIcon(group)
        }
        OptionsSection(key, title, icon, members, hasSubgroups = category != null)
    }
}

@Composable
private fun OptionsDestination(title: Int, icon: String?, nested: Boolean = false, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (nested) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = if (nested) 8.dp else 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let { BuilderSectionIcon(it, Modifier.size(if (nested) 18.dp else 22.dp)) }
            Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(
                if (LocalLayoutDirection.current == LayoutDirection.Rtl) "‹" else "›",
                Modifier.clearAndSetSemantics {},
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
}

@Composable
private fun OptionSubgroups(
    section: OptionsSection,
    builderState: BuilderState,
    rules: BuilderRules,
    animateExpansion: Boolean = false,
    onOpen: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        section.groups.forEach { subgroup ->
            key(subgroup.group.title) {
                if (subgroup.fields.size > 1) {
                    OptionsDestination(optionGroupTitle(subgroup.group), optionGroupIcon(subgroup.group), nested = true) {
                        onOpen(subgroup.group.title)
                    }
                } else {
                    BuilderOptionGroup(subgroup, builderState, rules, nested = true, animateNestedExpansion = animateExpansion)
                }
            }
        }
    }
}

private data class OptionGroupContent(
    val group: BuilderGroup,
    val fields: List<BuilderField>,
)

private fun optionGroupTitle(group: BuilderGroup): Int = when (group.title) {
    R.string.inline_general_4847f71b -> R.string.tasker_data
    R.string.inline_pill_4b10a36b -> R.string.builder_pill_appearance
    R.string.inline_attachment_below_player_aa9133c0 -> R.string.builder_player_lighting
    else -> group.title
}

private fun optionGroupIcon(group: BuilderGroup): String? = when (group.title) {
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
}

@Composable
private fun BuilderOptionGroup(
    content: OptionGroupContent,
    builderState: BuilderState,
    rules: BuilderRules,
    nested: Boolean,
    animateNestedExpansion: Boolean = false,
) {
    val group = content.group
    key(builderState.mode, group.title) {
        ExpandablePanel(
            stringResource(optionGroupTitle(group)),
            icon = optionGroupIcon(group),
            card = !nested,
            showDivider = false,
            nested = nested,
            animateNestedExpansion = animateNestedExpansion,
        ) {
            OptionFields(content, builderState, rules)
        }
    }
}

@Composable
private fun OptionFields(content: OptionGroupContent, builderState: BuilderState, rules: BuilderRules) {
    content.fields.forEach { field -> key(field.key) { FieldEditor(field, builderState, rules, showFieldIcon = false) } }
}

private val pluginSectionIcons = setOf("peek", "query", "event", "json", "action", "items", "page", "input", "button", "tap", "refresh")

@Composable
internal fun BuilderSectionIcon(icon: String, modifier: Modifier) {
    if (icon in pluginSectionIcons) PluginIcon(icon, modifier) else BuilderIcon(icon, modifier)
}
