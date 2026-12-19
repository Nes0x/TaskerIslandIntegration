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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandCardShape
import com.sameerasw.island.sdk.IslandSurfaceKey
import com.sameerasw.island.sdk.compose.islandSnapshot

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
    val corner = with(density) { (info?.cornerPx ?: 0).toDp() }
    val top = if (kind == "attach" || preview != null) 0.dp else with(density) { (info?.cameraClearancePx ?: 0).toDp() }
    val hostBackground = if (info?.darkTheme == false) Color.White else Color.Black
    val transparent = kind == "attach" || configuration.stringValue("exp_bg").equals("host", true)
    val backgroundColor = colorOf(configuration["exp_bg"]) ?: if (transparent) Color.Transparent else Color.Black
    val foregroundColor = colorOf(configuration["exp_text_color"]) ?: contrastingButtonText(backgroundColor, hostBackground)
    val accent = colorOf(configuration["accent"]) ?: info?.let { Color(it.accent) } ?: Color(0xFF80CBC4)
    val buttonText = contrastingButtonText(accent, backgroundColor.compositeOver(hostBackground))
    val latestConfiguration by rememberUpdatedState(configuration)
    val noRipple = remember { MutableInteractionSource() }
    val key = configuration.stringValue("key")
    val pages = remember(configuration["exp_pages"]) { configuration.expandedPages().orEmpty() }
    var pageIndex by remember(surfaceKey) { mutableIntStateOf(0) }
    val currentPage = pageIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
    val details = pages.getOrNull(currentPage)?.let(configuration::withPageDetails) ?: configuration
    val horizontalPadding = with(density) {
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

    Column(
        Modifier.fillMaxWidth()
            .wrapContentHeight(align = Alignment.Top, unbounded = true)
            .then(hostEffects)
            .clip(RoundedCornerShape(corner))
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
                if (preview == null || "on_page" in latestConfiguration) performGestureActions("page", latestConfiguration.stringValue("on_page"), value = (index + 1).toString())
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Button(
                    onClick = { changePage(currentPage - 1) },
                    enabled = currentPage > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonText),
                ) { Text(stringResource(R.string.page_previous)) }
                Text("${currentPage + 1} / ${pages.size}", color = foregroundColor)
                Button(
                    onClick = { changePage(currentPage + 1) },
                    enabled = currentPage < pages.lastIndex,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonText),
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
                if (!latestConfiguration.stringValue("input_clear").equals("false", true)) value = ""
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
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonText),
                ) { Text(configuration["exp_input_button"] ?: "OK") }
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
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonText),
                    ) { Text(button.label, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

@Composable
private fun BriefCardSurface(configuration: IslandConfiguration, shape: String, info: HostInfo?) {
    val vertical = shape == IslandCardShape.SQUARE
    val foreground = colorOf(configuration["exp_text_color"])
        ?: if (info?.darkTheme == false) Color.Black else Color.White
    val accent = colorOf(configuration["accent"]) ?: info?.let { Color(it.accent) } ?: Color(0xFF80CBC4)
    val background = colorOf(configuration["exp_bg"]) ?: Color.Transparent
    val title = configuration.stringValue("exp_title")
        .ifBlank { configuration.stringValue("title").ifBlank { configuration.stringValue("text") } }
    val subtitle = configuration.stringValue("exp_body").ifBlank { configuration.stringValue("subtitle") }
    val headerIcon = configuration.stringValue("exp_icon_b64")
    val imageData = configuration.stringValue("exp_image_b64").ifBlank { configuration.stringValue("icon_b64") }
    val image = remember(headerIcon, imageData) {
        decodeEmbeddedImage(headerIcon, 64) ?: decodeEmbeddedImage(imageData, 256)
    }
    val emoji = configuration.stringValue("exp_emoji").ifBlank { configuration.stringValue("emoji") }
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
                image?.let { Image(it.asImageBitmap(), null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))) }
                    ?: emoji.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 28.sp) }
                BriefCardText(title, subtitle, progress, progressLabel, accent, foreground, Modifier.fillMaxWidth(), vertical)
            }
        } else {
            Row(
                Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                image?.let { Image(it.asImageBitmap(), null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) }
                    ?: emoji.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 24.sp) }
                BriefCardText(title, subtitle, progress, progressLabel, accent, foreground, Modifier.weight(1f), vertical)
            }
        }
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

internal fun contrastingButtonText(fill: Color, backdrop: Color): Color {
    val luminance = fill.compositeOver(backdrop).luminance()
    val contrastWithBlack = (luminance + 0.05f) / 0.05f
    val contrastWithWhite = 1.05f / (luminance + 0.05f)
    return if (contrastWithBlack >= contrastWithWhite) Color.Black else Color.White
}

@Composable
private fun SurfaceDetails(kind: String, configuration: IslandConfiguration, foregroundColor: Color, accent: Color) {
    val showHeader = kind == "brief" && !configuration.stringValue("page_header").equals("false", true)
    val title = configuration.stringValue("exp_title").ifBlank { if (showHeader) configuration.stringValue("title").ifBlank { configuration.stringValue("text") } else "" }
    val body = configuration.stringValue("exp_body").ifBlank { if (showHeader) configuration.stringValue("subtitle") else "" }
    val headerIcon = configuration.stringValue("exp_icon_b64")
    val headerBitmap = remember(headerIcon) { decodeEmbeddedImage(headerIcon, 64) }
    if (headerBitmap != null) Image(headerBitmap.asImageBitmap(), null, Modifier.size(40.dp))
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
