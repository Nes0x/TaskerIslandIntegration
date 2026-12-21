package pl.nes0x.taskerislandintegration.host

import org.junit.Assert.*
import org.junit.Test

class EssentialsHostTest {
    private val fork = "730588a4e15b3726179abf13851e1bf984d6e0d3b9641e307abd286f7487436d"
    private val upstream = "85aa83a986206e5ba82d2f765c27cb1d14eb754b2150476fa4282aa15a0a1cea"

    @Test
    fun identicalVersionNamesDoNotImplyTheSameFeatures() {
        val version = "22.1-beta.3"
        val original = EssentialsHost.identify(ESSENTIALS, upstream, version, 76)
        val modified = EssentialsHost.identify(ESSENTIALS, fork, version, 76)
        assertEquals(Publisher.ORIGINAL, original.publisher)
        assertEquals(Publisher.NES0X, modified.publisher)
        val base = mapOf("key" to "test", "dismissible" to "true")
        val item = base + mapOf("expanded_timeout_s" to "3", "on_timeout" to "remove", "on_dismiss" to "callback")
        assertEquals(base, original.compatible(item))
        assertEquals(item, modified.compatible(item))
        assertFalse(EssentialsHost.identify(ESSENTIALS, fork, version, 75).extended)
        assertFalse(EssentialsHost.identify("other", fork, version, 76).extended)
        assertFalse(EssentialsHost.identify(ESSENTIALS, null, version, 100).extended)
        assertFalse(EssentialsHost.identify(ESSENTIALS, "unknown", version, 100).extended)
    }
}
