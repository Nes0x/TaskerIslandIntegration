package pl.nes0x.taskerislandintegration.builder.preview

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.island.sdk.IslandCardShape
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.briefTap
import pl.nes0x.islandkit.cards.configuration.hasBriefPage
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.taskerislandintegration.host.surfaceKey
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.surface.SurfaceBody
import pl.nes0x.taskerislandintegration.surface.islandBackdrop
import pl.nes0x.taskerislandintegration.design.appPageMotion

@Composable
internal fun InteractiveBriefPreview(
    configuration: IslandConfiguration,
    onAction: (String, String, String, String) -> Unit,
) {
    var pageOpen by remember(configuration) { mutableStateOf(false) }
    val cardTap = configuration.stringValue("card_tap")
    BriefCardPreview(configuration, onTap = {
        when {
            cardTap.isNotBlank() -> onAction("card_tap", cardTap, "", "")
            configuration.hasBriefPage() -> {
                pageOpen = true
                onAction("tap", configuration.briefTap(), "", "")
            }
            else -> onAction("card_tap", "ignore", "", "")
        }
    })
    val pageMotion = Modifier.appPageMotion(if (pageOpen) 1 else 0)
    if (pageOpen) {
        Column(pageMotion.fillMaxWidth().testTag("builder_preview_brief_page")) {
            TextButton(onClick = { pageOpen = false }) {
                HostTranslatableText(KitR.string.builder_back)
            }
            SurfaceBody(
                configuration.surfaceKey(CardKind.BRIEF.wire), CardKind.BRIEF.wire, configuration,
                info = IslandBridge.previewHostInfo, preview = onAction,
            )
        }
    }
}

@Composable
internal fun BriefCardPreview(configuration: IslandConfiguration, compact: Boolean = false, onTap: (() -> Unit)? = null) {
    val host = IslandBridge.previewHostInfo
    // Use the preferred shape in the editor even when the host may override it.
    val (card, assets) = remember(configuration) {
        val bitmaps = mutableMapOf<String, android.graphics.Bitmap>()
        HostPayloadFactory.brief(configuration, bitmaps, supportsCardShapes = true) to bitmaps
    }
    // The tiny bar uses a one-row summary. The expanded preview shows the selected shape.
    val isSquare = !compact && card.shape == IslandCardShape.SQUARE
    val shape = if (isSquare) Modifier.widthIn(max = 144.dp).fillMaxWidth().aspectRatio(1f)
        else Modifier.fillMaxWidth().heightIn(min = if (compact) 36.dp else 64.dp)
    val cardShape = MaterialTheme.shapes.large
    val tapModifier = if (onTap == null) Modifier else Modifier.testTag("builder_preview_brief_card")
        .clip(cardShape)
        .clickable(onClickLabel = stringResource(R.string.preview_interaction_tap), role = Role.Button, onClick = onTap)
    Surface(
        modifier = (if (!isSquare && card.drawsContent) shape.height(80.dp) else shape).then(tapModifier),
        shape = cardShape,
        color = if (card.drawsContent) islandBackdrop(host) else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        if (card.drawsContent) {
            SurfaceBody(configuration.surfaceKey("card"), "card", configuration, host) { _, _, _, _ -> }
        } else if (isSquare) {
            Column(
                Modifier.fillMaxSize().padding(if (compact) 6.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    PreviewBitmap(card.iconId?.let(assets::get), card.tone, size = minOf(maxWidth, maxHeight))
                    if (!compact) Row(
                        Modifier.align(Alignment.TopEnd),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PreviewBitmap(card.trailingIconId?.let(assets::get), card.trailingTone, size = 16.dp)
                        card.trailingText?.let { BriefPreviewSubtitle(it, maxLines = 1) }
                    }
                }
                BriefPreviewTitle(card.title)
                if (!compact) card.subtitle?.takeIf { it.isNotBlank() }?.let { BriefPreviewSubtitle(it, maxLines = 1) }
            }
        } else {
            Row(
                Modifier.padding(if (compact) 6.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PreviewBitmap(card.iconId?.let(assets::get), card.tone, size = 20.dp)
                val hasSubtitle = !card.subtitle.isNullOrBlank() && !compact
                BriefPreviewTitle(card.title, Modifier.weight(1f, fill = !hasSubtitle))
                if (!compact) {
                    card.subtitle?.takeIf { it.isNotBlank() }?.let {
                        BriefPreviewSubtitle(it, Modifier.weight(1f), maxLines = 2)
                    }
                    PreviewBitmap(card.trailingIconId?.let(assets::get), card.trailingTone, size = 16.dp)
                    card.trailingText?.let { BriefPreviewSubtitle(it, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun BriefPreviewTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title.ifBlank { stringResource(R.string.builder_shape_empty_preview) },
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun BriefPreviewSubtitle(text: String, modifier: Modifier = Modifier, maxLines: Int) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
