package pl.nes0x.taskerislandintegration.surface

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.model.SurfaceControls

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SurfaceInputs(
    controls: SurfaceControls,
    surfaceKey: String,
    preview: Boolean,
    foregroundColor: Color,
    accent: Color,
    actions: ButtonColors,
    onInput: (String) -> Unit,
    onButton: (SurfaceButton) -> Unit,
) {
    controls.inputHint?.let { hint ->
        var value by remember(surfaceKey) { mutableStateOf("") }
        fun submit() {
            onInput(value)
            if (controls.clearInput) value = ""
        }
        if (!preview) {
            DisposableEffect(surfaceKey) {
                onDispose { IslandBridge.setTextInput(surfaceKey, false) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = value, onValueChange = { value = it },
                placeholder = { Text(hint, color = foregroundColor.copy(alpha = 0.65f)) }, singleLine = true,
                modifier = Modifier.weight(1f).onFocusChanged {
                    if (!preview) IslandBridge.setTextInput(surfaceKey, it.isFocused)
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = foregroundColor, unfocusedTextColor = foregroundColor, cursorColor = accent),
            )
            Button(
                onClick = ::submit,
                colors = actions,
            ) { Text(controls.inputButton) }
        }
    }

    val buttons = controls.buttons
    if (buttons.isNotEmpty()) {
        val columns = controls.columns
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            buttons.forEach { button ->
                Button(
                    onClick = { onButton(button) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    colors = actions,
                ) { Text(button.label, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
