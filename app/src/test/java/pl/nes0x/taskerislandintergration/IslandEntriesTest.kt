package pl.nes0x.taskerislandintergration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class IslandEntriesTest {
    @Test
    fun mergeKeepsLiveFieldsAndExpiryButDiscardsCommandFields() {
        val existing = mapOf("key" to "timer", "title" to "Timer", "_exp" to "11000")
        val request = mapOf(
            "merge" to "true",
            "subtitle" to "Ready",
            "token" to "secret",
            "expand" to "true",
            "_exp" to "123",
        )

        val updated = IslandEntries.upsert(listOf(existing), "brief", "timer", request, now = 1000).single()

        assertEquals(mapOf("key" to "timer", "title" to "Timer", "subtitle" to "Ready", "_exp" to "11000"), updated)
    }

    @Test
    fun mergeDoesNotReviveAnExpiredEntry() {
        val expired = mapOf("key" to "timer", "title" to "Old", "_exp" to "1000")

        val updated = IslandEntries.upsert(
            listOf(expired), "brief", "timer", mapOf("merge" to "true", "title" to "New"), now = 1000,
        ).single()

        assertFalse(IslandEntries.isLive(expired, now = 1000))
        assertEquals(mapOf("key" to "timer", "title" to "New"), updated)
    }

    @Test
    fun upsertKeepsNewestEntriesWithinTheKindLimit() {
        val existing = (1..4).map { mapOf("key" to "brief-$it") }

        val updated = IslandEntries.upsert(existing, "brief", "new", emptyMap(), now = 1000)

        assertEquals(listOf("new", "brief-1", "brief-2", "brief-3"), updated.map { it["key"] })
    }

    @Test
    fun builderExportsTimeoutAndDismissActionsForItems() {
        val builder = BuilderState()
        builder.set("key", "timer")
        builder.set("expanded", "true")
        builder.set("expanded_timeout_s", "5")
        builder.set("on_timeout", "callback+remove")
        builder.set("dismissible", "true")
        builder.set("on_dismiss", "callback+remove")
        builder.set("tap", "ignore")
        builder.set("long_press", "ignore")
        builder.set("expanded_tap", "ignore")
        builder.set("on_open", "ignore")

        val exported = builder.spec()

        assertEquals("5", exported["expanded_timeout_s"])
        assertEquals("callback+remove", exported["on_timeout"])
        assertEquals("callback+remove", exported["on_dismiss"])
        assertEquals(listOf("timeout", "dismiss"), builder.events(allowOpen = false))
    }

    @Test
    fun timeoutCallbackUsesTheHostTimerWhenNoCustomDurationIsSet() {
        val builder = BuilderState()
        builder.set("key", "timer")
        builder.set("expanded", "true")
        builder.set("on_timeout", "callback")
        builder.set("long_press", "ignore")
        builder.set("expanded_tap", "ignore")
        builder.set("on_open", "ignore")

        assertEquals(listOf("timeout"), builder.events(allowOpen = false))
    }
}
