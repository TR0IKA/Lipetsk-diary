package ru.troika.diary

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.core.graphics.ColorUtils

val LocalSettings = staticCompositionLocalOf { Settings() }

/** Кривая движения: чем больше пружинистость, тем заметнее перелёт за цель. */
fun Settings.easing(): Easing = CubicBezierEasing(0.3f, 1f + spring * 0.8f, 0.5f, 1f)

private fun nothingColors(s: Settings): ColorScheme {
    val accent = Color(s.accent)
    val light = s.theme == ThemeMode.LIGHT
    val background = when (s.theme) {
        ThemeMode.BLACK -> Color.Black
        ThemeMode.GRAPHITE -> Color(0xFF151515)
        ThemeMode.LIGHT -> Color(0xFFEDEDEA)
    }
    val surface = when (s.theme) {
        ThemeMode.BLACK -> Color(0xFF111111)
        ThemeMode.GRAPHITE -> Color(0xFF212121)
        ThemeMode.LIGHT -> Color.White
    }
    val ink = if (light) Color(0xFF0E0E0E) else Color(0xFFF5F5F5)
    val paper = if (light) Color.White else Color.Black
    val base = if (light) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = ink, onPrimary = paper, primaryContainer = surface, onPrimaryContainer = ink,
        secondary = ink, onSecondary = paper, secondaryContainer = lerp(surface, accent, 0.35f), onSecondaryContainer = ink,
        tertiary = accent, background = background, onBackground = ink,
        surface = surface, onSurface = ink, surfaceVariant = surface, onSurfaceVariant = lerp(ink, background, 0.4f),
        surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerHighest = surface,
        surfaceContainerLow = surface, surfaceContainerLowest = background,
        outline = ink.copy(alpha = 0.22f), outlineVariant = ink.copy(alpha = 0.12f),
    )
}

/** Тональная палитра MD3 из одного акцентного цвета. */
private fun tonalColors(s: Settings): ColorScheme {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(s.accent, it) }
    val hue = hsl[0]
    fun tone(saturation: Float, lightness: Float, shift: Float = 0f) =
        Color(ColorUtils.HSLToColor(floatArrayOf((hue + shift) % 360f, saturation, lightness)))
    if (s.theme == ThemeMode.LIGHT) {
        return lightColorScheme(
            primary = tone(0.65f, 0.40f), onPrimary = Color.White,
            primaryContainer = tone(0.90f, 0.88f), onPrimaryContainer = tone(0.80f, 0.14f),
            secondary = tone(0.25f, 0.40f), onSecondary = Color.White,
            secondaryContainer = tone(0.55f, 0.88f), onSecondaryContainer = tone(0.40f, 0.14f),
            tertiary = tone(0.55f, 0.38f, 60f), onTertiary = Color.White,
            tertiaryContainer = tone(0.75f, 0.87f, 60f), onTertiaryContainer = tone(0.70f, 0.13f, 60f),
            background = tone(0.35f, 0.97f), onBackground = tone(0.10f, 0.10f),
            surface = tone(0.35f, 0.97f), onSurface = tone(0.10f, 0.10f),
            surfaceVariant = tone(0.22f, 0.90f), onSurfaceVariant = tone(0.10f, 0.30f),
            surfaceContainerLowest = Color.White, surfaceContainerLow = tone(0.30f, 0.95f),
            surfaceContainer = tone(0.28f, 0.93f), surfaceContainerHigh = tone(0.25f, 0.91f),
            surfaceContainerHighest = tone(0.22f, 0.89f),
            outline = tone(0.08f, 0.50f), outlineVariant = tone(0.15f, 0.80f),
        )
    }
    val black = s.theme == ThemeMode.BLACK
    val background = if (black) Color.Black else tone(0.10f, 0.07f)
    return darkColorScheme(
        primary = tone(0.85f, 0.78f), onPrimary = tone(0.80f, 0.18f),
        primaryContainer = tone(0.55f, 0.28f), onPrimaryContainer = tone(0.90f, 0.90f),
        secondary = tone(0.30f, 0.76f), onSecondary = tone(0.30f, 0.17f),
        secondaryContainer = tone(0.25f, 0.26f), onSecondaryContainer = tone(0.40f, 0.90f),
        tertiary = tone(0.60f, 0.76f, 60f), onTertiary = tone(0.60f, 0.16f, 60f),
        tertiaryContainer = tone(0.40f, 0.27f, 60f), onTertiaryContainer = tone(0.75f, 0.89f, 60f),
        background = background, onBackground = tone(0.10f, 0.91f),
        surface = background, onSurface = tone(0.10f, 0.91f),
        surfaceVariant = tone(0.10f, 0.20f), onSurfaceVariant = tone(0.12f, 0.78f),
        surfaceContainerLowest = Color.Black, surfaceContainerLow = tone(0.10f, if (black) 0.06f else 0.10f),
        surfaceContainer = tone(0.10f, if (black) 0.08f else 0.12f), surfaceContainerHigh = tone(0.09f, if (black) 0.11f else 0.15f),
        surfaceContainerHighest = tone(0.09f, if (black) 0.15f else 0.20f),
        outline = tone(0.08f, 0.58f), outlineVariant = tone(0.08f, 0.28f),
    )
}

@Composable
fun DiaryTheme(settings: Settings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val light = settings.theme == ThemeMode.LIGHT
    val scheme = when {
        settings.ui == Ui.NOTHING -> nothingColors(settings)
        settings.dynamicColor && Build.VERSION.SDK_INT >= 31 -> {
            val dynamic = if (light) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
            if (settings.theme == ThemeMode.BLACK) dynamic.copy(background = Color.Black, surface = Color.Black) else dynamic
        }
        else -> tonalColors(settings)
    }
    val family = when (settings.font) {
        AppFont.SYSTEM -> FontFamily.Default
        AppFont.MONO -> FontFamily.Monospace
        AppFont.SERIF -> FontFamily.Serif
    }
    // в Nothing UI подписи всегда моноширинные
    val labels = if (settings.ui == Ui.NOTHING) FontFamily.Monospace else family
    val t = Typography()
    fun TextStyle.f() = copy(fontFamily = family)
    fun TextStyle.l() = copy(fontFamily = labels)
    val typography = Typography(
        displayLarge = t.displayLarge.f(), displayMedium = t.displayMedium.f(), displaySmall = t.displaySmall.f(),
        headlineLarge = t.headlineLarge.f().copy(fontWeight = FontWeight.SemiBold), headlineMedium = t.headlineMedium.f(), headlineSmall = t.headlineSmall.f(),
        titleLarge = t.titleLarge.f(), titleMedium = t.titleMedium.f(), titleSmall = t.titleSmall.f(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.l(), labelMedium = t.labelMedium.l(), labelSmall = t.labelSmall.l(),
    )
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalSettings provides settings,
        LocalDensity provides Density(density.density, density.fontScale * settings.textScale),
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
