package pl.nes0x.taskerislandintegration.configuration

import android.util.Base64
import java.nio.ByteBuffer
import java.util.zip.CRC32

// Carry the icon source inside the PNG, so saved JSON and Tasker bundles need no new fields.
private const val AFTER_PNG_HEADER = 33 // PNG signature + IHDR chunk.
private val materialIconChunk = run {
    val typeAndText = "tEXtTaskerIslandIcon\u0000material".encodeToByteArray()
    val checksum = CRC32().apply { update(typeAndText) }
    ByteBuffer.allocate(typeAndText.size + 8)
        .putInt(typeAndText.size - 4)
        .put(typeAndText)
        .putInt(checksum.value.toInt())
        .array()
}
private val taggedPrefixChars = ((AFTER_PNG_HEADER + materialIconChunk.size + 2) / 3) * 4

internal fun markMaterialIcon(png: ByteArray): ByteArray =
    png.copyOfRange(0, AFTER_PNG_HEADER) + materialIconChunk + png.copyOfRange(AFTER_PNG_HEADER, png.size)

internal fun String.isMaterialIcon(): Boolean {
    if (length < taggedPrefixChars || !startsWith("iVBORw0KGgo")) return false
    val prefix = try {
        Base64.decode(substring(0, taggedPrefixChars), Base64.DEFAULT)
    } catch (_: IllegalArgumentException) {
        return false
    }
    return prefix.size >= AFTER_PNG_HEADER + materialIconChunk.size &&
        materialIconChunk.indices.all { prefix[AFTER_PNG_HEADER + it] == materialIconChunk[it] }
}

internal fun defaultPillIconTone(image: String): String = if (image.isMaterialIcon()) "accent" else "none"
