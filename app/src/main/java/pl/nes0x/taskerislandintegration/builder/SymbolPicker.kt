package pl.nes0x.taskerislandintegration

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Base64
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

// Keep symbols and the full-size panel image in separate slots.
internal val symbolFields = mapOf(
    "emoji" to "icon_b64",
    "line_emoji" to "line_icon_b64",
    "trailing_emoji" to "trailing_icon_b64",
    "exp_emoji" to "exp_icon_b64",
)

// Essentials consumes the icon tint but not the text tint. Preserve imported wire fields.
internal val essentialsTextTintFields = setOf("text_tone", "text2_tone")
internal fun BuilderRules.visibleInForm(key: String) = key !in symbolFields.values && key !in essentialsTextTintFields &&
    builderAliasTarget(mode, key) == null && (active(key) || symbolFields[key]?.let(::active) == true)

private enum class SymbolTab { MATERIAL, CUSTOM }
private enum class CustomSymbolSource { TEXT, IMAGE }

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
        if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) Base64.encodeToString(markMaterialIcon(it.toByteArray()), Base64.NO_WRAP)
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
            currentImage = image.orEmpty(),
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
    currentImage: String,
    canClear: Boolean,
    onDismiss: () -> Unit,
    onChoose: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val ownImage = remember(currentImage) { currentImage.takeUnless { it.isMaterialIcon() }.orEmpty() }
    var tab by rememberSaveable {
        mutableStateOf(if (supportsMaterial && ownImage.isBlank()) SymbolTab.MATERIAL else SymbolTab.CUSTOM)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var custom by rememberSaveable { mutableStateOf(currentEmoji) }
    var source by rememberSaveable {
        mutableStateOf(if (ownImage.isNotBlank()) CustomSymbolSource.IMAGE else CustomSymbolSource.TEXT)
    }
    // A pasted image can be large: do not put the unfinished text in Android's saved-state bundle.
    var customImage by remember { mutableStateOf(ownImage) }
    var invalidImage by remember { mutableStateOf(false) }
    val catalog = remember(context, supportsMaterial) { if (supportsMaterial) loadMaterialCatalog(context) else emptyList() }
    val glyphs = remember(catalog, query) { findMaterialGlyphs(catalog, query) }
    val font = remember { FontFamily(Font(R.font.material_icons_round)) }
    val grid = rememberLazyGridState()
    LaunchedEffect(query, tab) {
        if (tab == SymbolTab.MATERIAL && glyphs.isNotEmpty()) grid.scrollToItem(0)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(horizontal = 16.dp).widthIn(max = 600.dp).fillMaxWidth()
                .then(if (tab == SymbolTab.MATERIAL) Modifier.fillMaxHeight(0.82f) else Modifier),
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
                if (supportsMaterial) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(tab == SymbolTab.MATERIAL, { tab = SymbolTab.MATERIAL },
                        { Text(stringResource(R.string.symbol_material)) })
                    FilterChip(tab == SymbolTab.CUSTOM, { tab = SymbolTab.CUSTOM },
                        { Text(stringResource(R.string.symbol_custom_tab)) })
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
                    SymbolTab.CUSTOM -> Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (supportsMaterial) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(source == CustomSymbolSource.TEXT, { source = CustomSymbolSource.TEXT },
                                    { Text(stringResource(R.string.symbol_source_emoji)) })
                                FilterChip(source == CustomSymbolSource.IMAGE, { source = CustomSymbolSource.IMAGE },
                                    { Text(stringResource(R.string.symbol_source_image)) })
                            }
                        }
                        if (source == CustomSymbolSource.TEXT) {
                            OutlinedTextField(
                                custom, { custom = it }, label = { Text(stringResource(R.string.symbol_custom_value)) },
                                supportingText = { Text(stringResource(R.string.variable_emoji_hint)) },
                                singleLine = true, modifier = Modifier.fillMaxWidth(),
                            )
                            Button(onClick = { onChoose(custom, "") }, enabled = custom.isNotBlank()) {
                                Text(stringResource(R.string.symbol_apply))
                            }
                        } else {
                            val tooLarge = customImage.exceedsEmbeddedImageLimit()
                            OutlinedTextField(
                                customImage, { customImage = it; invalidImage = false },
                                label = { Text(stringResource(R.string.symbol_image_value)) },
                                isError = tooLarge || invalidImage,
                                supportingText = {
                                    Text(stringResource(when {
                                        tooLarge -> R.string.image_size_field_warning
                                        invalidImage -> R.string.symbol_image_invalid
                                        else -> R.string.symbol_image_help
                                    }))
                                },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                enabled = customImage.isNotBlank() && !tooLarge,
                                onClick = {
                                    val image = customImage.trim()
                                    if (image.dynamic() || decodeEmbeddedImage(image, 64) != null) onChoose("", image)
                                    else invalidImage = true
                                },
                            ) { Text(stringResource(R.string.symbol_apply)) }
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
