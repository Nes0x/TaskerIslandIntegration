package pl.nes0x.taskerislandintergration

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp

@Composable
private fun PreviewIcon(spec: Spec, prefix: String = "") {
    val encoded = spec.s(prefix + "icon_b64")
    val image = remember(encoded) { decodeEmbeddedImage(encoded, 64)?.asImageBitmap() }
    if (image != null) Image(image, null, Modifier.size(24.dp))
    else if (spec.s(prefix + "emoji").isNotEmpty()) Text(spec.s(prefix + "emoji"))
}

@Composable
internal fun ComponentPreview(mode: String, spec: Spec, includeSurface: Boolean) {
    if (mode == "action") {
        Text(spec.s("action") + " · " + spec.s("key"))
        return
    }
    Text(tr("Symulacja przybliżona", "Approximate simulation"), style = MaterialTheme.typography.labelSmall)
    val title = spec.s("title").ifBlank { spec.s("text") }
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                "item" -> {
                    if (!spec.s("compact_visible").equals("false", true)) {
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val cells = spec.compactCellSpecs()
                                if (cells == null) {
                                    PreviewIcon(spec)
                                    Text(listOf(spec.s("text"), spec.s("text2")).filter { it.isNotBlank() }.joinToString(" ").ifBlank {
                                        if (spec.s("emoji").isBlank() && spec.s("icon_b64").isBlank()) "•" else ""
                                    })
                                } else cells.forEach { PreviewIcon(it); Text(it.s("text")) }
                            }
                        }
                    }
                    if (!spec.s("line_visible").equals("false", true)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (spec.s("line_emoji").isBlank() && spec.s("line_icon_b64").isBlank()) PreviewIcon(spec)
                        else PreviewIcon(spec, "line_")
                        Text(spec.s("line_start").ifBlank { spec.s("text") }, Modifier.weight(1f))
                        Text(spec.s("line_end"))
                    }
                }
                "option" -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title.ifBlank { IslandEntries.targetKey(spec) }, Modifier.weight(1f))
                    Switch(spec.b("checked"), null)
                }
                "brief" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreviewIcon(spec)
                    Column(Modifier.weight(1f)) { Text(title); Text(spec.s("subtitle")) }
                    PreviewIcon(spec, "trailing_")
                    Text(spec.s("trailing_text"))
                }
                "attach" -> Text("♫ " + spec.s("match_title"))
            }
            if (includeSurface && BuilderRules(mode, spec).surface) {
                SurfaceBody(spec.surfaceKey(mode), mode, spec, IslandBridge.previewHostInfo) { _, _, _, _ -> }
            }
        }
    }
}
