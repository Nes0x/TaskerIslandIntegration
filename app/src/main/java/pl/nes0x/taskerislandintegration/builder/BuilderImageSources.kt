package pl.nes0x.taskerislandintegration.builder

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.dynamic
import pl.nes0x.taskerislandintegration.configuration.exceedsEmbeddedImageLimit
import pl.nes0x.taskerislandintegration.surface.decodeEmbeddedImage
import pl.nes0x.taskerislandintegration.ui.IslandInputShape
import pl.nes0x.taskerislandintegration.ui.tryOpen

private enum class ImageSource(val label: Int) {
    FILE(R.string.image_source_file),
    WEB(R.string.image_source_web),
    VARIABLE(R.string.image_source_variable),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ImageSourceEditor(current: String, maxSide: Int, onUse: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val useImage by rememberUpdatedState(onUse)
    var source by rememberSaveable {
        mutableStateOf(if (current.dynamic()) ImageSource.VARIABLE else ImageSource.FILE)
    }
    // URLs can contain access parameters, and a pasted image can be large. Keep both out of saved-state bundles.
    var link by remember { mutableStateOf("") }
    var variable by remember { mutableStateOf(current.takeIf(String::dynamic).orEmpty()) }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun load(failureMessage: Int, read: () -> ByteArray) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            val encoded = try {
                val bytes = runInterruptible(Dispatchers.IO) { read() }
                withContext(Dispatchers.Default) { encodeImportedImage(bytes, maxSide) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = failureMessage
                null
            } finally {
                busy = false
            }
            if (encoded != null) useImage(encoded)
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) load(R.string.image_source_file_failed) { readLocalImage(context.contentResolver, uri) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ImageSource.entries.forEach { option ->
                FilterChip(source == option, { source = option; error = null }, enabled = !busy,
                    label = { Text(stringResource(option.label)) })
            }
        }
        when (source) {
            ImageSource.FILE -> OutlinedButton(
                enabled = !busy,
                onClick = {
                    try {
                        pickFile.launch(arrayOf("image/*"))
                    } catch (_: android.content.ActivityNotFoundException) {
                        error = R.string.image_source_file_failed
                    }
                },
            ) { Text(stringResource(R.string.image_source_choose_file)) }

            ImageSource.WEB -> {
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it.take(MAX_IMAGE_URL_LENGTH); error = null },
                    enabled = !busy,
                    label = { Text(stringResource(R.string.image_source_link)) },
                    supportingText = { Text(stringResource(R.string.image_source_web_help)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = IslandInputShape,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = link.isNotBlank() && !busy, onClick = {
                        val url = imageHttpsUrl(link)
                        if (url == null) error = R.string.image_source_link_invalid
                        else load(R.string.image_source_web_failed) { readOnlineImage(url) }
                    }) { Text(stringResource(R.string.image_source_use_link)) }
                    TextButton(enabled = !busy, onClick = {
                        if (!context.tryOpen(Intent(Intent.ACTION_VIEW, Uri.parse("https://images.google.com/")))) {
                            error = R.string.image_source_no_browser
                        }
                    }) { Text(stringResource(R.string.image_source_search_web)) }
                }
            }

            ImageSource.VARIABLE -> {
                val tooLarge = variable.exceedsEmbeddedImageLimit()
                OutlinedTextField(
                    value = variable,
                    onValueChange = { variable = it; error = null },
                    label = { Text(stringResource(R.string.symbol_image_value)) },
                    isError = tooLarge || error != null,
                    supportingText = {
                        Text(stringResource(if (tooLarge) R.string.image_size_field_warning else R.string.symbol_image_help))
                    },
                    minLines = 1,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = IslandInputShape,
                )
                Button(enabled = variable.isNotBlank() && !tooLarge, onClick = {
                    val value = variable.trim()
                    if (value.dynamic() || decodeEmbeddedImage(value, 64) != null) useImage(value)
                    else error = R.string.symbol_image_invalid
                }) { Text(stringResource(R.string.symbol_apply)) }
            }
        }
        val notice = if (busy) R.string.image_source_working else error
        if (notice != null) Text(
            stringResource(notice),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = if (busy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
