package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Modifier.builderStepSwipe(
    previousStep: Int?,
    nextStep: Int?,
    enabled: Boolean,
    onStep: (Int) -> Unit,
): Modifier {
    val navigate by rememberUpdatedState(onStep)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    if (!enabled || WindowInsets.isImeVisible || (previousStep == null && nextStep == null)) return this
    return pointerInput(previousStep, nextStep, rtl) {
        val minimumDistance = maxOf(64.dp.toPx(), viewConfiguration.touchSlop * 3f)
        awaitEachGesture {
            // Observe after children and the form scroller so their gestures always win.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            if (down.isConsumed || down.type != PointerType.Touch) return@awaitEachGesture
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.singleOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) return@awaitEachGesture

                val delta = change.position - down.position
                if (abs(delta.y) >= viewConfiguration.touchSlop && abs(delta.y) >= abs(delta.x)) return@awaitEachGesture
                if (!change.pressed) {
                    builderSwipeTarget(delta.x, delta.y, minimumDistance, previousStep, nextStep, rtl)?.let(navigate)
                    return@awaitEachGesture
                }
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
