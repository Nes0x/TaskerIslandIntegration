package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandCardShape
import com.sameerasw.island.sdk.IslandSurfaceKey
import com.sameerasw.island.sdk.compose.islandSnapshot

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

@OptIn(ExperimentalLayoutApi::class)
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
    val top = if (kind == "attach" || preview != null) 0.dp else with(density) { (info?.cameraClearancePx ?: 0).toDp() }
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
    val latestConfiguration by rememberUpdatedState(configuration)
    val noRipple = remember { MutableInteractionSource() }
    val key = configuration.stringValue("key")
    val pages = remember(configuration["exp_pages"]) { configuration.expandedPages().orEmpty() }
    var pageIndex by remember(surfaceKey) { mutableIntStateOf(0) }
    val currentPage = pageIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
    val details = pages.getOrNull(currentPage)?.let(configuration::withPageDetails) ?: configuration
    val horizontalPadding = previewFrame?.horizontalPadding ?: with(density) {
        info?.expandedPaddingPx?.takeIf { it > 0 }?.toDp()?.coerceIn(8.dp, 32.dp) ?: 16.dp
    }

    fun performGestureActions(gesture: String, actions: String, identifier: String = "", value: String = "") {
        if (preview != null) preview(gesture, actions, identifier, value)
        else IslandBridge.performGestureActions(context, surfaceKey, kind, key, gesture, actions, identifier, value, latestConfiguration.stringValue("data"))
    }

    if (preview == null) {
        DisposableEffect(surfaceKey) {
            if (kind == "brief") IslandBridge.briefPageShown(surfaceKey)
            onDispose {
                if (kind == "brief") IslandBridge.briefPageHidden(surfaceKey)
                performGestureActions("hidden", latestConfiguration.stringValue("on_hidden"))
            }
        }
        LaunchedEffect(surfaceKey) {
            if (kind == "brief") performGestureActions("tap", latestConfiguration.briefTap())
            performGestureActions("shown", latestConfiguration.stringValue("on_shown"))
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
                performGestureActions("expanded_tap", latestConfiguration["expanded_tap"] ?: "callback")
            }
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (top > 0.dp) Spacer(Modifier.height(top))
        if (pages.size > 1) {
            fun changePage(index: Int) {
                pageIndex = index
                performGestureActions("page", latestConfiguration.stringValue("on_page"), value = (index + 1).toString())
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
                ) { Text(stringResource(R.string.page_previous)) }
                Text("${currentPage + 1} / ${pages.size}", color = foregroundColor)
                Button(
                    onClick = { changePage(currentPage + 1) },
                    enabled = currentPage < pages.lastIndex,
                    colors = actions,
                ) { Text(stringResource(R.string.page_next)) }
            }
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SurfaceDetails(kind, details, foregroundColor, accent)
        }

        configuration["exp_input"]?.let { hint ->
            var value by remember(surfaceKey) { mutableStateOf("") }
            fun submit() {
                performGestureActions("input", latestConfiguration["input_action"] ?: "callback", value = value)
                if (!latestConfiguration.isDisabled("input_clear")) value = ""
            }
            if (preview == null) {
                DisposableEffect(surfaceKey) {
                    onDispose { IslandBridge.setTextInput(surfaceKey, false) }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value, onValueChange = { value = it },
                    placeholder = { Text(hint, color = foregroundColor.copy(alpha = 0.65f)) }, singleLine = true,
                    modifier = Modifier.weight(1f).onFocusChanged {
                        if (preview == null) IslandBridge.setTextInput(surfaceKey, it.isFocused)
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = foregroundColor, unfocusedTextColor = foregroundColor, cursorColor = accent),
                )
                Button(
                    onClick = ::submit,
                    colors = actions,
                ) { Text(configuration.stringValue("exp_input_button").ifBlank { "OK" }) }
            }
        }

        val buttons = remember(configuration["exp_buttons"]) { SurfaceButton.parse(configuration.stringValue("exp_buttons")) }
        if (buttons.isNotEmpty()) {
            val columns = (configuration.integerOrNull("exp_button_columns") ?: if (kind == "brief") 2 else 4).coerceIn(1, 4)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = columns,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                buttons.forEach { button ->
                    Button(
                        onClick = { performGestureActions("button", button.actions, button.identifier, button.value) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        colors = actions,
                    ) { Text(button.label, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

@Composable
private fun BriefCardSurface(configuration: IslandConfiguration, shape: String, info: HostInfo?) {
    val vertical = shape == IslandCardShape.SQUARE
    val background = panelBackground(configuration["exp_bg"])
    val foreground = configuration.surfaceTextColor(background, islandBackdrop(info))
    val accent = colorOf(configuration["accent"]) ?: info?.let { Color(it.accent) } ?: Color.White
    val title = configuration.stringValue("exp_title")
        .ifBlank { configuration.stringValue("title").ifBlank { configuration.stringValue("text") } }
    val subtitle = configuration.stringValue("exp_body").ifBlank { configuration.stringValue("subtitle") }
    val headerIcon = configuration.stringValue("exp_icon_b64")
    val panelImage = configuration.stringValue("exp_image_b64")
    val standardIcon = configuration.stringValue("icon_b64")
    val standardEmoji = configuration.stringValue("emoji")
    val detailsIcon = remember(headerIcon, panelImage) {
        decodeEmbeddedImage(headerIcon, 64)?.let { it to headerIcon } ?: decodeEmbeddedImage(panelImage, 256)?.let { it to panelImage }
    }
    val regularIcon = remember(standardIcon, standardEmoji, detailsIcon == null) {
        if (detailsIcon == null) HostPayloadFactory.iconBitmap(standardEmoji, standardIcon) else null
    }
    val headerEmoji = configuration.stringValue("exp_emoji")
    val showHeaderEmoji = detailsIcon == null && headerEmoji.isNotBlank()
    val iconFilter = when {
        detailsIcon != null -> if (detailsIcon.second.isMaterialIcon()) ColorFilter.tint(accent) else null
        else -> briefIconFilter(configuration["tone"]?.takeIf { it.isNotBlank() } ?: defaultPillIconTone(standardIcon), accent)
    }
    val mainIcon = if (showHeaderEmoji) null else detailsIcon?.first ?: regularIcon
    val trailingImage = configuration.stringValue("trailing_icon_b64")
    val trailingEmoji = configuration.stringValue("trailing_emoji")
    val trailingBitmap = remember(trailingImage, trailingEmoji) { HostPayloadFactory.iconBitmap(trailingEmoji, trailingImage) }
    val trailingText = configuration.stringValue("trailing_text").take(16)
    val trailingFilter = briefIconFilter(
        configuration["trailing_tone"]?.takeIf { it.isNotBlank() } ?: defaultPillIconTone(trailingImage), accent,
    )
    val progress = configuration.integerOrNull("exp_progress")
    val progressLabel = configuration.stringValue("exp_progress_label")

    Box(
        Modifier.fillMaxSize().background(background).padding(if (vertical) 10.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (vertical) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            ) {
                mainIcon?.let { Image(it.asImageBitmap(), null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)), colorFilter = iconFilter) }
                if (showHeaderEmoji) Text(headerEmoji, fontSize = 28.sp)
                BriefCardText(title, subtitle, progress, progressLabel, accent, foreground, Modifier.fillMaxWidth(), vertical)
                BriefTrailing(trailingBitmap, trailingText, foreground, trailingFilter)
            }
        } else {
            Row(
                Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                mainIcon?.let { Image(it.asImageBitmap(), null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)), colorFilter = iconFilter) }
                if (showHeaderEmoji) Text(headerEmoji, fontSize = 24.sp)
                BriefCardText(title, subtitle, progress, progressLabel, accent, foreground, Modifier.weight(1f), vertical)
                BriefTrailing(trailingBitmap, trailingText, foreground, trailingFilter)
            }
        }
    }
}

