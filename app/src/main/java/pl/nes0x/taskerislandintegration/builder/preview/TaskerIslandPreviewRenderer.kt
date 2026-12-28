package pl.nes0x.taskerislandintegration.builder.preview

import androidx.compose.runtime.Composable
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewRenderer
import pl.nes0x.islandkit.cards.ui.preview.IslandPreviewTarget
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.surface.SurfaceBody

internal object TaskerIslandPreviewRenderer : IslandPreviewRenderer {
    @Composable
    override fun Component(
        mode: String,
        configuration: IslandConfiguration,
        includeSurface: Boolean,
        showCaption: Boolean,
        compact: Boolean,
        capsulePreview: Boolean,
        onCompactGesture: ((IslandPreviewTarget, Gesture) -> Unit)?,
        onAction: ((String, String, String, String) -> Unit)?,
    ) {
        ComponentPreview(
            mode = mode,
            configuration = configuration,
            includeSurface = includeSurface,
            showCaption = showCaption,
            compact = compact,
            capsulePreview = capsulePreview,
            onCompactGesture = onCompactGesture,
            onPreviewAction = onAction,
            surfaceRenderer = this,
        )
    }

    @Composable
    override fun Surface(
        key: String,
        kind: String,
        configuration: IslandConfiguration,
        onAction: ((String, String, String, String) -> Unit)?,
    ) {
        SurfaceBody(key, kind, configuration, IslandBridge.previewHostInfo, preview = onAction)
    }

    @Composable
    override fun BriefCard(configuration: IslandConfiguration, compact: Boolean) {
        BriefCardPreview(configuration, compact)
    }
}