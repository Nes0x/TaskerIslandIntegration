package pl.nes0x.taskerislandintegration.ui.settings

import pl.nes0x.taskerislandintegration.design.HostActionTarget
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.core.R as CoreR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.app.LocalizedActivity
import pl.nes0x.taskerislandintegration.design.LanguageIcon
import pl.nes0x.taskerislandintegration.design.LanguageUtils
import pl.nes0x.taskerislandintegration.design.rememberLanguageChoices

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppLanguagePicker() {
    val activity = LocalActivity.current as? LocalizedActivity
    val current = LanguageUtils.getLanguage(LocalConfiguration.current.locales[0].toLanguageTag())
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.app_language)
    val notice = stringResource(CoreR.string.language_community_translation_notice)
    val globe: @Composable () -> Unit = {
        Icon(painterResource(R.drawable.ic_language), null, tint = MaterialTheme.colorScheme.primary)
    }
    HostActionTarget(R.string.app_language) { target ->
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(current.nativeName) },
            leadingContent = globe,
            modifier = Modifier.clickable { open = true }.then(target),
        )
    }
    if (!open) return
    val choices = rememberLanguageChoices()
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, choices) { choices.filter { it.keywords.contains(query.trim(), true) } }
    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(notice, Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    placeholder = { HostTranslatableText(R.string.inline_search_a52581e4) },
                    shape = MaterialTheme.shapes.medium, singleLine = true)
            }
            if (results.isEmpty()) item { HostTranslatableText(R.string.language_no_results) }
            items(results, key = { it.language.code }) { choice ->
                val language = choice.language
                val selected = current == language
                Surface(shape = if (selected) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large) {
                    ListItem(
                        headlineContent = { Text(language.nativeName) },
                        supportingContent = choice.description?.let { { Text(it) } },
                        leadingContent = { LanguageIcon(language, globe) },
                        trailingContent = { RadioButton(selected, onClick = null) },
                        colors = ListItemDefaults.colors(containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.selectable(selected, role = Role.RadioButton) {
                            open = false
                            activity?.setLanguage(language.code)
                        },
                    )
                }
            }
        }
    }
}
