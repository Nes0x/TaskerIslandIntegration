package pl.nes0x.taskerislandintegration.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandSurfaceKey
import com.sameerasw.island.sdk.compose.islandSnapshot
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.briefTap
import pl.nes0x.islandkit.cards.configuration.expandedPages
import pl.nes0x.islandkit.cards.configuration.withPageDetails
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.islandkit.cards.model.SurfaceContent
import pl.nes0x.islandkit.cards.model.SurfaceControls

internal data class ExpandedPreviewFrame(
    val corner: Dp,
    val width: Dp?,
    val horizontalPadding: Dp,
)

internal fun expandedPreviewFrame(info: HostInfo?): ExpandedPreviewFrame {
    val density = info?.density?.takeIf { it.isFinite() && it > 0f } ?: 1f
    val width = info?.expandedWidthPx?.takeIf { it > 0 }?.let { (it / density).dp }
    val rawCorner = info?.cornerPx ?: 0
    // Before rendering a panel, the SDK reports zeros for both width and radius.
    // Once the width is known, a zero radius can be an actual host setting.
    val corner = if (rawCorner > 0 || rawCorner == 0 && width != null) (rawCorner / density).dp else 24.dp
    val padding = info?.expandedPaddingPx?.takeIf { it > 0 }?.let { (it / density).dp.coerceIn(8.dp, 32.dp) } ?: 16.dp
    return ExpandedPreviewFrame(corner, width, padding)
}

@Composable
fun SurfaceBody(
    surfaceKey: String,
    kind: String,
    configuration: IslandConfiguration,
    info: HostInfo?,
    preview: ((gesture: String, actions: String, identifier: String, value: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    if (kind == "card") {
        BriefCardSurface(configuration, IslandSurfaceKey.cardShape(surfaceKey), info)
        return
    }
    val previewFrame = if (preview != null) expandedPreviewFrame(info) else null
    val corner = previewFrame?.corner ?: with(density) { (info?.cornerPx ?: 0).toDp() }
    val top = if (kind == CardKind.ATTACH.wire || preview != null) 0.dp else with(density) { (info?.cameraClearancePx ?: 0).toDp() }
    val hostBackground = islandBackdrop(info)
    // The host draws the Island backdrop. Paint over it only when a custom color was selected.
    val backgroundColor = panelBackground(configuration["exp_bg"])
    val foregroundColor = configuration.surfaceTextColor(backgroundColor, hostBackground)
    val customAccent = colorOf(configuration["accent"])
    val accent = customAccent ?: info?.let { Color(it.accent) } ?: Color.White
    val buttonFill = panelButtonFill(accent, customAccent)
    val buttonBackdrop = backgroundColor.compositeOver(hostBackground)
    val buttonText = contrastingButtonText(buttonFill, buttonBackdrop)
    val disabledFill = buttonFill.copy(alpha = buttonFill.alpha * 0.6f)
    val actions = ButtonDefaults.buttonColors(
        containerColor = buttonFill,
        contentColor = buttonText,
        disabledContainerColor = disabledFill,
        disabledContentColor = contrastingButtonText(disabledFill, buttonBackdrop).copy(alpha = 0.6f),
    )
    val controls = remember(configuration, kind) { SurfaceControls(configuration, kind == CardKind.BRIEF.wire) }
    val latest by rememberUpdatedState(controls)
    val noRipple = remember { MutableInteractionSource() }
    val key = controls.key
    val pages = remember(configuration["exp_pages"]) { configuration.expandedPages().orEmpty() }
    var pageIndex by remember(surfaceKey) { mutableIntStateOf(0) }
    val currentPage = pageIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
    val details = remember(configuration, currentPage, controls.showHeader) {
        val fields = pages.getOrNull(currentPage)?.let(configuration::withPageDetails) ?: configuration
        SurfaceContent(fields, controls.showHeader)
    }
    val horizontalPadding = previewFrame?.horizontalPadding ?: with(density) {
        info?.expandedPaddingPx?.takeIf { it > 0 }?.toDp()?.coerceIn(8.dp, 32.dp) ?: 16.dp
    }

    fun performGestureActions(gesture: String, actions: String, identifier: String = "", value: String = "") {
        if (preview != null) preview(gesture, actions, identifier, value)
        else IslandBridge.performGestureActions(context, surfaceKey, kind, key, gesture, actions, identifier, value, latest.data)
    }

    if (preview == null) {
        DisposableEffect(surfaceKey) {
            if (kind == CardKind.BRIEF.wire) IslandBridge.briefPageShown(surfaceKey)
            onDispose {
                if (kind == CardKind.BRIEF.wire) IslandBridge.briefPageHidden(surfaceKey)
                performGestureActions("hidden", latest.onHidden)
            }
        }
        LaunchedEffect(surfaceKey) {
            if (kind == CardKind.BRIEF.wire) performGestureActions("tap", latest.briefTap)
            performGestureActions("shown", latest.onShown)
        }
    }

    val hostEffects = if (preview == null) Modifier
        .onSizeChanged { IslandBridge.resize(surfaceKey, it.height) }
        .islandSnapshot { IslandBridge.snapshot(surfaceKey, it) }
    else Modifier

    val previewWidth = previewFrame?.width?.let {
        Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = it)
    } ?: Modifier
    Column(
        previewWidth.fillMaxWidth()
            .wrapContentHeight(align = Alignment.Top, unbounded = true)
            .then(hostEffects)
            .clip(RoundedCornerShape(corner))
            .background(if (preview != null) hostBackground else Color.Transparent)
            .background(backgroundColor)
            .clickable(interactionSource = noRipple, indication = null) {
                performGestureActions("expanded_tap", latest.onTap)
            }
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (top > 0.dp) Spacer(Modifier.height(top))
        if (pages.size > 1) {
            fun changePage(index: Int) {
                pageIndex = index
                performGestureActions("page", latest.onPage, value = (index + 1).toString())
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Button(
                    onClick = { changePage(currentPage - 1) },
                    enabled = currentPage > 0,
                    colors = actions,
                ) { Text(stringResource(KitR.string.page_previous)) }
                Text(stringResource(KitR.string.page_position, currentPage + 1, pages.size), color = foregroundColor)
                Button(
                    onClick = { changePage(currentPage + 1) },
                    enabled = currentPage < pages.lastIndex,
                    colors = actions,
                ) { Text(stringResource(KitR.string.page_next)) }
            }
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SurfaceDetails(details, foregroundColor, accent)
        }
        SurfaceInputs(
            controls, surfaceKey, preview != null, foregroundColor, accent, actions,
            onInput = { performGestureActions("input", latest.inputAction, value = it) },
            onButton = { performGestureActions("button", it.actions, it.identifier, it.value) },
        )
    }
}
