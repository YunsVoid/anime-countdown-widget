package com.yunsvoid.schedulewidget.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.yunsvoid.schedulewidget.data.EventColor
import com.yunsvoid.schedulewidget.data.ThemePreset
import com.yunsvoid.schedulewidget.data.ThemePresets

/**
 * Anime-style palette: pink + white + light purple, sakura/star/note
 * decorations drawn in Compose (no external artwork).
 */
val AccentPink = Color(0xFFE8A7B8)
val AccentPinkDeep = Color(0xFFD97B93)
val Lavender = Color(0xFFA8B8C8)
val SakuraLight = Color(0xFFF3DEE4)
val BirthdayPinkBg = Color(0xFFF6DCE3)
val BirthdayPinkBgDark = Color(0xFF55263C)

/** Pink-to-purple gradient used for the app background and previews. */
val AnimeGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFFFFD6E8),
        Color(0xFFFFE9F4),
        Color(0xFFE6DCFF),
        Color(0xFFDCEEFF)
    )
)

val AnimeGradientDark = Brush.linearGradient(
    colors = listOf(
        Color(0xFF3A1F3D),
        Color(0xFF2A1B3D),
        Color(0xFF1E1B33)
    )
)

private val LightColors = lightColorScheme(
    primary = AccentPinkDeep,
    onPrimary = Color.White,
    primaryContainer = BirthdayPinkBg,
    onPrimaryContainer = Color(0xFF6E3547),
    secondary = Lavender,
    onSecondary = Color.White,
    tertiary = Color(0xFF7FC8F8),
    background = Color(0xFFF7E8EC),
    onBackground = Color(0xFF4A343C),
    surface = Color.White,
    onSurface = Color(0xFF4A343C),
    surfaceVariant = Color(0xFFF3DEE4),
    onSurfaceVariant = Color(0xFF8A6B74),
    outline = Color(0xFFE8A7B8)
)

private val DarkColors = darkColorScheme(
    primary = AccentPink,
    onPrimary = Color(0xFF3A0E1E),
    primaryContainer = BirthdayPinkBgDark,
    onPrimaryContainer = Color(0xFFFFD3E0),
    secondary = Lavender,
    tertiary = Color(0xFF7FC8F8),
    background = Color(0xFF241426),
    onBackground = Color(0xFFFFE9F4),
    surface = Color(0xFF35203A),
    onSurface = Color(0xFFFFE9F4),
    surfaceVariant = Color(0xFF452A4A),
    onSurfaceVariant = Color(0xFFD8B4CC),
    outline = Color(0xFF6B4066)
)

@Composable
fun ScheduleWidgetTheme(
    preset: ThemePreset = ThemePresets.ALL.first(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val base = if (systemDark || preset.isDark) DarkColors else LightColors
    val colors = base.copy(
        primary = preset.accent,
        background = if (systemDark && !preset.isDark) base.background else preset.background,
        onBackground = if (systemDark && !preset.isDark) base.onBackground else preset.primaryText,
        primaryContainer = preset.backgroundAlt,
        outline = preset.accent.copy(alpha = 0.5f)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

/** Pale app background following the theme preset (kept quiet on purpose). */
fun themeGradient(preset: ThemePreset, dark: Boolean): Brush =
    if (dark && !preset.isDark) AnimeGradientDark
    else if (preset.isDark) Brush.verticalGradient(
        listOf(preset.background, preset.backgroundAlt)
    )
    else Brush.verticalGradient(
        listOf(preset.background, Color(0xFFFFFBFD))
    )

/** Maps a stored color key to a Compose color (shared by app UI). */
fun eventColor(key: String): Color = when (key) {
    EventColor.PINK -> Color(0xFFFF7FA5)
    EventColor.GREEN -> Color(0xFF3ECF8E)
    EventColor.ORANGE -> Color(0xFFFFA94D)
    EventColor.PURPLE -> Color(0xFFB388FF)
    else -> Color(0xFF5EB1F7) // BLUE
}
