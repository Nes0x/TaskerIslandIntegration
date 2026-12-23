package pl.nes0x.taskerislandintegration.design

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R

@Composable
internal fun HelpButton(title: String, detail: String, adjacent: Boolean = false) {
    if (detail.isBlank()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(R.string.help_for, title)
    IconButton(onClick = { open = true }) {
        Box(
            modifier = if (adjacent) Modifier.fillMaxSize().padding(start = 6.dp) else Modifier,
            contentAlignment = if (adjacent) Alignment.CenterStart else Alignment.Center,
        ) {
            Text("?", Modifier.clearAndSetSemantics { contentDescription = description },
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        }
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            SelectionContainer { Text(detail, Modifier.verticalScroll(rememberScrollState())) }
        },
        confirmButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.inline_close_573daf18)) }
        },
    )
}

@Composable
internal fun FieldTitle(label: String, help: String, leadingIcon: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        HelpButton(label, help)
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, leadingIcon: (@Composable () -> Unit)? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leadingIcon?.invoke()
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}
