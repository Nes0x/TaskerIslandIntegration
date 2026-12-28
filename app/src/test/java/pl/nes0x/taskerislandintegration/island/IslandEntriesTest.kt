package pl.nes0x.taskerislandintegration.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.events
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.host.surfaceKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IslandEntriesTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun commandsKeepClearScopeAndSurfaceKeyDefaults() {
        val clear = IslandCommand.parse(context, mapOf("action" to " CLEAR "))
        assertEquals(CardCommand.CLEAR, clear.action)
        assertEquals(IslandEntries.kinds, clear.clearTargets)
        assertEquals(setOf("brief"), IslandCommand.parse(context, mapOf("action" to "clear", "kind" to "brief")).clearTargets)
        val remove = IslandCommand.parse(context, mapOf("action" to "remove", "kind" to "brief", "key" to "desk"))
        assertEquals("brief.desk", remove.surfaceKey)
        val set = IslandCommand.parse(context, mapOf("text" to "Ready"))
        assertEquals(CardCommand.SET, set.action)
        assertEquals("item", set.target)
        assertEquals("default", set.surfaceKey)
    }

    @Test
    fun publicationPreservesOrderAndOnlyRewritesChangedKinds() {
        val first = mapOf("key" to "a", "_exp" to "105")
        val due = mapOf("key" to "b", "_exp" to "100")
        val last = mapOf("key" to "c", "_exp" to "101")
        val overdue = mapOf("key" to "d", "_exp" to "99")
        val options = listOf(mapOf("key" to "e", "_exp" to "invalid"))
        val stored = mapOf("item" to listOf(first, due, last, overdue), "brief" to listOf(due), "option" to options)
        val reads = mutableListOf<String>()
        val plan = IslandEntries.publication(100) { reads.add(it); stored[it].orEmpty() }

        assertEquals(IslandEntries.kinds.toList(), reads)
        assertEquals(listOf("item" to due, "item" to overdue, "brief" to due), plan.expired)
        assertEquals(mapOf("item" to listOf(first, last), "brief" to emptyList()), plan.changes)
        assertSame(last, plan.live.getValue("item").last())
        assertSame(options, plan.live["option"])
        assertEquals(101L, plan.nextExpiry)

        val repeated = IslandEntries.publication(100) { plan.live.getValue(it) }
        assertEquals(emptyMap<String, List<IslandConfiguration>>(), repeated.changes)
        assertEquals(emptyList<Pair<String, IslandConfiguration>>(), repeated.expired)
        val finalPlan = IslandEntries.publication(105) { repeated.live.getValue(it) }
        assertEquals(null, finalPlan.nextExpiry)
    }

    @Test
    fun upsertRemovesDuplicatesAndHonorsSingleAttachmentLimit() {
        val firstEntry = mapOf("key" to "a")
        val secondEntry = mapOf("key" to "b")
        val entries = listOf(firstEntry, secondEntry, firstEntry)
        assertEquals(listOf(firstEntry, secondEntry), IslandEntries.upsert(entries, "brief", "a", emptyMap(), 0))
        assertEquals(listOf(secondEntry), IslandEntries.upsert(entries, "attach", "b", emptyMap(), 0))
    }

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
        builder.setField("key", "timer")
        builder.setField("expanded", "true")
        builder.setField("expanded_timeout_s", "5")
        builder.setField("on_timeout", "callback+remove")
        builder.setField("dismissible", "true")
        builder.setField("on_dismiss", "callback+remove")
        builder.setField("tap", "ignore")
        builder.setField("long_press", "ignore")
        builder.setField("expanded_tap", "ignore")
        builder.setField("on_open", "ignore")

        val exported = builder.buildConfiguration()

        assertEquals("5", exported["expanded_timeout_s"])
        assertEquals("callback+remove", exported["on_timeout"])
        assertEquals("callback+remove", exported["on_dismiss"])
        assertEquals(listOf("timeout", "dismiss"), builder.events(context, allowOpen = false))
    }

    @Test
    fun timeoutCallbackUsesTheHostTimerWhenNoCustomDurationIsSet() {
        val builder = BuilderState()
        builder.setField("key", "timer")
        builder.setField("expanded", "true")
        builder.setField("on_timeout", "callback")
        builder.setField("long_press", "ignore")
        builder.setField("expanded_tap", "ignore")
        builder.setField("on_open", "ignore")

        assertEquals(listOf("timeout"), builder.events(context, allowOpen = false))
    }
}
