package pl.nes0x.taskerislandintegration

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Base64
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream

private data class SymbolChoice(@StringRes val label: Int, val emoji: String, @DrawableRes val icon: Int)

private val symbols = listOf(
    SymbolChoice(R.string.symbol_battery, "🔋", R.drawable.ic_template_battery),
    SymbolChoice(R.string.symbol_time, "⏱️", R.drawable.ic_plugin_time),
    SymbolChoice(R.string.symbol_music, "🎵", R.drawable.ic_plugin_attach),
    SymbolChoice(R.string.symbol_note, "📝", R.drawable.ic_plugin_page),
    SymbolChoice(R.string.symbol_temperature, "🌡️", R.drawable.ic_template_thermometer),
    SymbolChoice(R.string.symbol_transport, "🚌", R.drawable.ic_template_bus),
    SymbolChoice(R.string.symbol_laundry, "🧺", R.drawable.ic_template_washer),
    SymbolChoice(R.string.symbol_notification, "🔔", R.drawable.ic_plugin_event),
    SymbolChoice(R.string.symbol_connection, "📶", R.drawable.ic_plugin_connected),
    SymbolChoice(R.string.symbol_switch, "🔘", R.drawable.ic_plugin_option),
    SymbolChoice(R.string.symbol_refresh, "🔄", R.drawable.ic_plugin_refresh),
    SymbolChoice(R.string.symbol_done, "✅", R.drawable.ic_plugin_installed),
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

internal fun encodeMaterialSymbol(context: Context, @DrawableRes resource: Int): String? {
    val drawable = ContextCompat.getDrawable(context, resource)?.mutate() ?: return null
    val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    // Keep contrast in the editor even before the host applies its configured icon tint.
    drawable.setTint(0xFF54876A.toInt())
    drawable.setBounds(4, 4, 60, 60)
    drawable.draw(Canvas(bitmap))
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
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.weight(1f).semantics { if (current != null) stateDescription = current },
        ) {
            if (bitmap != null) {
                Image(bitmap, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
            } else if (shownEmoji != null) {
                Text(shownEmoji, modifier = Modifier.clearAndSetSemantics {})
                Spacer(Modifier.width(10.dp))
            }
            Text(label, Modifier.weight(1f))
            if (bitmap == null && shownEmoji == null) PluginIcon("items", Modifier.size(18.dp))
        }
        HelpButton(label, help)
    }
    if (!open) return
    val context = LocalContext.current
    var useMaterial by rememberSaveable { mutableStateOf(supportsMaterial) }
    var typing by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf(emoji) }
    fun choose(newEmoji: String, newIcon: String = "") {
        onChange(newEmoji, newIcon)
        open = false
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (supportsMaterial) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(useMaterial, { useMaterial = true }, { Text(stringResource(R.string.symbol_material)) })
                    FilterChip(!useMaterial, { useMaterial = false }, { Text(stringResource(R.string.symbol_emoji)) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    symbols.forEach { symbol ->
                        val name = stringResource(symbol.label)
                        FilledTonalIconButton(
                            onClick = {
                                if (supportsMaterial && useMaterial) {
                                    encodeMaterialSymbol(context, symbol.icon)?.let { choose("", it) }
                                } else choose(symbol.emoji)
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            if (supportsMaterial && useMaterial) {
                                Icon(painterResource(symbol.icon), contentDescription = name)
                            } else {
                                Text(symbol.emoji, Modifier.clearAndSetSemantics {
                                    contentDescription = name
                                })
                            }
                        }
                    }
                }
                ExpandablePanel(stringResource(R.string.symbol_custom), initiallyExpanded = typing) {
                    OutlinedTextField(
                        custom, { custom = it; typing = true },
                        label = { Text(stringResource(R.string.symbol_custom_value)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = { choose(custom) }, enabled = custom.isNotBlank()) {
                        Text(stringResource(R.string.symbol_apply))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.inline_close_573daf18)) }
        },
        dismissButton = {
            if (emoji.isNotEmpty() || !image.isNullOrEmpty()) {
                TextButton(onClick = { choose("") }) { Text(stringResource(R.string.symbol_clear)) }
            }
        },
    )
}
