package pl.nes0x.taskerislandintegration.surface

import androidx.compose.ui.unit.dp
import com.sameerasw.island.sdk.HostInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpandedPreviewFrameTest {
    private val connected = HostInfo(hostPackage = "com.sameerasw.essentials", density = 2f)

    @Test fun missingLayoutUsesTheDefaultRoundedPanel() {
        for (info in listOf(null, connected)) {
            val frame = expandedPreviewFrame(info)
            assertEquals(24.dp, frame.corner)
            assertNull(frame.width)
            assertEquals(16.dp, frame.horizontalPadding)
        }
    }

    @Test fun takesWidthPaddingAndRadiusFromTheHostLayout() {
        val frame = expandedPreviewFrame(connected.copy(
            expandedWidthPx = 440, expandedPaddingPx = 44, cornerPx = 64,
        ))
        assertEquals(220.dp, frame.width)
        assertEquals(22.dp, frame.horizontalPadding)
        assertEquals(32.dp, frame.corner)
    }

    @Test fun aMeasuredSquareCornerIsDifferentFromMissingGeometry() {
        val frame = expandedPreviewFrame(connected.copy(expandedWidthPx = 440, cornerPx = 0))
        assertEquals(0.dp, frame.corner)
    }
}
