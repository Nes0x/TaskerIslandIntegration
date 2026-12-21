package pl.nes0x.taskerislandintegration.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.storage.IslandStore

enum class AppTheme(@androidx.annotation.StringRes val label: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark);
}

internal enum class AppPalette(
    @androidx.annotation.StringRes val label: Int,
    val swatch: Color,
    val hue: Float = 0f,
    val saturationScale: Float = 1f,
) {
    FOREST(R.string.palette_forest, Color(0xFF54876A)),
    OCEAN(R.string.palette_ocean, Color(0xFF477CB9), 214f),
    LAVENDER(R.string.palette_lavender, Color(0xFF8968B5), 269f),
    ROSE(R.string.palette_rose, Color(0xFFBA6689), 334f),
    GRAPHITE(R.string.palette_graphite, Color(0xFF787878), saturationScale = 0f),
    SYSTEM(R.string.palette_system, Color.Unspecified),
    CUSTOM(R.string.palette_custom, Color.Unspecified);

    val isAvailable: Boolean get() = this != SYSTEM || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

// The app and Tasker plugin share their appearance; configured island colors remain independent.
@Composable
internal fun Activity.IslandTheme(
    theme: AppTheme,
    palette: AppPalette = IslandStore.palette(this),
    customColor: String = IslandStore.customPaletteColor(this),
    reduceMotion: Boolean = IslandStore.reduceMotion(this),
    content: @Composable () -> Unit,
) {
    val dark = when (theme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val colors = if (palette == AppPalette.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
    } else remember(palette, dark, customColor) {
        appPaletteColors(palette, dark, pickerHexColor(customColor, allowAlpha = false))
    }
    CompositionLocalProvider(LocalAppMotionEnabled provides appMotionEnabled(reduceMotion)) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}

private val forestDarkColors = darkColorScheme(
    primary = Color(0xFFA3DDB2),
    onPrimary = Color(0xFF103820),
    primaryContainer = Color(0xFF214E34),
    onPrimaryContainer = Color(0xFFC5F5CE),
    secondary = Color(0xFFB5CFB8),
    onSecondary = Color(0xFF203728),
    secondaryContainer = Color(0xFF2C4936),
    onSecondaryContainer = Color(0xFFD4EAD6),
    tertiary = Color(0xFFD1CEA1),
    onTertiary = Color(0xFF35351B),
    tertiaryContainer = Color(0xFF48482A),
    onTertiaryContainer = Color(0xFFEDEBBE),
    background = Color(0xFF0D1912),
    onBackground = Color(0xFFE3EEE4),
    surface = Color(0xFF0D1912),
    onSurface = Color(0xFFE3EEE4),
    surfaceVariant = Color(0xFF293C30),
    onSurfaceVariant = Color(0xFFBBCDBE),
    outline = Color(0xFF83988A),
    outlineVariant = Color(0xFF35493B),
    surfaceContainerLowest = Color(0xFF09140E),
    surfaceContainerLow = Color(0xFF13231A),
    surfaceContainer = Color(0xFF192B20),
    surfaceContainerHigh = Color(0xFF223529),
    surfaceContainerHighest = Color(0xFF2C4032),
    inverseSurface = Color(0xFFE3EEE4),
    inverseOnSurface = Color(0xFF26362A),
    inversePrimary = Color(0xFF28613B),
    surfaceTint = Color(0xFFA3DDB2),
)

private val forestLightColors = lightColorScheme(
    primary = Color(0xFF28613B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC5F5CE),
    onPrimaryContainer = Color(0xFF092C17),
    secondary = Color(0xFF45654C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4EAD6),
    onSecondaryContainer = Color(0xFF203728),
    tertiary = Color(0xFF65643E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDEBBE),
    onTertiaryContainer = Color(0xFF35351B),
    background = Color(0xFFF7FAF6),
    onBackground = Color(0xFF19281E),
    surface = Color(0xFFF7FAF6),
    onSurface = Color(0xFF19281E),
    surfaceVariant = Color(0xFFDFE9DF),
    onSurfaceVariant = Color(0xFF415447),
    outline = Color(0xFF718476),
    outlineVariant = Color(0xFFC3D1C4),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F5EF),
    surfaceContainer = Color(0xFFE9F0E8),
    surfaceContainerHigh = Color(0xFFE2EBE1),
    surfaceContainerHighest = Color(0xFFDCE7DB),
    inverseSurface = Color(0xFF26362A),
    inverseOnSurface = Color(0xFFE3EEE4),
    inversePrimary = Color(0xFFA3DDB2),
    surfaceTint = Color(0xFF28613B),
)

internal fun appPaletteColors(palette: AppPalette, dark: Boolean, customColor: Color? = null): ColorScheme {
    val base = if (dark) forestDarkColors else forestLightColors
    if (palette == AppPalette.FOREST || palette == AppPalette.SYSTEM) return base

    val seed = customColor?.copy(alpha = 1f).takeIf { palette == AppPalette.CUSTOM }
    val hue = seed?.let(::colorHsv)?.get(0) ?: palette.hue
    val sat = seed?.let(::colorHsv)?.get(1) ?: palette.saturationScale

    fun tone(color: Color): Color {
        val high = maxOf(color.red, color.green, color.blue)
        val low = minOf(color.red, color.green, color.blue)
        if (high == low) return color
        val initial = Color.hsv(hue, (high - low) / high * sat, high)
        return colorAtLuminance(initial, color.luminance())
    }

    val primary = if (seed != null) {
        val containerLuminance = tone(base.surfaceContainerHighest).luminance()
        val target = if (dark) ((containerLuminance + 0.05f) * 4.65f - 0.05f).coerceIn(0f, 1f)
            else ((containerLuminance + 0.05f) / 4.65f - 0.05f).coerceIn(0f, 1f)
        if (dark && seed.luminance() < target || !dark && seed.luminance() > target)
            colorAtLuminance(seed, target)
        else seed
    } else tone(base.primary)
    val onPrimary = if (seed != null) {
        if (primary.luminance() > 0.179f) Color.Black else Color.White
    } else tone(base.onPrimary)

    return base.copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = tone(base.primaryContainer), onPrimaryContainer = tone(base.onPrimaryContainer),
        secondary = tone(base.secondary), onSecondary = tone(base.onSecondary),
        secondaryContainer = tone(base.secondaryContainer), onSecondaryContainer = tone(base.onSecondaryContainer),
        tertiary = tone(base.tertiary), onTertiary = tone(base.onTertiary),
        tertiaryContainer = tone(base.tertiaryContainer), onTertiaryContainer = tone(base.onTertiaryContainer),
        background = tone(base.background), onBackground = tone(base.onBackground),
        surface = tone(base.surface), onSurface = tone(base.onSurface),
        surfaceVariant = tone(base.surfaceVariant), onSurfaceVariant = tone(base.onSurfaceVariant),
        surfaceBright = tone(base.surfaceBright), surfaceDim = tone(base.surfaceDim),
        surfaceContainerLowest = tone(base.surfaceContainerLowest), surfaceContainerLow = tone(base.surfaceContainerLow),
        surfaceContainer = tone(base.surfaceContainer), surfaceContainerHigh = tone(base.surfaceContainerHigh),
        surfaceContainerHighest = tone(base.surfaceContainerHighest), surfaceTint = tone(base.surfaceTint),
        inverseSurface = tone(base.inverseSurface), inverseOnSurface = tone(base.inverseOnSurface),
        inversePrimary = tone(base.inversePrimary), outline = tone(base.outline), outlineVariant = tone(base.outlineVariant),
    )
}


private fun colorAtLuminance(initial: Color, target: Float): Color {
    val towards = if (initial.luminance() < target) Color.White else Color.Black
    var lower = 0f
    var upper = 1f
    repeat(13) {
        val mid = (lower + upper) / 2f
        val luma = lerp(initial, towards, mid).luminance()
        if ((towards == Color.White && luma < target) || (towards == Color.Black && luma > target)) lower = mid
        else upper = mid
    }
    return lerp(initial, towards, (lower + upper) / 2f)
}
