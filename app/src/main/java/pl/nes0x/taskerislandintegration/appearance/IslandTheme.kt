@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.nes0x.taskerislandintegration.appearance

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import pl.nes0x.taskerislandintegration.design.AppPalette
import pl.nes0x.taskerislandintegration.design.AppTheme
import pl.nes0x.taskerislandintegration.design.LocalAppMotionEnabled
import pl.nes0x.taskerislandintegration.design.appMotionEnabled
import pl.nes0x.taskerislandintegration.design.appPaletteColors
import pl.nes0x.taskerislandintegration.design.pickerHexColor
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.translation.TranslationHost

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
        MaterialTheme(colorScheme = colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) { TranslationHost(content = content) }
    }
}
