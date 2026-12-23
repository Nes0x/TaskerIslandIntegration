package pl.nes0x.taskerislandintegration.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R

@Composable
internal fun ExpandablePanel(
    title: String,
    initiallyExpanded: Boolean = false,
    icon: String? = null,
    card: Boolean = false,
    showDivider: Boolean = !card,
    nested: Boolean = false,
    animateNestedExpansion: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val panelModifier = if (card) {
        Modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer)
    } else Modifier
    val inset = when {
        card -> 14.dp
        nested -> 8.dp
        else -> 4.dp
    }
    val expansion = if (nested && !animateNestedExpansion) Modifier else Modifier.appExpansionMotion()
    Column(Modifier.fillMaxWidth().then(panelModifier).then(expansion)) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = if (open) context.getString(R.string.inline_collapse_46838b30) else context.getString(R.string.inline_expand_a5bc43ba)) { open = !open }
                .semantics { stateDescription = if (open) context.getString(R.string.inline_expanded_aeea3495) else context.getString(R.string.inline_collapsed_3f545724) }
                .heightIn(min = 58.dp)
                .padding(horizontal = inset, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                val size = if (nested) 18.dp else 22.dp
                SectionIcon(icon, Modifier.size(size))
                Spacer(Modifier.width(if (nested) 10.dp else 12.dp))
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(if (open) "−" else "+", Modifier.clearAndSetSemantics {}, color = MaterialTheme.colorScheme.primary)
        }
        if (open) Column(
            Modifier.padding(start = inset, end = inset, top = if (nested) 6.dp else 0.dp, bottom = if (nested) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (card || nested) 18.dp else 12.dp),
            content = content,
        )
        if (showDivider) {
            if (nested) HorizontalDivider(Modifier.padding(horizontal = inset), color = MaterialTheme.colorScheme.outlineVariant)
            else HorizontalDivider()
        }
    }
}