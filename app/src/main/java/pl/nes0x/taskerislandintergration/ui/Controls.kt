package pl.nes0x.taskerislandintergration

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

@Composable
internal fun HelpButton(title: String, detail: String) {
    if (detail.isBlank()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(R.string.help_for, title)
    IconButton(onClick = { open = true }) {
        Text("?", Modifier.clearAndSetSemantics { contentDescription = description },
            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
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
internal fun FieldTitle(label: String, help: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        HelpButton(label, help)
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
internal fun ConfirmTest(summary: String = "", onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inline_run_in_essentials_b2510276)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (summary.isNotBlank()) Text(summary, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.inline_this_live_test_can_replace_o_9a12ad06))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.main_cancel)) } },
        confirmButton = { Button(onClick = onConfirm) { Text(stringResource(R.string.main_send_test)) } },
    )
}
