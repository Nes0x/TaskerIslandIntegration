package pl.nes0x.taskerislandintergration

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
import com.sameerasw.island.sdk.compose.islandSnapshot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SurfaceBody(
    surfaceKey: String,
    kind: String,
    spec: Spec,
    info: HostInfo?,
    preview: ((gesture: String, actions: String, id: String, value: String) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val corner = with(density) { (info?.cornerPx ?: 0).toDp() }
    val top = if (kind == "attach" || preview != null) 0.dp else with(density) { (info?.cameraClearancePx ?: 0).toDp() }
    val hostBackground = if (info?.darkTheme == false) Color.White else Color.Black
    val transparent = kind == "attach" || spec.s("exp_bg").equals("host", true)
    val bg = colorOf(spec["exp_bg"]) ?: if (transparent) Color.Transparent else Color.Black
    val fg = colorOf(spec["exp_text_color"]) ?: contrastingButtonText(bg, hostBackground)
    val accent = colorOf(spec["accent"]) ?: info?.let { Color(it.accent) } ?: Color(0xFF80CBC4)
    val buttonText = contrastingButtonText(accent, bg.compositeOver(hostBackground))
    val latestSpec by rememberUpdatedState(spec)
    val noRipple = remember { MutableInteractionSource() }
    val key = spec.s("key")
    val pages = remember(spec["exp_pages"]) { spec.expandedPages().orEmpty() }
    var pageIndex by remember(surfaceKey) { mutableIntStateOf(0) }
    val currentPage = pageIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
    val details = pages.getOrNull(currentPage)?.let { spec + it } ?: spec
    val horizontalPadding = with(density) {
        info?.expandedPaddingPx?.takeIf { it > 0 }?.toDp()?.coerceIn(8.dp, 32.dp) ?: 16.dp
    }

    fun act(gesture: String, actions: String, id: String = "", value: String = "") {
        if (preview != null) preview(gesture, actions, id, value)
        else IslandBridge.act(ctx, surfaceKey, kind, key, gesture, actions, id, value, latestSpec.s("data"))
    }

    if (preview == null) {
        DisposableEffect(surfaceKey) {
            if (kind == "brief") IslandBridge.briefPageShown(surfaceKey)
            onDispose {
                if (kind == "brief") IslandBridge.briefPageHidden(surfaceKey)
                act("hidden", latestSpec.s("on_hidden"))
            }
        }
        LaunchedEffect(surfaceKey) {
            if (kind == "brief") act("tap", latestSpec.briefTap())
            act("shown", latestSpec.s("on_shown"))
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
            .background(bg)
            .clickable(interactionSource = noRipple, indication = null) {
                act("expanded_tap", latestSpec["expanded_tap"] ?: "callback")
            }
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (top > 0.dp) Spacer(Modifier.height(top))
        if (pages.size > 1) {
            fun changePage(index: Int) {
                pageIndex = index
                if (preview == null || "on_page" in latestSpec) act("page", latestSpec.s("on_page"), value = (index + 1).toString())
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
                Text("${currentPage + 1} / ${pages.size}", color = fg)
                Button(
                    onClick = { changePage(currentPage + 1) },
                    enabled = currentPage < pages.lastIndex,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonText),
                ) { Text(stringResource(R.string.page_next)) }
            }
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SurfaceDetails(kind, details, fg, accent)
        }

        spec["exp_input"]?.let { hint ->
            var value by remember(surfaceKey) { mutableStateOf("") }
            fun submit() {
                act("input", latestSpec["input_action"] ?: "callback", value = value)
                if (!latestSpec.s("input_clear").equals("false", true)) value = ""
            }
            if (preview == null) {
                DisposableEffect(surfaceKey) {
                    onDispose { IslandBridge.setTextInput(surfaceKey, false) }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value, onValueChange = { value = it },
                    placeholder = { Text(hint, color = fg.copy(alpha = 0.65f)) }, singleLine = true,
                    modifier = Modifier.weight(1f).onFocusChanged {
                        if (preview == null) IslandBridge.setTextInput(surfaceKey, it.isFocused)
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = fg, unfocusedTextColor = fg, cursorColor = accent),
                )
                Button(
                    onClick = ::submit,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonText),
                ) { Text(spec["exp_input_button"] ?: "OK") }
            }
        }

        val buttons = remember(spec["exp_buttons"]) { SurfaceButton.parse(spec.s("exp_buttons")) }
        if (buttons.isNotEmpty()) {
            val columns = (spec.i("exp_button_columns") ?: if (kind == "brief") 2 else 4).coerceIn(1, 4)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = columns,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                buttons.forEach { button ->
                    Button(
                        onClick = { act("button", button.actions, button.id, button.value) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonText),
                    ) { Text(button.label, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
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
private fun SurfaceDetails(kind: String, spec: Spec, fg: Color, accent: Color) {
    val showHeader = kind == "brief" && !spec.s("page_header").equals("false", true)
    val title = spec.s("exp_title").ifBlank { if (showHeader) spec.s("title").ifBlank { spec.s("text") } else "" }
    val body = spec.s("exp_body").ifBlank { if (showHeader) spec.s("subtitle") else "" }
    spec["exp_emoji"]?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 40.sp) }
    if (title.isNotBlank()) Text(title, color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    if (body.isNotBlank()) Text(body, color = fg.copy(alpha = 0.8f), fontSize = 15.sp)

    val image = spec.s("exp_image_b64")
    if (image.isNotBlank()) {
        val bitmap = remember(image) { decodeEmbeddedImage(image, 1024) }
        bitmap?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(12.dp)))
        }
    }

    spec.i("exp_progress")?.let { progress ->
        spec["exp_progress_label"]?.takeIf { it.isNotBlank() }?.let { Text(it, color = fg.copy(alpha = 0.8f), fontSize = 13.sp) }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = accent,
            trackColor = fg.copy(alpha = 0.15f),
        )
    }

    val rows = remember(spec["exp_rows"]) { pairs(spec.s("exp_rows"), "label", "value") }
    rows.forEach { (label, value) ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f), color = fg.copy(alpha = 0.7f), fontSize = 14.sp)
            Text(value, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
