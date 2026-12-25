package ru.troika.diary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val GLYPHS = mapOf(
    '0' to "01110 10001 10011 10101 11001 10001 01110", '1' to "00100 01100 00100 00100 00100 00100 01110",
    '2' to "01110 10001 00001 00010 00100 01000 11111", '3' to "11110 00001 00001 01110 00001 00001 11110",
    '4' to "00010 00110 01010 10010 11111 00010 00010", '5' to "11111 10000 11110 00001 00001 10001 01110",
    '6' to "00110 01000 10000 11110 10001 10001 01110", '7' to "11111 00001 00010 00100 01000 01000 01000",
    '8' to "01110 10001 10001 01110 10001 10001 01110", '9' to "01110 10001 10001 01111 00001 00010 01100",
    '.' to "0 0 0 0 0 0 1", ':' to "0 0 1 0 1 0 0", '-' to "000 000 000 111 000 000 000",
)

/** Крупные числа точками. [dot] — шаг сетки. */
@Composable
fun DotText(text: String, dot: Dp, color: Color = LocalContentColor.current) {
    val glyphs = text.mapNotNull { GLYPHS[it]?.split(' ') }
    val columns = glyphs.sumOf { it[0].length } + (glyphs.size - 1).coerceAtLeast(0)
    Canvas(Modifier.size(dot * columns, dot * 7).semantics { contentDescription = text }) {
        val step = dot.toPx()
        var x = 0
        glyphs.forEach { rows ->
            rows.forEachIndexed { j, row ->
                row.forEachIndexed { i, ch ->
                    drawCircle(
                        color.copy(alpha = if (ch == '1') color.alpha else 0.12f),
                        step * 0.4f, Offset((x + i + 0.5f) * step, (j + 0.5f) * step),
                    )
                }
            }
            x += rows[0].length + 1
        }
    }
}

/** Фон: мягкие цветные пятна, которые медленно плывут (их и преломляет стекло), в Nothing UI — ещё сетка точек. */
@Composable
fun Wallpaper() {
    val s = LocalSettings.current
    val colors = MaterialTheme.colorScheme
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(s.flow) {
        if (s.flow == 0f) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t += (now - last) / 1_000_000_000f * s.flow
            last = now
        }
    }
    val nothing = s.ui == Ui.NOTHING
    val strength = when {
        !s.glass -> if (nothing) 0f else 0.10f
        s.theme == ThemeMode.LIGHT -> 0.28f
        else -> 0.42f
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(colors.background)
        if (strength > 0f) {
            val w = size.width
            val h = size.height
            listOf(
                Triple(Offset(w * (0.85f + 0.1f * sin(t * 0.21f)), h * (0.12f + 0.08f * cos(t * 0.17f))), w * 0.8f, Color(s.accent)),
                Triple(Offset(w * (0.05f + 0.15f * cos(t * 0.13f)), h * (0.55f + 0.1f * sin(t * 0.19f))), w * 0.9f, colors.secondaryContainer),
                Triple(Offset(w * (0.7f + 0.2f * sin(t * 0.11f)), h * (0.92f + 0.05f * cos(t * 0.23f))), w * 0.7f, Color(s.accent)),
            ).forEach { (center, radius, color) ->
                drawCircle(Brush.radialGradient(listOf(color.copy(alpha = strength), Color.Transparent), center, radius), radius, center)
            }
        }
        if (nothing) {
            val step = 18.dp.toPx()
            var y = step / 2
            while (y < size.height) {
                var x = step / 2
                while (x < size.width) {
                    drawCircle(colors.onBackground.copy(alpha = 0.09f), 1.dp.toPx(), Offset(x, y))
                    x += step
                }
                y += step
            }
        }
    }
}

data class Burst(val at: Offset, val id: Long)

/** Всплеск точек в месте нажатия. */
@Composable
fun BurstLayer(burst: Burst?) {
    val s = LocalSettings.current
    val progress = remember { Animatable(1f) }
    val dots = remember(burst?.id) {
        List(24) { Triple(Random.nextFloat() * 6.283f, 16f + Random.nextFloat() * 60f, 1f + Random.nextFloat() * 2f) }
    }
    LaunchedEffect(burst?.id) {
        if (burst != null && s.particles && s.duration > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween((s.duration * 1.3f).toInt(), easing = LinearOutSlowInEasing))
        }
    }
    val color = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxSize()) {
        val k = progress.value
        if (burst != null && k < 1f) {
            dots.forEach { (angle, distance, r) ->
                val d = distance * density * k
                drawCircle(color.copy(alpha = 1f - k), r * density, Offset(burst.at.x + cos(angle) * d, burst.at.y + sin(angle) * d))
            }
        }
    }
}
