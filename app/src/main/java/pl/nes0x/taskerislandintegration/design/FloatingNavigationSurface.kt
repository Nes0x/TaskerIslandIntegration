package pl.nes0x.taskerislandintegration.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal val FloatingNavigationMaxWidth = 480.dp

@Composable
internal fun FloatingNavigationSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.widthIn(max = FloatingNavigationMaxWidth).fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainerHigh,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 4.dp,
        content = content,
    )
}

private val dockedNavigationShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

@Composable
internal fun DockedNavigationSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Paint through the system navigation inset; keep the actions above it or the IME.
        Surface(
            modifier = modifier.widthIn(max = FloatingNavigationMaxWidth).fillMaxWidth(),
            shape = dockedNavigationShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 4.dp,
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.displayCutout).union(WindowInsets.ime)
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
                contentAlignment = Alignment.Center,
            ) { content() }
        }
    }
}
