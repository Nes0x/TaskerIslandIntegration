package pl.nes0x.taskerislandintegration

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
private fun PreviewIcon(configuration: IslandConfiguration, prefix: String = "") {
    val encoded = configuration.stringValue(prefix + "icon_b64")
    val image = remember(encoded) { decodeEmbeddedImage(encoded, 64)?.asImageBitmap() }
    if (image != null) Image(image, null, Modifier.size(24.dp))
    else if (configuration.stringValue(prefix + "emoji").isNotEmpty()) Text(configuration.stringValue(prefix + "emoji"))
}

@Composable
internal fun ComponentPreview(mode: String, configuration: IslandConfiguration, includeSurface: Boolean) {
    if (mode == "action") return
    if (!includeSurface) Text(stringResource(R.string.preview_approximate), style = MaterialTheme.typography.labelSmall)
    val title = configuration.stringValue("title").ifBlank { configuration.stringValue("text") }
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                "item" -> {
                    if (!configuration.stringValue("compact_visible").equals("false", true)) {
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val cells = configuration.compactCellConfigurations()
                                if (cells == null) {
                                    PreviewIcon(configuration)
                                    Text(listOf(configuration.stringValue("text"), configuration.stringValue("text2")).filter { it.isNotBlank() }.joinToString(" ").ifBlank {
                                        if (configuration.stringValue("emoji").isBlank() && configuration.stringValue("icon_b64").isBlank()) "•" else ""
                                    })
                                } else cells.forEach { PreviewIcon(it); Text(it.stringValue("text")) }
                            }
                        }
                    }
                    if (!configuration.stringValue("line_visible").equals("false", true)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (configuration.stringValue("line_emoji").isBlank() && configuration.stringValue("line_icon_b64").isBlank()) PreviewIcon(configuration)
                        else PreviewIcon(configuration, "line_")
                        Text(configuration.stringValue("line_start").ifBlank { configuration.stringValue("text") }, Modifier.weight(1f))
                        Text(configuration.stringValue("line_end"))
                    }
                }
                "option" -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title.ifBlank { IslandEntries.targetKey(configuration) }, Modifier.weight(1f))
                    Switch(configuration.booleanValue("checked"), null)
                }
                "brief" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreviewIcon(configuration)
                    Column(Modifier.weight(1f)) { Text(title); Text(configuration.stringValue("subtitle")) }
                    PreviewIcon(configuration, "trailing_")
                    Text(configuration.stringValue("trailing_text"))
                }
                "attach" -> Text("♫ " + configuration.stringValue("match_title"))
            }
            val rules = BuilderRules(mode, configuration)
            if (includeSurface && rules.cardSurface) {
                SurfaceBody(configuration.surfaceKey("card"), "card", configuration, IslandBridge.previewHostInfo)
            }
            if (includeSurface && rules.surface) {
                SurfaceBody(configuration.surfaceKey(mode), mode, configuration, IslandBridge.previewHostInfo) { _, _, _, _ -> }
            }
        }
    }
}
