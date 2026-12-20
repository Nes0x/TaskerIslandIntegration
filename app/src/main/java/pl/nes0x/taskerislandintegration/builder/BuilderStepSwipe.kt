package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private const val HorizontalDominance = 1.5f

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
    return pointerInput(previousStep, nextStep, rtl) {
        val minimumDistance = maxOf(48.dp.toPx(), viewConfiguration.touchSlop * 3f)
        awaitEachGesture {
            // Clickable children claim down/up even for a drag. Only consumed motion
            // belongs to a slider, text selection or another child scroller.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
            if (down.type != PointerType.Touch) return@awaitEachGesture
            var horizontal = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.singleOrNull() ?: return@awaitEachGesture
                if (change.id != down.id) return@awaitEachGesture
                val delta = change.position - down.position
                if (!change.pressed) {
                    if (horizontal) {
                        change.consume()
                        builderSwipeTarget(delta.x, delta.y, minimumDistance, previousStep, nextStep, rtl)?.let(navigate)
                    }
                    return@awaitEachGesture
                }
                if (change.isConsumed) return@awaitEachGesture
                if (!horizontal) {
                    if (abs(delta.y) >= viewConfiguration.touchSlop && abs(delta.y) >= abs(delta.x)) return@awaitEachGesture
                    horizontal = abs(delta.x) > viewConfiguration.touchSlop && abs(delta.x) > abs(delta.y) * HorizontalDominance
                }
                if (horizontal) change.consume()
            }
        }
    }
}

internal fun builderSwipeTarget(
    horizontal: Float,
    vertical: Float,
    minimumDistance: Float,
    previousStep: Int?,
    nextStep: Int?,
    rtl: Boolean,
): Int? {
    if (abs(horizontal) < minimumDistance || abs(horizontal) <= abs(vertical) * HorizontalDominance) return null
    val isForward = if (rtl) horizontal > 0 else horizontal < 0
    return if (isForward) nextStep else previousStep
}
