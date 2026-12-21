package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private const val AxisDominance = 1.5f

@Composable
internal fun Modifier.builderStepSwipe(
    previousStep: Int?,
    nextStep: Int?,
    enabled: Boolean,
    onStep: (Int) -> Unit,
): Modifier {
    val navigate by rememberUpdatedState(onStep)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    if (!enabled || (previousStep == null && nextStep == null)) return this
    return builderAxisSwipe(SwipeAxis.Horizontal, previousStep, nextStep, rtl) { delta, minimumDistance ->
        builderSwipeTarget(delta.x, delta.y, minimumDistance, previousStep, nextStep, rtl)?.let(navigate)
    }
}

@Composable
internal fun Modifier.builderCollapsedPreviewSwipe(onExpand: () -> Unit): Modifier {
    val expand by rememberUpdatedState(onExpand)
    return builderAxisSwipe(SwipeAxis.Vertical) { delta, minimumDistance ->
        if (changesBuilderPreview(delta.x, delta.y, minimumDistance, expanded = false)) expand()
    }
}

@Composable
internal fun Modifier.builderExpandedPreviewSwipe(scroll: ScrollState, onCollapse: () -> Unit): Modifier {
    val collapse by rememberUpdatedState(onCollapse)
    return pointerInput(scroll) {
        val slop = viewConfiguration.touchSlop
        val minimumDistance = maxOf(48.dp.toPx(), slop * 3f)
        val quickSpeed = 500.dp.toPx()
        awaitEachGesture {
            // Initial pass reaches releases before preview buttons. In a tall card,
            // leave motion unconsumed so the inner scroll can handle ordinary drags.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type != PointerType.Touch) return@awaitEachGesture
            val scrollable = scroll.canScrollForward || scroll.canScrollBackward
            var upward = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.singleOrNull() ?: return@awaitEachGesture
                if (change.id != down.id) return@awaitEachGesture
                val delta = change.position - down.position
                val elapsed = change.uptimeMillis - down.uptimeMillis
                if (!change.pressed) {
                    if (upward && collapsesExpandedBuilderPreview(
                            delta.x, delta.y, minimumDistance, elapsed, quickSpeed, scrollable,
                        )
                    ) {
                        change.consume()
                        collapse()
                    }
                    return@awaitEachGesture
                }
                if (!upward) {
                    if (elapsed >= viewConfiguration.longPressTimeoutMillis ||
                        delta.y >= slop || (abs(delta.x) >= slop && abs(delta.x) >= abs(delta.y))
                    ) return@awaitEachGesture
                    upward = -delta.y > slop && -delta.y > abs(delta.x) * AxisDominance
                }
                if (upward && !scrollable) change.consume()
            }
        }
    }
}

private enum class SwipeAxis { Horizontal, Vertical }

private fun Modifier.builderAxisSwipe(
    axis: SwipeAxis,
    vararg keys: Any?,
    onSwipe: (Offset, Float) -> Unit,
): Modifier = pointerInput(axis, *keys) {
    val slop = viewConfiguration.touchSlop
    val minimumDistance = maxOf(48.dp.toPx(), slop * 3f)
    awaitEachGesture {
        // Clickable children claim down/up even for a drag. Only consumed motion
        // belongs to a slider, text selection or another child scroller.
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
        if (down.type != PointerType.Touch) return@awaitEachGesture
        var claimed = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.singleOrNull() ?: return@awaitEachGesture
            if (change.id != down.id) return@awaitEachGesture
            val delta = change.position - down.position
            if (!change.pressed) {
                if (claimed) {
                    change.consume()
                    onSwipe(delta, minimumDistance)
                }
                return@awaitEachGesture
            }
            if (change.isConsumed) return@awaitEachGesture
            if (!claimed) {
                val main = abs(if (axis == SwipeAxis.Horizontal) delta.x else delta.y)
                val cross = abs(if (axis == SwipeAxis.Horizontal) delta.y else delta.x)
                if (cross >= slop && cross >= main) return@awaitEachGesture
                claimed = main > slop && main > cross * AxisDominance
            }
            if (claimed) change.consume()
        }
    }
}

private fun isDominantSwipe(main: Float, cross: Float, minimumDistance: Float): Boolean =
    abs(main) >= minimumDistance && abs(main) > abs(cross) * AxisDominance

internal fun builderSwipeTarget(
    horizontal: Float,
    vertical: Float,
    minimumDistance: Float,
    previousStep: Int?,
    nextStep: Int?,
    rtl: Boolean,
): Int? {
    if (!isDominantSwipe(horizontal, vertical, minimumDistance)) return null
    val isForward = if (rtl) horizontal > 0 else horizontal < 0
    return if (isForward) nextStep else previousStep
}

internal fun changesBuilderPreview(
    horizontal: Float,
    vertical: Float,
    minimumDistance: Float,
    expanded: Boolean,
): Boolean = isDominantSwipe(vertical, horizontal, minimumDistance) &&
    (if (expanded) vertical < 0 else vertical > 0)

internal fun collapsesExpandedBuilderPreview(
    horizontal: Float,
    vertical: Float,
    minimumDistance: Float,
    elapsedMillis: Long,
    quickSpeed: Float,
    scrollable: Boolean,
): Boolean = changesBuilderPreview(horizontal, vertical, minimumDistance, expanded = true) &&
    (!scrollable || (elapsedMillis in 1L..300L && -vertical * 1000f / elapsedMillis >= quickSpeed))
