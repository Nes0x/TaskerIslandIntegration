package pl.nes0x.taskerislandintegration.surface

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.IslandCardShape
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.defaultPillIconTone
import pl.nes0x.islandkit.cards.configuration.isMaterialIcon
import pl.nes0x.taskerislandintegration.host.decodeEmbeddedImage
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.islandkit.cards.model.BriefCard
import pl.nes0x.islandkit.cards.model.SurfaceContent

@Composable
internal fun BriefCardSurface(configuration: IslandConfiguration, shape: String, info: HostInfo?) {
    val vertical = shape == IslandCardShape.SQUARE
    val background = panelBackground(configuration["exp_bg"])
    val foreground = configuration.surfaceTextColor(background, islandBackdrop(info))
    val accent = colorOf(configuration["accent"]) ?: info?.let { Color(it.accent) } ?: Color.White
    val content = remember(configuration) { SurfaceContent(configuration, showHeader = true) }
    val title = content.title
    val subtitle = content.body
    val headerIcon = content.icon.image
    val panelImage = content.image
    val card = remember(configuration) { BriefCard(configuration) }
    val standardIcon = card.icon.image
    val standardEmoji = card.icon.emoji
    val detailsIcon = remember(headerIcon, panelImage) {
        decodeEmbeddedImage(headerIcon, 64)?.let { it to headerIcon } ?: decodeEmbeddedImage(panelImage, 256)?.let { it to panelImage }
    }
    val headerEmoji = content.icon.emoji
    val showHeaderEmoji = detailsIcon == null && headerEmoji.isNotBlank()
    val mainIcon = when {
        showHeaderEmoji -> null
        detailsIcon != null -> detailsIcon.first
        else -> remember(card.icon) { HostPayloadFactory.iconBitmap(standardEmoji, standardIcon) }
    }
    val iconFilter = when {
        detailsIcon != null -> if (detailsIcon.second.isMaterialIcon()) ColorFilter.tint(accent) else null
        else -> briefIconFilter(configuration["tone"]?.takeIf { it.isNotBlank() } ?: defaultPillIconTone(standardIcon), accent)
    }
    val trailingImage = card.trailingIcon.image
    val trailingEmoji = card.trailingIcon.emoji
    val trailingBitmap = remember(trailingImage, trailingEmoji) { HostPayloadFactory.iconBitmap(trailingEmoji, trailingImage) }
    val trailingText = card.trailingText.orEmpty()
    val trailingFilter = briefIconFilter(
        configuration["trailing_tone"]?.takeIf { it.isNotBlank() } ?: defaultPillIconTone(trailingImage), accent,
    )
    val progress = content.progress
    val progressLabel = content.progressLabel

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
