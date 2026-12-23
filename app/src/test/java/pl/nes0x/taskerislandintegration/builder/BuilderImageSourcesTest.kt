package pl.nes0x.taskerislandintegration.builder

import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.nes0x.islandkit.cards.ui.decodeEmbeddedImage

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuilderImageSourcesTest {
    @Test fun appRejectsImagesOutsideTheSharedPayloadLimit() {
        assertNull(decodeEmbeddedImage("A".repeat(2_000_000), 96))
    }
}
