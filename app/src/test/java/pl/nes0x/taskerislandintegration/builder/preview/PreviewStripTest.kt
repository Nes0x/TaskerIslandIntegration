package pl.nes0x.taskerislandintegration.builder.preview

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewStripTest {
    @Test fun siblingsUseLiveVisibleEntriesAndPreferLowerOverrides() {
        val entries = listOf(
            mapOf("key" to "slow", "priority" to "55"),
            mapOf("key" to "draft"),
            mapOf("key" to "urgent", "priority" to "100", "priority_override" to "12"),
            mapOf("key" to "expired", "_exp" to "100"),
            mapOf("key" to "hidden", "compact_visible" to "false"),
            mapOf("key" to "normal"),
        ).map { it + ("text" to "Label") } + listOf(mapOf("key" to "blank"))
        assertEquals(listOf("urgent", "normal", "slow"), previewSiblings(entries, "draft", 100).map { it.first.key })
    }
}
