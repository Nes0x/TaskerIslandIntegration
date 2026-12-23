package pl.nes0x.taskerislandintegration.design

import android.animation.ValueAnimator
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal val LocalAppMotionEnabled = staticCompositionLocalOf { true }

@Composable
internal fun appTabSelection(selected: Boolean): Float {
    val target = if (selected) 1f else 0f
    return if (LocalAppMotionEnabled.current) {
        animateFloatAsState(target, tween(durationMillis = 160), label = "tab selection").value
    } else target
}

@Composable
internal fun appMotionEnabled(reduceMotion: Boolean): Boolean {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor
    return !reduceMotion && (scale?.let { it > 0f } ?: ValueAnimator.areAnimatorsEnabled())
}

/** Move only the new page. Keep existing state ownership and don't leave outgoing controls active. */
@Composable
internal fun Modifier.appPageMotion(page: Int): Modifier {
    val enabled = LocalAppMotionEnabled.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var activePage by remember { mutableIntStateOf(page) }
    var direction by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(page, enabled) {
        if (!enabled) {
            activePage = page
            direction = 0
            progress.snapTo(1f)
        } else if (activePage != page) {
            direction = page.compareTo(activePage)
            progress.snapTo(0f)
            activePage = page
            progress.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
        } else if (progress.value < 1f) {
            progress.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
        }
    }

    if (!enabled) return this
    return graphicsLayer {
        val pageChanged = page != activePage
        val remaining = if (pageChanged) 1f else 1f - progress.value
        val sign = if (pageChanged) page.compareTo(activePage) else direction
        translationX = 12.dp.toPx() * sign * (if (rtl) -1 else 1) * remaining
        alpha = 1f - 0.18f * remaining
    }
}

@Composable
internal fun Modifier.appExpansionMotion(): Modifier =
    if (LocalAppMotionEnabled.current) {
        animateContentSize(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing), alignment = Alignment.TopStart)
    } else this

/** Move saved rows without keeping removed buttons in the animation. */
@Composable
internal fun LazyItemScope.appListItemMotion(modifier: Modifier = Modifier): Modifier =
    if (LocalAppMotionEnabled.current) {
        modifier.animateItem(
            fadeInSpec = tween(durationMillis = 140),
            placementSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            fadeOutSpec = null,
        )
    } else modifier
