package pl.nes0x.taskerislandintegration.host

import org.junit.Assert.*
import org.junit.Test

class EssentialsHostTest {
    private val formerHost = "730588a4e15b3726179abf13851e1bf984d6e0d3b9641e307abd286f7487436d"
    private val upstream = "85aa83a986206e5ba82d2f765c27cb1d14eb754b2150476fa4282aa15a0a1cea"

    @Test
    fun onlyOriginalPublisherIsRecognizedAndEveryHostReceivesOriginalPayload() {
        val version = "23.1"
        val original = EssentialsHost.identify(ESSENTIALS, upstream, version, 84)
        val unrecognized = EssentialsHost.identify(ESSENTIALS, formerHost, version, 84)
        assertEquals(Publisher.ORIGINAL, original.publisher)
        assertEquals(Publisher.UNKNOWN, unrecognized.publisher)
        assertEquals(Publisher.UNKNOWN, EssentialsHost.identify("other", upstream, version, 84).publisher)
        val base = mapOf("key" to "test", "dismissible" to "true")
        val item = base + mapOf("expanded_timeout_s" to "3", "on_timeout" to "remove", "on_dismiss" to "callback")
        assertEquals(base, original.compatible(item))
        assertEquals(base, unrecognized.compatible(item))
    }
}
