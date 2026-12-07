package balling.family.descendancytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import balling.family.descendancytracker.data.Prefs
import balling.family.descendancytracker.data.ThemeMode
import balling.family.descendancytracker.data.ThemePalette

/** True when the dark palette is in use, so status colours can pick their dark variants. */
val LocalDarkTheme = staticCompositionLocalOf { false }

val LocalAppColors = staticCompositionLocalOf { Palettes.of(ThemePalette.ULTRAMARINE, dark = false).colors }

/** The colours the Material scheme has no slot for: the root-person card and readiness. */
object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

/** The theme the user chose in Settings → Appearance. */
@Composable
fun DescendancyTrackerTheme(prefs: Prefs, content: @Composable () -> Unit) {
    val dark = when (prefs.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    DescendancyTrackerTheme(darkTheme = dark, palette = prefs.palette, content = content)
}

/**
 * The app's theme: one of the [ThemePalette] presets, light or dark. [darkTheme] is the appearance setting; Midnight is
 * dark whatever it says. Changing either recomposes in place, so the screen and any edits on it stay as they are.
 */
@Composable
fun DescendancyTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.ULTRAMARINE,
    content: @Composable () -> Unit,
) {
    val dark = Palettes.isDark(palette, darkTheme)
    val chosen = Palettes.of(palette, dark)
    CompositionLocalProvider(LocalDarkTheme provides dark, LocalAppColors provides chosen.colors) {
        MaterialTheme(colorScheme = chosen.scheme, typography = Typography, content = content)
    }
}
