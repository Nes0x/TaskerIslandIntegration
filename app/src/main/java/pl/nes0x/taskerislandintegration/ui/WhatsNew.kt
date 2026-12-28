package pl.nes0x.taskerislandintegration.ui

import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.unit.dp
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.design.BuilderIcon
import pl.nes0x.taskerislandintegration.design.DesignIcon
import pl.nes0x.taskerislandintegration.design.PluginGlyph

@Composable
internal fun WhatsNewOnUpdate() {
    val context = LocalContext.current
    val install = remember(context) { WhatsNewState.install(context) }
    var open by remember(install.version) {
        mutableStateOf(WhatsNewState.shouldOpen(install, WhatsNewState.observed(context)))
    }
    LaunchedEffect(install.version, open) {
        // Remember fresh installs and versions without highlights as an upgrade baseline.
        if (!open) WhatsNewState.record(context, install.version)
    }
    if (open) WhatsNewDialog(install.version.name, onDismiss = {
        WhatsNewState.record(context, install.version)
        open = false
    })
}

@Composable
internal fun WhatsNewAboutButton() {
    val context = LocalContext.current
    val version = remember(context) { WhatsNewState.install(context).version }
    if (!WhatsNewState.hasHighlights(version)) return

    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        HostTranslatableText(R.string.whats_new_title)
    }
    if (open) WhatsNewDialog(version.name, onDismiss = {
        WhatsNewState.record(context, version)
        open = false
    })
}

@Composable
internal fun WhatsNewDialog(versionName: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { DesignIcon("refresh", Modifier.size(28.dp)) },
        title = { HostTranslatableText(R.string.whats_new_title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.whats_new_version, versionName),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
                WhatsNewHighlight(PluginGlyph.ACTION.wire, R.string.whats_new_hosts, R.string.whats_new_hosts_body)
                WhatsNewHighlight("appearance", R.string.app_language, R.string.whats_new_language_body)
                WhatsNewHighlight("settings", pl.nes0x.islandkit.cards.ui.R.string.local_translation_title, R.string.whats_new_translation_body)
                WhatsNewHighlight("peek", R.string.whats_new_compact, R.string.whats_new_compact_body)
                WhatsNewHighlight("tap", R.string.whats_new_fields, R.string.whats_new_fields_body)
                WhatsNewHighlight("settings", R.string.whats_new_original, R.string.whats_new_original_body)
                WhatsNewHighlight(PluginGlyph.ACTION.wire, R.string.whats_new_options, R.string.whats_new_options_body)
                WhatsNewHighlight(PluginGlyph.SAVE.wire, R.string.whats_new_profiles, R.string.whats_new_profiles_body)
                WhatsNewHighlight(PluginGlyph.TIME.wire, R.string.whats_new_expiry, R.string.whats_new_expiry_body)
            }
        },
        confirmButton = {
            pl.nes0x.taskerislandintegration.design.HostTextButton(R.string.whats_new_done, onDismiss)
        },
    )
}

@Composable
private fun WhatsNewHighlight(icon: String, title: Int, description: Int) {
    androidx.compose.material3.Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (icon == "peek" || icon == "tap") {
                DesignIcon(icon, Modifier.size(22.dp))
            } else {
                BuilderIcon(icon, Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                HostTranslatableText(title, style = MaterialTheme.typography.titleSmall)
                HostTranslatableText(description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
