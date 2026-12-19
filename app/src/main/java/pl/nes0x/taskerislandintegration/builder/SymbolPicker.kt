package pl.nes0x.taskerislandintegration

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Base64
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.res.ResourcesCompat
import java.io.ByteArrayOutputStream

private data class EmojiChoice(@StringRes val label: Int, val emoji: String)

private val sampleEmoji = listOf(
    EmojiChoice(R.string.symbol_battery, "🔋"),
    EmojiChoice(R.string.symbol_time, "⏱️"),
    EmojiChoice(R.string.symbol_music, "🎵"),
    EmojiChoice(R.string.symbol_note, "📝"),
    EmojiChoice(R.string.symbol_temperature, "🌡️"),
    EmojiChoice(R.string.symbol_transport, "🚌"),
    EmojiChoice(R.string.symbol_laundry, "🧺"),
    EmojiChoice(R.string.symbol_notification, "🔔"),
    EmojiChoice(R.string.symbol_connection, "📶"),
    EmojiChoice(R.string.symbol_switch, "🔘"),
    EmojiChoice(R.string.symbol_refresh, "🔄"),
    EmojiChoice(R.string.symbol_done, "✅"),
)

// Keep the existing PNG wire fields. Large header emoji and page images are separate slots.
internal val symbolFields = mapOf(
    "emoji" to "icon_b64",
    "line_emoji" to "line_icon_b64",
    "trailing_emoji" to "trailing_icon_b64",
    "exp_emoji" to null,
)

internal fun BuilderRules.visibleInForm(key: String) = active(key) ||
    symbolFields[key]?.let(::active) == true

private enum class SymbolTab { MATERIAL, EMOJI, CUSTOM }

internal fun encodeMaterialGlyph(context: Context, glyph: MaterialGlyph): String? {
    val font = ResourcesCompat.getFont(context, R.font.material_icons_round) ?: return null
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font
        color = 0xFF54876A.toInt()
        textSize = 56f
        textAlign = Paint.Align.CENTER
    }
    val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawText(glyph.glyph, 32f, 32f - (paint.ascent() + paint.descent()) / 2f, paint)
    return ByteArrayOutputStream().use {
        if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) Base64.encodeToString(it.toByteArray(), Base64.NO_WRAP)
        else null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SymbolField(
    label: String,
    help: String,
    emoji: String,
    image: String?,
    onChange: (emoji: String, image: String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val supportsMaterial = image != null
    val bitmap = remember(image) { image?.let { decodeEmbeddedImage(it, 64)?.asImageBitmap() } }
    val shownEmoji = emoji.takeIf { image.isNullOrEmpty() && it.isNotBlank() && !it.dynamic() }
    val current = when {
        shownEmoji != null -> shownEmoji
        image?.dynamic() == true || emoji.dynamic() -> stringResource(R.string.inline_tasker_variable_69a258e5)
        bitmap != null -> stringResource(R.string.symbol_selected_icon)
        else -> null
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = OutlinedTextFieldDefaults.shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = Color.Transparent,
    ) {
        Row(
            Modifier.heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f)
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button, onClick = { open = true })
                    .semantics { if (current != null) stateDescription = current }
                    .padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    if (bitmap != null) Image(bitmap, contentDescription = null, modifier = Modifier.size(22.dp))
                    else if (shownEmoji != null) Text(shownEmoji, Modifier.clearAndSetSemantics {})
                    else BuilderIcon("image", Modifier.size(20.dp))
                }
                Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            HelpButton(label, help)
        }
    }
    if (open) {
        SymbolCatalogDialog(
            label = label,
            supportsMaterial = supportsMaterial,
            currentEmoji = emoji,
            canClear = emoji.isNotEmpty() || !image.isNullOrEmpty(),
            onDismiss = { open = false },
            onChoose = { newEmoji, newImage ->
                onChange(newEmoji, newImage)
                open = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymbolCatalogDialog(
    label: String,
    supportsMaterial: Boolean,
    currentEmoji: String,
    canClear: Boolean,
    onDismiss: () -> Unit,
    onChoose: (String, String) -> Unit,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(if (supportsMaterial) SymbolTab.MATERIAL else SymbolTab.EMOJI) }
    var query by rememberSaveable { mutableStateOf("") }
    var custom by rememberSaveable { mutableStateOf(currentEmoji) }
    val catalog = remember(context, supportsMaterial) { if (supportsMaterial) loadMaterialCatalog(context) else emptyList() }
    val glyphs = remember(catalog, query) { findMaterialGlyphs(catalog, query) }
    val font = remember { FontFamily(Font(R.font.material_icons_round)) }
    val grid = rememberLazyGridState()
    LaunchedEffect(query, tab) {
        if (tab == SymbolTab.MATERIAL && glyphs.isNotEmpty()) grid.scrollToItem(0)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp).widthIn(max = 600.dp).fillMaxWidth().fillMaxHeight(0.82f),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                Modifier.imePadding().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.inline_close_573daf18)) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (supportsMaterial) FilterChip(tab == SymbolTab.MATERIAL, { tab = SymbolTab.MATERIAL },
                        { Text(stringResource(R.string.symbol_material)) })
                    FilterChip(tab == SymbolTab.EMOJI, { tab = SymbolTab.EMOJI }, { Text(stringResource(R.string.symbol_emoji)) })
                    FilterChip(tab == SymbolTab.CUSTOM, { tab = SymbolTab.CUSTOM }, { Text(stringResource(R.string.symbol_custom_tab)) })
                }
                when (tab) {
                    SymbolTab.MATERIAL -> {
                        OutlinedTextField(
                            query, { query = it }, singleLine = true,
                            label = { Text(stringResource(R.string.symbol_search)) },
                            placeholder = { Text(stringResource(R.string.symbol_search_hint)) },
                            leadingIcon = { PluginIcon("query", Modifier.size(20.dp)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (glyphs.isEmpty()) {
                            Text(stringResource(R.string.symbol_no_matches), modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(
                                androidx.compose.ui.res.pluralStringResource(R.plurals.symbol_result_count, glyphs.size, glyphs.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(48.dp),
                                state = grid,
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(bottom = 6.dp),
                            ) {
                                items(glyphs, key = { it.codePoint }) { glyph ->
                                    CatalogTile(
                                        label = glyph.label,
                                        onClick = { encodeMaterialGlyph(context, glyph)?.let { onChoose("", it) } },
                                    ) {
                                        Text(glyph.glyph, fontFamily = font, fontSize = 26.sp)
                                    }
                                }
                            }
                        }
                    }
                    SymbolTab.EMOJI -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(48.dp),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(sampleEmoji, key = { it.emoji }) { symbol ->
                            CatalogTile(stringResource(symbol.label), { onChoose(symbol.emoji, "") }) {
                                Text(symbol.emoji, fontSize = 24.sp)
                            }
                        }
                    }
                    SymbolTab.CUSTOM -> Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            custom, { custom = it }, label = { Text(stringResource(R.string.symbol_custom_value)) },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                        Button(onClick = { onChoose(custom, "") }, enabled = custom.isNotBlank()) {
                            Text(stringResource(R.string.symbol_apply))
                        }
                    }
                }
                if (canClear) TextButton(onClick = { onChoose("", "") }) { Text(stringResource(R.string.symbol_clear)) }
            }
        }
    }
}

@Composable
private fun CatalogTile(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(48.dp).semantics { contentDescription = label },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(Modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) { content() }
    }
}
