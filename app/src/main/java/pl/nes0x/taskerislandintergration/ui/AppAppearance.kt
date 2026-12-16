package pl.nes0x.taskerislandintergration

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat

enum class AppTheme(private val polishLabel: String, private val englishLabel: String) {
    SYSTEM("Systemowy", "System"),
    LIGHT("Jasny", "Light"),
    DARK("Ciemny", "Dark");

    val label get() = localizedText(polishLabel, englishLabel)
}

// The app and Tasker plugin share their appearance; configured island colors remain independent.
@Composable
internal fun Activity.IslandTheme(theme: AppTheme, content: @Composable () -> Unit) {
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
    MaterialTheme(colorScheme = if (dark) forestDarkColors else forestLightColors, content = content)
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
