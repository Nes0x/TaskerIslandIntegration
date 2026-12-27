package pl.nes0x.taskerislandintegration.builder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.nes0x.islandkit.cards.ui.R as KitR

class BuilderVisibilityGuidanceTest {
    @Test fun disablingTheBriefPageDoesNotDisableCustomCardContentOrCardTap() {
        val card = mapOf(
            "page" to "false",
            "draws_content" to "true",
            "exp_title" to "Weather",
            "exp_progress" to "25",
            "card_tap" to "callback",
        )
        assertNull(visibilityConflict("brief", card))
        assertEquals(
            KitR.string.warn_page,
            visibilityConflict("brief", card + ("exp_buttons" to """[{"label":"Run"}]""")),
        )
    }

    @Test fun disablingBothCompactSurfacesIsValidWhenThePanelCanOpen() {
        val hidden = mapOf("compact_visible" to "false", "line_visible" to "false")
        assertNull(visibilityConflict("item", hidden + ("expanded" to "true")))
        assertEquals(KitR.string.warn_both_hidden, visibilityConflict("item", hidden))
    }
}
