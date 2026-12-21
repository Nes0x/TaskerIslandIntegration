package pl.nes0x.taskerislandintegration.builder

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import javax.net.ssl.HttpsURLConnection
import pl.nes0x.taskerislandintegration.configuration.MAX_EMBEDDED_IMAGE_CHARS

private const val MAX_FILE_IMAGE_BYTES = 24 * 1024 * 1024
private const val MAX_WEB_IMAGE_BYTES = 8 * 1024 * 1024
private const val MAX_DECODE_IMAGE_PIXELS = 100_000_000L
internal const val MAX_IMAGE_URL_LENGTH = 4096

/** Copies only to memory; callers retain the small encoded image, never the source URI or bytes. */
internal fun InputStream.readImageBytes(maxBytes: Int, withinDeadline: () -> Boolean = { true }): ByteArray {
    val data = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (withinDeadline()) {
        if (Thread.currentThread().isInterrupted) throw InterruptedException()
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

internal fun readOnlineImage(url: URL): ByteArray {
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

internal fun readLocalImage(resolver: ContentResolver, uri: Uri): ByteArray {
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
            for (attempt in 1..5) {
                val output = ByteArrayOutputStream()
                if (sample.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, output) && output.size() in 1..maxBytes) {
                    return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                }
                if (attempt == 5) break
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
