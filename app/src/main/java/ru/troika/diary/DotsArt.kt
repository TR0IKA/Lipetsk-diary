package ru.troika.diary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val GLYPHS = listOf(
    "111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
    "111100111001111", "111100111101111", "111001001010010", "111101111101111", "111101111001111",
)

/** Точечные часы 23×7: при появлении точки слетаются в цифры. */
@Composable
fun DotClock() {
    val s = LocalSettings.current
    var time by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = LocalTime.now()
            delay(1000)
        }
    }
    val fly = remember { Animatable(if (s.particles && s.duration > 0) 0f else 1f) }
    LaunchedEffect(Unit) { fly.animateTo(1f, tween(s.duration * 2, easing = LinearOutSlowInEasing)) }
    val seeds = remember { List(161) { Offset(Random.nextFloat(), Random.nextFloat() * 2f - 0.5f) } }
    val color = MaterialTheme.colorScheme.onBackground
    val label = "%02d:%02d".format(time.hour, time.minute)
    Canvas(Modifier.fillMaxWidth().aspectRatio(23f / 7f).semantics { contentDescription = label }) {
        val step = size.width / 23f
        val digits = "%02d%02d".format(time.hour, time.minute)
        val lit = HashSet<Int>()
        listOf(0, 5, 13, 18).forEachIndexed { n, ox ->
            GLYPHS[digits[n].digitToInt()].forEachIndexed { i, b ->
                if (b == '1') lit.add((1 + i / 3) * 23 + ox + 1 + i % 3)
            }
        }
        if (time.second % 2 == 0) {
            lit.add(2 * 23 + 11)
            lit.add(4 * 23 + 11)
        }
        val p = fly.value
        for (k in 0 until 161) {
            val tx = (k % 23 + 0.5f) * step
            val ty = (k / 23 + 0.5f) * step
            val from = Offset(seeds[k].x * size.width, seeds[k].y * size.height)
            val on = k in lit
            drawCircle(color.copy(alpha = if (on) 1f else 0.2f), if (on) step * 0.42f else step * 0.13f, from + (Offset(tx, ty) - from) * p)
        }
    }
}

private fun polar(c: Offset, angle: Float, r: Float) = Offset(c.x + cos(angle) * r, c.y + sin(angle) * r)

/** Перемычка между двумя кругами (алгоритм metaball), из-за неё капли «слипаются». */
private fun bridge(c1: Offset, r1: Float, c2: Offset, r2: Float): Path? {
    val d = hypot(c2.x - c1.x, c2.y - c1.y)
    val max = r1 + r2 * 1.6f
    if (d > max || d <= kotlin.math.abs(r1 - r2)) return null
    val overlap = d < r1 + r2
    val u1 = if (overlap) acos(((r1 * r1 + d * d - r2 * r2) / (2 * r1 * d)).coerceIn(-1f, 1f)) else 0f
    val u2 = if (overlap) acos(((r2 * r2 + d * d - r1 * r1) / (2 * r2 * d)).coerceIn(-1f, 1f)) else 0f
    val base = atan2(c2.y - c1.y, c2.x - c1.x)
    val spread = acos(((r1 - r2) / d).coerceIn(-1f, 1f))
    val v = 0.5f
    val a1 = base + u1 + (spread - u1) * v
    val a2 = base - u1 - (spread - u1) * v
    val pi = Math.PI.toFloat()
    val b1 = base + pi - u2 - (pi - u2 - spread) * v
    val b2 = base - pi + u2 + (pi - u2 - spread) * v
    val p1 = polar(c1, a1, r1)
    val p2 = polar(c1, a2, r1)
    val p3 = polar(c2, b1, r2)
    val p4 = polar(c2, b2, r2)
    val total = r1 + r2
    val k = min(v * 2.4f, hypot(p3.x - p1.x, p3.y - p1.y) / total) * min(1f, d * 2 / total)
    val h1 = polar(p1, a1 - pi / 2, r1 * k)
    val h2 = polar(p2, a2 + pi / 2, r1 * k)
    val h3 = polar(p3, b1 + pi / 2, r2 * k)
    val h4 = polar(p4, b2 - pi / 2, r2 * k)
    return Path().apply {
        moveTo(p1.x, p1.y)
        cubicTo(h1.x, h1.y, h3.x, h3.y, p3.x, p3.y)
        lineTo(p4.x, p4.y)
        cubicTo(h4.x, h4.y, h2.x, h2.y, p2.x, p2.y)
        close()
    }
}

data class Drop(val title: String, val subtitle: String)

/** Домашние задания в виде плавающих капель. */
@Composable
fun Drops(items: List<Drop>, onClick: () -> Unit) {
    val s = LocalSettings.current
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
    val fill = MaterialTheme.colorScheme.primary
    val rows = (items.size + 2) / 3
    BoxWithConstraints(Modifier.fillMaxWidth().height((rows * 100 + 20).dp)) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val unit = density.density
        fun size(i: Int) = if (i < 2) 92f else 72f + (i % 3) * 6
        fun center(i: Int): Offset {
            val x = width * (0.2f + (i % 3) * 0.3f) + (if ((i / 3) % 2 == 0) 12 else -12) * unit
            val y = (62 + (i / 3) * 96) * unit
            return Offset(x + sin(t * 0.7f + i * 1.7f) * 12 * unit, y + cos(t * 0.9f + i * 1.7f) * 10 * unit)
        }
        Canvas(Modifier.fillMaxSize()) {
            val circles = items.indices.map { center(it) to size(it) * unit / 2 }
            val satellites = circles.mapIndexed { i, (c, r) ->
                Offset(c.x + cos(t + i * 1.7f) * r * 1.15f, c.y + sin(t * 1.3f + i * 1.7f) * r * 1.15f) to r * 0.34f
            }
            circles.forEachIndexed { i, (c, r) ->
                drawCircle(fill, r, c)
                val (sc, sr) = satellites[i]
                drawCircle(fill, sr, sc)
                bridge(c, r, sc, sr)?.let { drawPath(it, fill) }
                for (j in i + 1 until circles.size) bridge(c, r, circles[j].first, circles[j].second)?.let { drawPath(it, fill) }
            }
        }
        items.forEachIndexed { i, item ->
            val d = size(i).dp
            Box(
                Modifier
                    .offset {
                        val c = center(i)
                        IntOffset((c.x - d.toPx() / 2).roundToInt(), (c.y - d.toPx() / 2).roundToInt())
                    }
                    .size(d)
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${item.title}\n${item.subtitle}",
                    color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                )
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
        List(36) { Triple(Random.nextFloat() * 6.283f, 20f + Random.nextFloat() * 90f, 1f + Random.nextFloat() * 3f) }
    }
    LaunchedEffect(burst?.id) {
        if (burst != null && s.particles && s.duration > 0 && s.ui == Ui.NOTHING) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween((s.duration * 1.3f).toInt(), easing = LinearOutSlowInEasing))
        }
    }
    val color = MaterialTheme.colorScheme.onBackground
    Canvas(Modifier.fillMaxSize()) {
        val k = progress.value
        if (burst != null && k < 1f) {
            dots.forEach { (angle, distance, r) ->
                drawCircle(color.copy(alpha = 1f - k), r * density, polar(burst.at, angle, distance * density * k))
            }
        }
    }
}
