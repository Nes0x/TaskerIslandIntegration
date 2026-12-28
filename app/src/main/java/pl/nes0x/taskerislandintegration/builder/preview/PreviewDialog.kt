package pl.nes0x.taskerislandintegration.builder.preview

import pl.nes0x.taskerislandintegration.design.HostTextButton
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.configurationSummary

@Composable
internal fun BuilderPreviewOnlyDialog(
    mode: String,
    configuration: IslandConfiguration,
    hasVariables: Boolean,
    attachmentUnavailable: Boolean,
    close: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { HostTranslatableText(R.string.review_test) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasVariables) {
                    Text(
                        stringResource(if (mode == CardCommand.MODE) R.string.review_command_not_run else R.string.review_sample_warning),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (attachmentUnavailable) HostTranslatableText(R.string.review_audio_unavailable)
                if (mode == CardCommand.MODE) Text(configurationSummary(mode, configuration))
                else if (hasVariables) {
                    if (!attachmentUnavailable) HostTranslatableText(R.string.review_literal_unavailable)
                    BuilderSamplePreview(mode, configuration)
                } else BuilderLocalPreview(mode, configuration, hasSurface = BuilderRules(mode, configuration).surface)
            }
        },
        confirmButton = {
            HostTextButton(KitR.string.inline_close_573daf18, onClick = close)
        },
    )
}

@Composable
internal fun BuilderSamplePreview(mode: String, configuration: IslandConfiguration) {
    val example = stringResource(R.string.review_sample_value)
    val preview = remember(configuration, example) { configuration.withSampleValues(example) }
    BuilderLocalPreview(mode, preview, hasSurface = BuilderRules(mode, preview).surface)
}
