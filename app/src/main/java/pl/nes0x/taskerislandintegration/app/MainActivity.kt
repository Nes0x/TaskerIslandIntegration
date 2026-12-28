package pl.nes0x.taskerislandintegration.app

import pl.nes0x.taskerislandintegration.design.HostActionTarget
import pl.nes0x.taskerislandintegration.design.HostTranslatableText
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import pl.nes0x.taskerislandintegration.design.hostStringResource as stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.appearance.IslandTheme
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.BuilderViewModel
import pl.nes0x.taskerislandintegration.builder.OPEN_INTEGRATION
import pl.nes0x.taskerislandintegration.builder.CommandDialog
import pl.nes0x.taskerislandintegration.builder.builderStepSwipe
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.builder.restore
import pl.nes0x.taskerislandintegration.builder.snapshot
import pl.nes0x.taskerislandintegration.design.AppPalette
import pl.nes0x.taskerislandintegration.design.AppTheme
import pl.nes0x.taskerislandintegration.design.DockedNavigationSurface
import pl.nes0x.taskerislandintegration.design.appPageMotion
import pl.nes0x.taskerislandintegration.design.appTabSelection
import pl.nes0x.taskerislandintegration.ui.IslandScreen
import pl.nes0x.taskerislandintegration.ui.WhatsNewOnUpdate
import pl.nes0x.taskerislandintegration.ui.settings.SettingsScreen
import pl.nes0x.taskerislandintegration.ui.settings.settingsSections

abstract class MainActivityBase : LocalizedActivity() {
    override fun onResume() {
        super.onResume()
        IslandBridge.refreshHost(this)
    }

    private val builder by viewModels<BuilderViewModel>()

    override fun onSaveInstanceState(outState: Bundle) {
        builder.snapshot(this, outState)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandBridge.refreshHost(this)
        if (!builder.initialized) {
            builder.restore(this, savedInstanceState)
            builder.initialized = true
        }
        enableEdgeToEdge()
        setContent {
            var theme by remember { mutableStateOf(IslandStore.theme(this)) }
            var palette by remember { mutableStateOf(IslandStore.palette(this)) }
            var customColor by remember { mutableStateOf(IslandStore.customPaletteColor(this)) }
            var reduceMotion by remember { mutableStateOf(IslandStore.reduceMotion(this)) }
            IslandTheme(theme, palette, customColor, reduceMotion = reduceMotion) {
                Surface {
                    ApplicationScreen(
                        theme, palette, customColor, builder.state, intent.getBooleanExtra(OPEN_INTEGRATION, false),
                        reduceMotion = reduceMotion,
                        onReduceMotionChange = { reduceMotion = it; IslandStore.setReduceMotion(this, it) },
                        onThemeChange = { theme = it; IslandStore.setTheme(this, it) },
                        onPaletteChange = { palette = it; IslandStore.setPalette(this, it) },
                        onCustomColorChange = {
                            customColor = it
                            palette = AppPalette.CUSTOM
                            IslandStore.setCustomPaletteColor(this, it)
                        },
                    )
                    if (!intent.getBooleanExtra(OPEN_INTEGRATION, false)) WhatsNewOnUpdate()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplicationScreen(
    theme: AppTheme, palette: AppPalette, customColor: String, builder: BuilderState, openIntegration: Boolean,
    reduceMotion: Boolean, onReduceMotionChange: (Boolean) -> Unit,
    onThemeChange: (AppTheme) -> Unit, onPaletteChange: (AppPalette) -> Unit, onCustomColorChange: (String) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(if (openIntegration) 2 else 0) }
    BackHandler(enabled = tab == 2 || tab == 1 && builder.step == 0) { tab = 0 }
    val sectionState = rememberSaveable { mutableStateOf(if (openIntegration) "api" else null) }
    val section = sectionState.value
    val nextSection = settingsSections.indexOfFirst { it.id == section } + 1
    Scaffold(
        modifier = when (tab) {
            0 -> Modifier.builderStepSwipe(null, 1, true) { tab = it }
            2 -> Modifier.builderStepSwipe(-1, nextSection.takeIf { it < settingsSections.size }, true) {
                if (it >= 0) sectionState.value = settingsSections[it].id
                else if (section != null) sectionState.value = null else tab = 1
            }
            else -> Modifier
        },
        topBar = {
            if (tab != 1) TopAppBar(
                title = { HostTranslatableText(if (tab == 0) R.string.app_short_name else R.string.main_tab_settings) },
            )
        },
        contentWindowInsets = if (tab == 1) {
            ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        } else ScaffoldDefaults.contentWindowInsets,
        bottomBar = {
            if (tab != 1) DockedAppNavigation(selected = tab, onSelect = { tab = it })
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).appPageMotion(tab)) {
            when (tab) {
                0 -> IslandScreen(onCreate = { tab = 1 })
                1 -> TaskerBuilderScreen(builder, onExit = { tab = 0 }, onBoundary = { tab = it })
                2 -> SettingsScreen(sectionState, theme, palette, customColor, reduceMotion, onReduceMotionChange,
                    onThemeChange, onPaletteChange, onCustomColorChange)
            }
        }
    }
}

@Composable
private fun DockedAppNavigation(selected: Int, onSelect: (Int) -> Unit) {
    val destinations = listOf(R.string.main_tab_island, KitR.string.builder_title, R.string.main_tab_settings)
    val colors = MaterialTheme.colorScheme
    DockedNavigationSurface(Modifier.testTag("main_navigation")) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup().padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEachIndexed { index, label ->
                val active = selected == index
                val selection = appTabSelection(active)
                val textColor = lerp(colors.onSurfaceVariant, colors.onPrimary, selection)
                HostActionTarget(label, modifier = Modifier.weight(1f)) { target ->
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = selection))
                            .selectable(selected = active, onClick = { onSelect(index) }, role = Role.Tab)
                            .then(target).padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides textColor) {
                            DestinationIcon(index)
                            Text(stringResource(label),
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(index: Int) {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val unit = size.width / 24f
        val stroke = Stroke(width = 1.8f * unit)
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        when (index) {
            0 -> {
                drawRoundRect(tint, topLeft = point(2f, 7f),
                    size = androidx.compose.ui.geometry.Size(20f * unit, 10f * unit),
                    cornerRadius = CornerRadius(5f * unit), style = stroke)
                drawCircle(tint, radius = 1.5f * unit, center = point(7f, 12f))
                drawLine(tint, point(11f, 12f), point(17f, 12f), stroke.width)
            }
            1 -> {
                drawRoundRect(tint, topLeft = point(4f, 4f),
                    size = androidx.compose.ui.geometry.Size(16f * unit, 16f * unit),
                    cornerRadius = CornerRadius(3f * unit), style = stroke)
                drawLine(tint, point(8f, 12f), point(16f, 12f), stroke.width)
                drawLine(tint, point(12f, 8f), point(12f, 16f), stroke.width)
            }
            else -> {
                for ((y, x) in listOf(6f to 9f, 12f to 15f, 18f to 10f)) {
                    drawLine(tint, point(3f, y), point(21f, y), stroke.width)
                    drawCircle(tint, radius = 2.4f * unit, center = point(x, y))
                }
            }
        }
    }
}
