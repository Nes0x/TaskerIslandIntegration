package pl.nes0x.taskerislandintegration.island.model

import org.junit.Assert.*
import org.junit.Test
import pl.nes0x.taskerislandintegration.configuration.Gesture
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.Publisher

class PillTest {
    @Test fun typedSnapshotRetainsFallbacksAndExplicitTimeoutZero() {
        val fields = mutableMapOf(
            "key" to "desk", "text" to "Read", "text2" to "3", "text_tone" to "alert",
            "compact_cells" to """[{"key":"counter","text":"3","solo_only":true}]""",
            "expanded" to "tak", "expanded_timeout_s" to "0", "on_timeout" to "callback",
            "dismissible" to "false", "on_dismiss" to "remove", "placement" to "pinned",
        )
        val pill = Pill.Builder(fields).build()
        fields.clear()
        assertTrue(pill.pinned)
        assertEquals("desk.key.counter", pill.cells.single().key)
        assertTrue(pill.cells.single().soloOnly)
        assertEquals(Tone.ALERT, pill.fallbackCells.last().tone)
        assertEquals("Read", pill.line?.start)
        assertEquals(240, pill.expanded?.heightDp)
        assertEquals(0L, pill.timeoutMs)
        assertNull(pill.action(Gesture.TIMEOUT))
        assertNull(pill.action(Gesture.DISMISS))
    }

    @Test fun olderHostsReceiveOnlySupportedFieldsWithoutChangingTheDraft() {
        val profile = mapOf("key" to "draft", "expanded" to "1", "expanded_timeout_s" to "5",
            "dismissible" to "yes", "on_dismiss" to "remove", "on_timeout" to "callback")
        val legacy = EssentialsHost(Publisher.ORIGINAL, "23.1", 80)
        val current = EssentialsHost(Publisher.NES0X, "23.1", 84)
        val old = Pill.Builder(legacy.compatible(profile)).build()
        val new = Pill.Builder(current.compatible(profile)).build()
        assertNull(old.timeoutMs)
        assertNull(old.action(Gesture.DISMISS))
        assertEquals(5_000L, new.timeoutMs)
        assertEquals("remove", new.action(Gesture.DISMISS))
        assertEquals("callback", new.action(Gesture.TIMEOUT))
        assertEquals(6, profile.size)
    }
}