@Composable
private fun briefIconFilter(tone: String?, accent: Color): ColorFilter? = when (tone?.lowercase()) {
    "none" -> null
    "alert" -> ColorFilter.tint(MaterialTheme.colorScheme.error)
    else -> ColorFilter.tint(accent)
}

@Composable
private fun BriefTrailing(bitmap: android.graphics.Bitmap?, text: String, foreground: Color, tint: ColorFilter?) {
    if (bitmap == null && text.isBlank()) return
    Row(Modifier.widthIn(max = 86.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.size(16.dp), colorFilter = tint) }
        if (text.isNotBlank()) Text(text, color = foreground, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BriefCardText(
    title: String,
    subtitle: String,
    progress: Int?,
    progressLabel: String,
    accent: Color,
    foreground: Color,
    modifier: Modifier,
    vertical: Boolean,
) {
    Column(
        modifier,
        horizontalAlignment = if (vertical) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (title.isNotBlank()) {
            Text(title, color = foreground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (subtitle.isNotBlank()) {
            Text(subtitle, color = foreground.copy(alpha = 0.78f), fontSize = 12.sp, maxLines = if (vertical) 3 else 2, overflow = TextOverflow.Ellipsis)
        }
        if (progress != null && progressLabel.isNotBlank()) {
            Text(progressLabel, color = foreground.copy(alpha = 0.78f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        progress?.let {
            LinearProgressIndicator(
                progress = { it.coerceIn(0, 100) / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = accent,
                trackColor = foreground.copy(alpha = 0.15f),
            )
        }
    }
}

internal fun islandBackdrop(info: HostInfo?) = if (info?.darkTheme == false) Color.White else Color.Black

internal fun IslandConfiguration.surfaceTextColor(background: Color, backdrop: Color) =
    colorOf(this["exp_text_color"]) ?: contrastingButtonText(background, backdrop)

internal fun panelBackground(value: String?): Color = colorOf(value) ?: Color.Transparent

/** Built-in Island panels use a subtle background, not a solid white button. */
internal fun panelButtonFill(accent: Color, customAccent: Color?): Color =
    customAccent ?: accent.copy(alpha = accent.alpha * 0.2f)

internal fun contrastingButtonText(fill: Color, backdrop: Color): Color {
    val luminance = fill.compositeOver(backdrop).luminance()
    val contrastWithBlack = (luminance + 0.05f) / 0.05f
    val contrastWithWhite = 1.05f / (luminance + 0.05f)
    return if (contrastWithBlack >= contrastWithWhite) Color.Black else Color.White
}

@Composable
private fun SurfaceDetails(kind: String, configuration: IslandConfiguration, foregroundColor: Color, accent: Color) {
    val showHeader = kind == "brief" && !configuration.isDisabled("page_header")
    val title = configuration.stringValue("exp_title").ifBlank { if (showHeader) configuration.stringValue("title").ifBlank { configuration.stringValue("text") } else "" }
    val body = configuration.stringValue("exp_body").ifBlank { if (showHeader) configuration.stringValue("subtitle") else "" }
    val headerIcon = configuration.stringValue("exp_icon_b64")
    val headerBitmap = remember(headerIcon) { decodeEmbeddedImage(headerIcon, 64) }
    if (headerBitmap != null) Image(
        headerBitmap.asImageBitmap(), null, Modifier.size(40.dp),
        colorFilter = if (headerIcon.isMaterialIcon()) ColorFilter.tint(accent) else null,
    )
    else configuration["exp_emoji"]?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 40.sp) }
    if (title.isNotBlank()) Text(title, color = foregroundColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    if (body.isNotBlank()) Text(body, color = foregroundColor.copy(alpha = 0.8f), fontSize = 15.sp)

    val image = configuration.stringValue("exp_image_b64")
    if (image.isNotBlank()) {
        val bitmap = remember(image) { decodeEmbeddedImage(image, 1024) }
        bitmap?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(12.dp)))
        }
    }

    configuration.integerOrNull("exp_progress")?.let { progress ->
        configuration["exp_progress_label"]?.takeIf { it.isNotBlank() }?.let { Text(it, color = foregroundColor.copy(alpha = 0.8f), fontSize = 13.sp) }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = accent,
            trackColor = foregroundColor.copy(alpha = 0.15f),
        )
    }

    val rows = remember(configuration["exp_rows"]) { pairs(configuration.stringValue("exp_rows"), "label", "value") }
    rows.forEach { (label, value) ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f), color = foregroundColor.copy(alpha = 0.7f), fontSize = 14.sp)
            Text(value, color = foregroundColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
