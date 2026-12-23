package pl.nes0x.taskerislandintegration.builder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.dynamic
import pl.nes0x.taskerislandintegration.surface.colorOf
import pl.nes0x.taskerislandintegration.design.CustomColorDialog
import pl.nes0x.taskerislandintegration.design.BuilderIcon
import pl.nes0x.taskerislandintegration.design.IslandInputShape
import pl.nes0x.taskerislandintegration.design.colorHex

private val formColorSwatches = listOf(
    "#FFFFFF", "#E0E0E0", "#9E9E9E", "#455A64", "#212121", "#000000",
    "#EF9A9A", "#E53935", "#AD1457", "#EC407A", "#7E57C2", "#512DA8",
    "#90CAF9", "#1E88E5", "#283593", "#26C6DA", "#00838F", "#00897B",
    "#A5D6A7", "#43A047", "#33691E", "#FDD835", "#FB8C00", "#795548",
)

@Composable
internal fun FormColorButton(
    label: String,
    value: String,
    backgroundField: Boolean,
    onChoose: (String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val current = colorOf(value)
    val description = stringResource(R.string.choose_form_color_for, label)
    IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = description }) {
        if (current != null) {
            Surface(
                modifier = Modifier.size(20.dp),
                color = current, shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                content = {},
            )
        } else {
            BuilderIcon("appearance", Modifier.size(20.dp))
        }
    }
    if (open) FormColorDialog(
        title = label, value = value, backgroundField = backgroundField,
        onDismiss = { open = false },
        onChoose = { onChoose(it); open = false },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormColorDialog(
    title: String,
    value: String,
    backgroundField: Boolean,
    onDismiss: () -> Unit,
    onChoose: (String) -> Unit,
) {
    var dialog by rememberSaveable { mutableStateOf("palette") }
    if (dialog == "custom") {
        CustomColorDialog(
            initial = colorOf(value) ?: MaterialTheme.colorScheme.primary,
            title = title, allowAlpha = true,
            onDismiss = { dialog = "palette" },
            onConfirm = { onChoose(colorHex(it)) },
        )
        return
    }
    if (dialog == "variable") {
        var variable by rememberSaveable { mutableStateOf(value.takeIf { it.dynamic() } ?: "%") }
        val trimmed = variable.trim()
        val valid = trimmed.startsWith('%') && trimmed.dynamic()
        AlertDialog(
            onDismissRequest = { dialog = "palette" },
            title = { Text(stringResource(R.string.color_tasker_variable)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.color_tasker_variable_hint))
                    OutlinedTextField(
                        variable, { variable = it }, singleLine = true,
                        label = { Text(stringResource(R.string.color_tasker_variable)) },
                        shape = IslandInputShape,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = { onChoose(trimmed) }) {
                    Text(stringResource(R.string.color_use_variable))
                }
            },
            dismissButton = { TextButton(onClick = { dialog = "palette" }) { Text(stringResource(R.string.main_cancel)) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    formColorSwatches.forEach { hex ->
                        val color = requireNotNull(colorOf(hex))
                        val chosen = color == colorOf(value)
                        Surface(
                            onClick = { onChoose(hex) },
                            modifier = Modifier.size(48.dp).semantics {
                                contentDescription = hex
                                selected = chosen
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (chosen) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    Modifier.size(28.dp),
                                    shape = CircleShape,
                                    color = color,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    content = {},
                                )
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { dialog = "custom" }) { Text(stringResource(R.string.color_custom)) }
                    OutlinedButton(onClick = { dialog = "variable" }) { Text(stringResource(R.string.color_tasker_variable)) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(value.isEmpty(), { onChoose("") }, { Text(stringResource(R.string.form_color_default)) })
                    if (backgroundField) {
                        FilterChip(value.equals("host", true), { onChoose("host") },
                            { Text(stringResource(R.string.form_color_host)) })
                        FilterChip(value.equals("transparent", true), { onChoose("transparent") },
                            { Text(stringResource(R.string.form_color_transparent)) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.inline_close_573daf18)) } },
    )
}
