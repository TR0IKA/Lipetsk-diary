package ru.troika.diary

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density

val LocalSettings = staticCompositionLocalOf { Settings() }

/** Кривая движения: чем больше пружинистость, тем заметнее перелёт за цель. */
fun Settings.easing(): Easing = CubicBezierEasing(0.3f, 1f + spring * 0.8f, 0.5f, 1f)

private fun colors(s: Settings): ColorScheme {
    val accent = Color(s.accent)
    val light = s.theme == ThemeMode.LIGHT
    val md = s.ui == Ui.MD3
    var background = when (s.theme) {
        ThemeMode.BLACK -> Color.Black
        ThemeMode.GRAPHITE -> Color(0xFF161616)
        ThemeMode.LIGHT -> Color(0xFFF2F2F0)
    }
    var surface = when (s.theme) {
        ThemeMode.BLACK -> Color(0xFF0C0C0C)
        ThemeMode.GRAPHITE -> Color(0xFF222222)
        ThemeMode.LIGHT -> Color.White
    }
    if (md) {
        background = lerp(background, accent, 0.06f)
        surface = lerp(surface, accent, 0.13f)
    }
    val ink = if (light) Color(0xFF111111) else Color.White
    val paper = if (light) Color.White else Color.Black
    // primary: «пилюли» и выбранные элементы. В Nothing UI они монохромные, в MD3 акцентные
    val primary = if (md) accent else ink
    val onPrimary = if (md) (if (accent.luminance() > 0.45f) Color.Black else Color.White) else paper
    val base = if (light) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = primary, onPrimary = onPrimary, secondary = primary, onSecondary = onPrimary,
        secondaryContainer = lerp(surface, accent, 0.35f), onSecondaryContainer = ink,
        tertiary = accent, background = background, onBackground = ink,
        surface = surface, onSurface = ink, surfaceVariant = surface, onSurfaceVariant = lerp(ink, background, 0.4f),
        surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerHighest = surface,
        surfaceContainerLow = surface, surfaceContainerLowest = background,
        outline = ink.copy(alpha = 0.33f), outlineVariant = ink.copy(alpha = 0.2f),
    )
}

@Composable
fun DiaryTheme(settings: Settings, content: @Composable () -> Unit) {
    val family = when (settings.font) {
        AppFont.SYSTEM -> FontFamily.Default
        AppFont.MONO -> FontFamily.Monospace
        AppFont.SERIF -> FontFamily.Serif
    }
    val t = Typography()
    fun TextStyle.f() = copy(fontFamily = family)
    val typography = Typography(
        displayLarge = t.displayLarge.f(), displayMedium = t.displayMedium.f(), displaySmall = t.displaySmall.f(),
        headlineLarge = t.headlineLarge.f(), headlineMedium = t.headlineMedium.f(), headlineSmall = t.headlineSmall.f(),
        titleLarge = t.titleLarge.f(), titleMedium = t.titleMedium.f(), titleSmall = t.titleSmall.f(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.f(), labelMedium = t.labelMedium.f(), labelSmall = t.labelSmall.f(),
    )
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalSettings provides settings,
        LocalDensity provides Density(density.density, density.fontScale * settings.textScale),
    ) {
        MaterialTheme(colorScheme = colors(settings), typography = typography, content = content)
    }
}
