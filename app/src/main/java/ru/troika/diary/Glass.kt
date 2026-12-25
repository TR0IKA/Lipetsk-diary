package ru.troika.diary

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Слой, который «видно сквозь стекло». */
class Backdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

val LocalWallpaper = staticCompositionLocalOf<Backdrop?> { null }

fun Modifier.backdropSource(backdrop: Backdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

// Преломление: у краёв стекла картинка под ним «заворачивается» внутрь, с лёгкой цветной каймой
private const val REFRACTION = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float depth;

float sdf(float2 p) {
    float2 q = abs(p - size * 0.5) - (size * 0.5 - float2(radius, radius));
    return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 p) {
    float t = clamp(1.0 + sdf(p) / depth, 0.0, 1.0);
    float2 n = float2(
        sdf(p + float2(1.0, 0.0)) - sdf(p - float2(1.0, 0.0)),
        sdf(p + float2(0.0, 1.0)) - sdf(p - float2(0.0, 1.0))
    );
    n = n / max(length(n), 0.001);
    float2 shift = -n * t * t * depth;
    half4 color = content.eval(p + shift);
    color.r = content.eval(p + shift * 1.15).r;
    color.b = content.eval(p + shift * 0.85).b;
    return color;
}
"""

@RequiresApi(33)
private fun refraction(width: Float, height: Float, radius: Float, depth: Float, blur: RenderEffect): RenderEffect {
    val shader = RuntimeShader(REFRACTION)
    shader.setFloatUniform("size", width, height)
    shader.setFloatUniform("radius", radius)
    shader.setFloatUniform("depth", depth)
    return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), blur)
}

/**
 * Жидкое стекло поверх [backdrop]. Android 13+ — размытие и преломление, Android 12 — размытие,
 * ниже — полупрозрачная заливка.
 */
@Composable
fun Modifier.liquidGlass(backdrop: Backdrop, corner: Dp, tint: Color, blurRadius: Dp = 10.dp): Modifier {
    val glass = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { position = it.positionInRoot() }
        .clip(RoundedCornerShape(corner))
        .drawWithCache {
            val radius = corner.toPx().coerceAtMost(size.minDimension / 2f)
            val supported = Build.VERSION.SDK_INT >= 31 && size.minDimension > 0f
            if (supported && Build.VERSION.SDK_INT >= 31) {
                val blur = RenderEffect.createBlurEffect(blurRadius.toPx(), blurRadius.toPx(), Shader.TileMode.CLAMP)
                val effect = if (Build.VERSION.SDK_INT >= 33) {
                    runCatching { refraction(size.width, size.height, radius, 22.dp.toPx().coerceAtMost(size.minDimension / 2f), blur) }.getOrDefault(blur)
                } else blur
                glass.renderEffect = effect.asComposeRenderEffect()
            }
            val rim = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.25f)),
                start = Offset.Zero, end = Offset(size.width, size.height),
            )
            onDrawBehind {
                if (supported) {
                    glass.record {
                        translate(backdrop.origin.x - position.x, backdrop.origin.y - position.y) { drawLayer(backdrop.layer) }
                    }
                    drawLayer(glass)
                    drawRect(tint)
                } else {
                    drawRect(tint.copy(alpha = 0.85f))
                }
                drawRoundRect(rim, cornerRadius = CornerRadius(radius, radius), style = Stroke(1.5.dp.toPx()))
            }
        }
}
