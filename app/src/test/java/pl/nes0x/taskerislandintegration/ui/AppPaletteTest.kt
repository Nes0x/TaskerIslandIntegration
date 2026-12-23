package pl.nes0x.taskerislandintegration.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test
import pl.nes0x.taskerislandintegration.design.AppPalette
import pl.nes0x.taskerislandintegration.design.appPaletteColors
import pl.nes0x.taskerislandintegration.design.colorHex
import pl.nes0x.taskerislandintegration.design.pickerHexColor

class AppPaletteTest {
    @Test fun palettesKeepTextLegibleInBothModes() {
        for (dark in listOf(false, true)) {
            val forest = appPaletteColors(AppPalette.FOREST, dark)
            for (palette in listOf(AppPalette.OCEAN, AppPalette.LAVENDER, AppPalette.ROSE, AppPalette.GRAPHITE)) {
                val scheme = appPaletteColors(palette, dark)
                assertNotEquals(forest.primary, scheme.primary)
                assertEquals(forest.error, scheme.error)
                assertTrue(ratio(scheme.onSurface, scheme.surface) >= 4.5f)
                assertTrue(ratio(scheme.onPrimary, scheme.primary) >= 4.5f)
                assertTrue(ratio(scheme.onSecondaryContainer, scheme.secondaryContainer) >= 4.5f)
            }
        }
    }

    @Test fun customColorsKeepContrastEvenWhenTheirSeedIsNearTheSurfaceTone() {
        for (color in listOf(Color.Black, Color.White, Color(0xFF367CB1), Color(0xFFFF135C))) {
            for (dark in listOf(false, true)) {
                val scheme = appPaletteColors(AppPalette.CUSTOM, dark, color)
                assertTrue(ratio(scheme.primary, scheme.surfaceContainerHighest) >= 4.5f)
                assertTrue(ratio(scheme.onPrimary, scheme.primary) >= 4.5f)
            }
        }
    }

    @Test fun hexSupportsAllRgbValuesAndOptionalFormOpacity() {
        assertEquals("#AF125C", colorHex(requireNotNull(pickerHexColor("af125c", allowAlpha = false))))
        assertEquals("#6B053A85", colorHex(requireNotNull(pickerHexColor("#6B053A85", allowAlpha = true))))
        assertNull(pickerHexColor("#6B053A85", allowAlpha = false))
        assertNull(pickerHexColor("%card_color", allowAlpha = true))
    }

    private fun ratio(foreground: Color, background: Color): Float {
        val fg = foreground.luminance()
        val bg = background.luminance()
        return (maxOf(fg, bg) + 0.05f) / (minOf(fg, bg) + 0.05f)
    }
}
