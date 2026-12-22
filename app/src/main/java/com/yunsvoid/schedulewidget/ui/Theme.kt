package com.yunsvoid.schedulewidget.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.yunsvoid.schedulewidget.data.EventColor
import com.yunsvoid.schedulewidget.data.ThemePreset
import com.yunsvoid.schedulewidget.data.ThemePresets

/**
 * Dark-glass palette sampled from the bundled artwork (soft pink hair,
 * pale blue-grey tie, dark grey skirt), darkened so white text and
 * translucent dark cards read clearly over the illustration.
 * Fixed scheme: never follows the system dark/light setting, so the
 * glass look is identical on every phone.
 */
val AccentPink = Color(0xFFFF9EBB)
val AccentPinkDeep = Color(0xFFF28BA8)
val Lavender = Color(0xFFA8C4DE)
val GlassDark = Color(0xFF1E1218)
val TextSub = Color(0xFFE8CBD6)

/**
 * Global theme accent (bright + deep variants of the chosen preset).
 * Every control reads these so switching 主题色 recolors the whole
 * UI, not just the countdown numbers.
 */
val LocalAccent = compositionLocalOf { AccentPink }
val LocalAccentDeep = compositionLocalOf { AccentPinkDeep }

private val GlassColors = darkColorScheme(
    primary = AccentPinkDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF8A4258),
    onPrimaryContainer = Color.White,
    secondary = Lavender,
    onSecondary = Color(0xFF1C2A38),
    secondaryContainer = Color(0xFF5A3A4A),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF9FD8F2),
    background = Color(0xFF24141E),
    onBackground = Color.White,
    surface = Color(0xFF2E1B26),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF3D2733),
    onSurfaceVariant = TextSub,
    surfaceContainerLowest = Color(0xFF1E1218),
    surfaceContainerLow = Color(0xFF2A1923),
    surfaceContainer = Color(0xFF2E1B26),
    surfaceContainerHigh = Color(0xFF38222F),
    surfaceContainerHighest = Color(0xFF422A38),
    surfaceBright = Color(0xFF422A38),
    surfaceDim = Color(0xFF24141E),
    outline = AccentPink,
    outlineVariant = Color(0x66FFFFFF),
    error = Color(0xFFFF8A8A)
)

@Composable
fun ScheduleWidgetTheme(
    preset: ThemePreset = ThemePresets.ALL.first(),
    content: @Composable () -> Unit
) {
    // App chrome is always the dark-glass look; the preset only
    // tints the widget. System dark mode must not recolor anything.
    MaterialTheme(colorScheme = GlassColors, content = content)
}

/** Bright event colors that stay legible on dark glass. */
fun eventColor(key: String): Color = when (key) {
    EventColor.PINK -> Color(0xFFFF9EBB)
    EventColor.GREEN -> Color(0xFF5EE8A8)
    EventColor.ORANGE -> Color(0xFFFFBE7A)
    EventColor.PURPLE -> Color(0xFFC9A8FF)
    else -> Color(0xFF7AC2FF) // BLUE
}
