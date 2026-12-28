package pl.nes0x.taskerislandintegration.updates

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class StableReleaseTest {
    private fun release(version: String) = JSONObject("""
        {"tag_name":"v$version","draft":false,"prerelease":false,
         "assets":[{"name":"SHA256SUMS.txt"},{"name":"TaskerIslandIntegration-$version.apk"}]}
    """)

    @Test fun rejectsOversizedMetadataWithoutTruncatingValidResponses() {
        val content = "x".repeat(1_048_576)
        assertEquals(content, readReleaseMetadata(content.reader()))
        assertThrows(IllegalArgumentException::class.java) {
            readReleaseMetadata((content + "x").reader())
        }
    }

    @Test fun patchUpdateIsOfferedOnlyAfterStablePublication() {
        val patch = release("1.4.1")
        assertEquals("1.4.1", newerVersion("1.4.0", patch))
        assertNull(newerVersion("1.4.1", patch))
        assertThrows(IllegalArgumentException::class.java) {
            newerVersion("1.4.0", patch.put("draft", true))
        }
    }

    @Test fun comparesNumericComponentsAndPadsMissingZeros() {
        assertEquals("1.10", newerVersion("1.9.9", release("1.10")))
        assertEquals("1.1.1", newerVersion("1.1", release("1.1.1")))
        assertNull(newerVersion("1.1.0", release("1.1")))
        assertNull(newerVersion("2.0", release("1.99")))
    }

    @Test fun rejectsUnpublishedBuildsUnexpectedTagsAndMissingApks() {
        for (invalid in listOf(
            release("2").put("draft", true), release("2").put("prerelease", true),
            release("2-build.5"), release("2/path"), release("2").put("assets", release("1").getJSONArray("assets"))
        )) {
            assertThrows(IllegalArgumentException::class.java) { newerVersion("1", invalid) }
        }
    }
}
