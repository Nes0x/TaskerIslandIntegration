package pl.nes0x.taskerislandintegration.builder.preview

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.configuration.CardEvent
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.targetKey
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewRenderer
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.taskerislandintegration.host.surfaceKey
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.surface.SurfaceBody

@Composable
internal fun PreviewBitmap(bitmap: android.graphics.Bitmap?, tone: String?, size: Dp = 24.dp, capsuleInk: Color? = null) {
    if (bitmap == null) return
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val tint = when (tone?.lowercase()) {
        "none" -> null
        "alert" -> capsuleInk ?: MaterialTheme.colorScheme.error
        else -> capsuleInk ?: IslandBridge.previewHostInfo?.let { Color(it.accent) } ?: Color.White
    }
    Image(image, null, Modifier.size(size), colorFilter = tint?.let { ColorFilter.tint(it) })
}

@Composable
internal fun ComponentPreview(
    mode: String,
    configuration: IslandConfiguration,
    includeSurface: Boolean,
    showCaption: Boolean = !includeSurface,
    compact: Boolean = false,
    onCompactGesture: ((PreviewCompactTarget, Gesture) -> Unit)? = null,
    capsulePreview: Boolean = false,
    onPreviewAction: ((gesture: String, actions: String, identifier: String, value: String) -> Unit)? = null,
    surfaceRenderer: IslandPreviewRenderer? = null,
) {
    if (mode == CardCommand.MODE) return
    val previewAction = onPreviewAction.takeUnless { compact }
    if (showCaption) HostTranslatableText(R.string.preview_approximate, style = MaterialTheme.typography.labelSmall)
    Card {
        Column(Modifier.padding(if (compact) 4.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                CardKind.ITEM.wire -> ItemPreview(configuration, compact, capsulePreview, onCompactGesture.takeUnless { compact })
                CardKind.OPTION.wire -> OptionPreview(configuration, compact, previewAction)
                CardKind.BRIEF.wire -> when {
                    compact && configuration.booleanValue("draws_content") -> FullPreviewHint()
                    previewAction != null -> InteractiveBriefPreview(configuration, previewAction)
                    else -> BriefCardPreview(configuration, compact)
                }
                CardKind.ATTACH.wire -> {
                    val track = HostPayloadFactory.attachment(configuration).matchTitle.orEmpty()
                    Text(
                        if (track.isBlank()) stringResource(KitR.string.preview_audio_fallback)
                        else stringResource(KitR.string.preview_audio_track, track),
                        maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (includeSurface && (mode != CardKind.BRIEF.wire || previewAction == null) && BuilderRules(mode, configuration).surface) {
                if (surfaceRenderer == null) {
                    SurfaceBody(configuration.surfaceKey(mode), mode, configuration, IslandBridge.previewHostInfo) { _, _, _, _ -> }
                } else {
                    surfaceRenderer.Surface(configuration.surfaceKey(mode), mode, configuration, null)
                }
            }
        }
    }
}

@Composable
internal fun FullPreviewHint() {
    HostTranslatableText(R.string.builder_inline_full_preview_hint,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun OptionPreview(
    configuration: IslandConfiguration,
    compact: Boolean,
    onAction: ((String, String, String, String) -> Unit)?,
) {
    val option = remember(configuration) {
        HostPayloadFactory.option(configuration + ("key" to targetKey(configuration)))
    }
    var checked by remember(configuration) { mutableStateOf(option.checked) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            option.title, Modifier.weight(1f), maxLines = if (compact) 1 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
        )
        Switch(
            checked = checked,
            onCheckedChange = onAction?.let { action ->
                { selected ->
                    checked = selected
                    action(CardEvent.OPTION.wire, "callback", option.key, selected.toString())
                }
            },
            modifier = Modifier.testTag("builder_preview_option_switch").semantics { contentDescription = option.title },
        )
    }
}
