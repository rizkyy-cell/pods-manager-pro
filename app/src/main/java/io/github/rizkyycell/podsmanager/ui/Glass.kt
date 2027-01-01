package io.github.rizkyycell.podsmanager.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.dp
import io.github.rizkyycell.podsmanager.core.Blob

class Shapes(val bar: Blob, val orb: Blob, val bead: Blob, val show: Float, val melt: Float)

@Composable
fun Glass(layer: GraphicsLayer, enabled: Boolean, shapes: () -> Shapes) {
    val lens = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching { RuntimeShader(LENS) }.getOrNull() else null
    }
    when {
        enabled && lens != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Lens(lens, layer, shapes)
        else -> Frost(layer, enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S, shapes)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Lens(shader: RuntimeShader, layer: GraphicsLayer, shapes: () -> Shapes) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val now = shapes()
                shader.blob("bar", now.bar)
                shader.blob("orb", now.orb)
                shader.blob("bead", now.bead)
                shader.setFloatUniform("show", now.show)
                shader.setFloatUniform("melt", now.melt)
                shader.setFloatUniform("unit", density)
                shader.color("tone", palette.bar)
                shader.color("ink", palette.solid)
                shader.setFloatUniform("cover", if (palette.dark) 0.56f else 0.5f)
                shader.setFloatUniform("shine", if (palette.dark) 0.5f else 0.4f)
                shader.setFloatUniform("shade", if (palette.dark) 0.36f else 0.13f)
                val soft = BLUR.dp.toPx()
                renderEffect = RenderEffect.createChainEffect(
                    RenderEffect.createRuntimeShaderEffect(shader, "page"),
                    RenderEffect.createBlurEffect(soft, soft, Shader.TileMode.CLAMP),
                ).asComposeRenderEffect()
                clip = true
            }
            .drawBehind { page(palette, layer) },
    )
}

@Composable
private fun Frost(layer: GraphicsLayer, blur: Boolean, shapes: () -> Shapes) {
    val palette = LocalPalette.current
    Box(
        Modifier.fillMaxSize().drawWithContent {
            val now = shapes()
            val outline = Path.combine(
                PathOperation.Union,
                Path().apply { addRoundRect(round(now.bar)) },
                Path().apply { addRoundRect(round(now.orb)) },
            )
            if (blur) clipPath(outline) { this@drawWithContent.drawContent() }
            drawPath(outline, palette.bar.copy(alpha = if (blur) 0.55f else 0.96f))
            drawPath(outline, if (palette.dark) palette.line else palette.divider, style = Stroke(1.dp.toPx()))
            val bead = round(now.bead)
            val corner = bead.topLeftCornerRadius
            val start = Offset(bead.left, bead.top)
            val size = Size(bead.width, bead.height)
            drawRoundRect(palette.solid.copy(alpha = 0.13f * now.show), start, size, corner)
            drawRoundRect(palette.line, start, size, corner, Stroke(1.dp.toPx()), now.show)
        },
    ) {
        if (blur) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        renderEffect = BlurEffect(52f, 52f, TileMode.Clamp)
                        clip = true
                    }
                    .drawBehind { page(palette, layer) },
            )
        }
    }
}

private fun DrawScope.page(palette: Palette, layer: GraphicsLayer) {
    drawRect(palette.background)
    translate(top = size.height - layer.size.height) {
        glows(palette, Size(layer.size.width.toFloat(), layer.size.height.toFloat()))
        drawLayer(layer)
    }
}

private fun round(blob: Blob): RoundRect = RoundRect(
    Rect(blob.x - blob.wide, blob.y - blob.tall, blob.x + blob.wide, blob.y + blob.tall),
    CornerRadius(minOf(blob.wide, blob.tall)),
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.blob(name: String, blob: Blob) = setFloatUniform(name, blob.x, blob.y, blob.wide, blob.tall)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.color(name: String, color: Color) = setFloatUniform(name, color.red, color.green, color.blue)

private const val BLUR = 7f

private const val LENS = """
uniform shader page;
uniform float4 bar;
uniform float4 orb;
uniform float4 bead;
uniform float show;
uniform float melt;
uniform float unit;
uniform float3 tone;
uniform float3 ink;
uniform float cover;
uniform float shine;
uniform float shade;

float pill(float2 p, float4 b) {
    float r = min(b.z, b.w);
    float2 q = abs(p - b.xy) - b.zw + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float form(float2 p) {
    float a = pill(p, bar);
    float b = pill(p, orb);
    if (melt < 0.5) return min(a, b);
    float h = max(melt - abs(a - b), 0.0) / melt;
    return min(a, b) - h * h * melt * 0.25;
}

float2 facing(float2 v) {
    return v / max(length(v), 0.0001);
}

float curve(float depth) {
    return 1.0 - sqrt(max(1.0 - depth * depth, 0.0));
}

half4 main(float2 p) {
    float edge = form(p);
    float reach = 16.0 * unit;
    if (edge > reach) return half4(0.0);
    float away = 1.0 - clamp(edge / reach, 0.0, 1.0);
    float dark = shade * away * away;
    float solid = clamp(0.5 - edge, 0.0, 1.0);
    if (solid <= 0.0) return half4(0.0, 0.0, 0.0, half(dark));

    float2 x = float2(1.0, 0.0);
    float2 y = float2(0.0, 1.0);
    float depth = clamp(1.0 + edge / (18.0 * unit), 0.0, 1.0);
    float2 normal = float2(0.0);
    float2 push = float2(0.0);
    if (depth > 0.0) {
        normal = facing(float2(form(p + x) - form(p - x), form(p + y) - form(p - y)));
        push = -normal * 30.0 * unit * curve(depth);
    }

    float inner = pill(p, bead);
    float held = show * clamp(0.5 - inner, 0.0, 1.0);
    float ring = 0.0;
    float glint = 0.0;
    float2 sun = float2(-0.6, -0.8);
    if (held > 0.0) {
        float2 side = facing(float2(pill(p + x, bead) - pill(p - x, bead), pill(p + y, bead) - pill(p - y, bead)));
        float inside = clamp(1.0 + inner / (12.0 * unit), 0.0, 1.0);
        push -= side * 16.0 * unit * curve(inside) * held;
        ring = smoothstep(-1.5 * unit, -0.3 * unit, inner) * held;
        glint = abs(dot(side, sun));
    }

    float3 rgb;
    if (length(push) > 0.5) {
        rgb = float3(page.eval(p + push * 1.1).r, page.eval(p + push).g, page.eval(p + push * 0.9).b);
    } else {
        rgb = float3(page.eval(p).rgb);
    }
    float grey = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = clamp(mix(float3(grey), rgb, 1.5), 0.0, 1.0);
    rgb = mix(rgb, tone, cover);
    rgb = mix(rgb, ink, held * 0.13);

    float rim = smoothstep(-1.5 * unit, -0.3 * unit, edge);
    float lit = abs(dot(normal, sun));
    rgb += shine * rim * (0.22 + 0.78 * lit * lit);
    rgb += shine * 0.16 * depth * depth * lit;
    rgb += shine * 0.6 * ring * (0.2 + 0.8 * glint * glint);
    rgb = clamp(rgb, 0.0, 1.0);
    return half4(half3(rgb * solid), half(solid + dark * (1.0 - solid)));
}
"""
