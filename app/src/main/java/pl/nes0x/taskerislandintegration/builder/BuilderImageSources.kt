package pl.nes0x.taskerislandintegration

import android.content.ContentResolver
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.core.graphics.scale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import javax.net.ssl.HttpsURLConnection

private const val MAX_FILE_IMAGE_BYTES = 24 * 1024 * 1024
private const val MAX_WEB_IMAGE_BYTES = 8 * 1024 * 1024
private const val MAX_DECODE_IMAGE_PIXELS = 100_000_000L
internal const val MAX_IMAGE_URL_LENGTH = 4096

private enum class ImageSource(val label: Int) {
    FILE(R.string.image_source_file),
    WEB(R.string.image_source_web),
    VARIABLE(R.string.image_source_variable),
}

/** Copies only to memory; callers retain the small encoded image, never the source URI or bytes. */
internal fun InputStream.readImageBytes(maxBytes: Int, withinDeadline: () -> Boolean = { true }): ByteArray {
    val data = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (withinDeadline()) {
        val count = read(buffer)
        if (count < 0) return data.toByteArray()
        if (count > maxBytes - data.size()) throw IOException("Image exceeds byte limit")
        data.write(buffer, 0, count)
    }
    throw IOException("Image read timed out")
}

internal fun imageHttpsUrl(value: String): URL? {
    val trimmed = value.trim()
    if (trimmed.length > MAX_IMAGE_URL_LENGTH) return null
    return try {
        val uri = URI(trimmed)
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank() ||
            uri.rawUserInfo != null || uri.port !in setOf(-1, 443)
        ) null else uri.toURL()
    } catch (_: Exception) {
        null
    }
}

private fun readOnlineImage(url: URL): ByteArray {
    val connection = url.openConnection() as HttpsURLConnection
    val deadline = System.nanoTime() + 15_000_000_000L
    return try {
        // Never follow a redirect to a different destination, write a cache file, or send app credentials.
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        connection.setRequestProperty("Accept", "image/*")
        val response = connection.responseCode
        if (response !in 200..299 || connection.contentLength > MAX_WEB_IMAGE_BYTES) {
            throw IOException("Invalid image response")
        }
        // Some file hosts use application/octet-stream. ImageDecoder checks the actual bytes.
        connection.inputStream.use { it.readImageBytes(MAX_WEB_IMAGE_BYTES) { System.nanoTime() < deadline } }
    } finally {
        connection.disconnect()
    }
}

private fun readLocalImage(resolver: ContentResolver, uri: Uri): ByteArray {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    return requireNotNull(resolver.openInputStream(uri)).use { it.readImageBytes(MAX_FILE_IMAGE_BYTES) }
}

internal fun encodeImportedImage(bytes: ByteArray, maxSide: Int): String {
    val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        require(width > 0 && height > 0 && width.toLong() * height <= MAX_DECODE_IMAGE_PIXELS)
        val factor = (maxSide.toDouble() / maxOf(width, height)).coerceAtMost(1.0)
        decoder.setTargetSize((width * factor).toInt().coerceAtLeast(1), (height * factor).toInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    try {
        val maxBytes = minOf(MAX_EMBEDDED_IMAGE_CHARS * 3 / 4, if (maxSide <= 96) 18_000 else 75_000)
        var sample = bitmap
        try {
            repeat(5) {
                val output = ByteArrayOutputStream()
                if (sample.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, output) && output.size() in 1..maxBytes) {
                    return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                }
                val next = sample.scale((sample.width * 3 / 4).coerceAtLeast(1), (sample.height * 3 / 4).coerceAtLeast(1))
                if (next != sample && sample != bitmap) sample.recycle()
                sample = next
            }
            throw IOException("Image could not fit the payload")
        } finally {
            if (sample != bitmap) sample.recycle()
        }
    } finally {
        bitmap.recycle()
    }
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
                withContext(Dispatchers.IO) { encodeImportedImage(read(), maxSide) }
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
