package pl.nes0x.taskerislandintegration.configuration

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.ui.graphics.Color
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.taskerislandintegration.surface.decodeEmbeddedImage
import pl.nes0x.taskerislandintegration.surface.panelBackground

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaterialIconPngTest {
    private fun png(): ByteArray {
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.GREEN)
        return ByteArrayOutputStream().use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            it.toByteArray()
        }
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    @Test fun markPreservesAValidPngAndDoesNotMatchUnmarkedImages() {
        val image = png()
        val tagged = encode(markMaterialIcon(image))
        assertTrue(tagged.isMaterialIcon())
        assertFalse(encode(image).isMaterialIcon())
        assertFalse("not a PNG".isMaterialIcon())
        assertEquals(android.graphics.Color.GREEN, decodeEmbeddedImage(tagged, 64)?.getPixel(0, 0))
    }

    @Test fun themeColorIsTheDefaultForMaterialWithoutOverridingAnExplicitTint() {
        val image = png()
        val material = encode(markMaterialIcon(image))
        fun pill(fields: IslandConfiguration) = HostPayloadFactory.item(fields, mutableMapOf()).compact.first()
        assertEquals("accent", pill(mapOf("icon_b64" to material)).tone)
        assertEquals("none", pill(mapOf("icon_b64" to material, "icon_tone" to "none")).tone)
        assertEquals("alert", pill(mapOf("icon_b64" to material, "icon_tone" to "alert")).tone)
        assertEquals("none", pill(mapOf("icon_b64" to encode(image))).tone)
        assertEquals("none", pill(mapOf("emoji" to "⚡")).tone)
        assertEquals("accent", pill(mapOf("compact_cells" to """[{"icon_b64":"$material"}]""")).tone)
    }

    @Test fun payloadDoesNotShowAThirdStandardCell() {
        val glyph = encode(markMaterialIcon(png()))
        val cells = HostPayloadFactory.item(
            mapOf("icon_b64" to glyph, "text" to "First", "text2" to "Second"), mutableMapOf(),
        ).compact
        assertEquals(2, cells.size)
        assertEquals(listOf("First"), cells.mapNotNull { it.text })
        assertNotNull(cells.first().iconId)
    }

    @Test
    fun panelLeavesTheHostBackdropVisibleUnlessAColorWasChosen() {
        assertEquals(Color.Transparent, panelBackground(null))
        assertEquals(Color.Transparent, panelBackground("host"))
        assertEquals(Color.Transparent, panelBackground("transparent"))
        assertEquals(Color(0xFF223344), panelBackground("#223344"))
    }
}
