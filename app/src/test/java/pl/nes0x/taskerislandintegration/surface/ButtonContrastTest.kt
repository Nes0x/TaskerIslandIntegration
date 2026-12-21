package pl.nes0x.taskerislandintegration.surface

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonContrastTest {
    @Test
    fun defaultButtonUsesSubtleIslandFillInsteadOfSolidWhite() {
        val fill = panelButtonFill(Color.White, customAccent = null)
        assertEquals(Color.White.copy(alpha = 0.2f), fill)
        assertEquals(Color.White, contrastingButtonText(fill, Color.Black))
        val musicAccent = Color(0xFFFF9966)
        assertEquals(musicAccent.copy(alpha = 0.2f), panelButtonFill(musicAccent, customAccent = null))
        assertEquals(musicAccent, panelButtonFill(Color.White, customAccent = musicAccent))
    }

    @Test
    fun customCardAndPanelTextFollowTheVisibleBackground() {
        val auto = emptyMap<String, String>()
        assertEquals(Color.Black, auto.surfaceTextColor(Color.White, Color.Black))
        assertEquals(Color.White, auto.surfaceTextColor(Color.Black, Color.White))
        assertEquals(Color.White, auto.surfaceTextColor(Color.Transparent, islandBackdrop(null)))
    }

    @Test
    fun whiteAndMintAccentsUseDarkLabels() {
        assertEquals(Color.Black, contrastingButtonText(Color.White, Color.Black))
        assertEquals(Color.Black, contrastingButtonText(Color(0xFF80CBC4), Color.Black))
        assertEquals(Color.White, contrastingButtonText(Color(0xFF29235C), Color.Black))
    }

    @Test
    fun translucentAccentsUseTheVisibleFill() {
        val translucent = Color.White.copy(alpha = 0.1f)
        assertEquals(Color.White, contrastingButtonText(translucent, Color.Black))
        assertEquals(Color.Black, contrastingButtonText(translucent, Color.White))
    }

    @Test
    fun grayscaleAccentsMeetTheMinimumTextContrast() {
        for (shade in 0..255) {
            val fill = Color(shade, shade, shade)
            val label = contrastingButtonText(fill, Color.Black)
            val lighter = maxOf(fill.luminance(), label.luminance())
            val darker = minOf(fill.luminance(), label.luminance())
            assertTrue("Gray $shade", (lighter + 0.05f) / (darker + 0.05f) >= 4.5f)
        }
    }
}
