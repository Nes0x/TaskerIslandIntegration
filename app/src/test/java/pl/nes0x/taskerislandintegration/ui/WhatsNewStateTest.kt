package pl.nes0x.taskerislandintegration.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewStateTest {
    private val current = WhatsNewVersion("1.7.1", 13)
    private val previous = WhatsNewVersion("1.7.0", 12)

    @Test fun anExistingInstallWithoutAMarkerShowsNotesOnce() {
        val install = WhatsNewState.Install(current, updatedInPlace = true)
        assertTrue(WhatsNewState.shouldOpen(install, observed = null))
        assertFalse(WhatsNewState.shouldOpen(install, observed = current))
    }

    @Test fun freshInstallDoesNotShowAnUpdate() {
        val install = WhatsNewState.Install(current, updatedInPlace = false)
        assertFalse(WhatsNewState.shouldOpen(install, observed = null))
    }

    @Test fun aRecordedUpgradeShowsOnlyForAReleaseWithHighlights() {
        val install = WhatsNewState.Install(current, updatedInPlace = true)
        assertTrue(WhatsNewState.shouldOpen(install, observed = previous))
        assertFalse(WhatsNewState.shouldOpen(install.copy(version = WhatsNewVersion("1.7.2", 14)), previous))
        assertFalse(WhatsNewState.shouldOpen(install.copy(version = previous.copy(code = 12)), observed = null))
        assertFalse(WhatsNewState.shouldOpen(install.copy(version = current.copy(code = 14)), current))
        assertFalse(WhatsNewState.shouldOpen(install, observed = WhatsNewVersion("1.7.2", 14)))
    }
}
