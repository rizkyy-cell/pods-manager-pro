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

class Shapes(val bar: Blob, val orb: Blob, val bead: Blob, val show: Float, val melt: Float, val press: Float, val glow: Float)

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
                shader.setFloatUniform("press", now.press)
                shader.setFloatUniform("glow", now.glow)
                shader.setFloatUniform("unit", density)
                shader.color("tone", palette.bar)
                shader.color("ink", palette.solid)
                shader.setFloatUniform("cover", if (palette.dark) 0.46f else 0.42f)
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
fun Drop(layer: GraphicsLayer, enabled: Boolean, shapes: () -> Shapes, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val lens = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching { RuntimeShader(DROP) }.getOrNull() else null
    }
    val shaped = if (enabled && lens != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier.bent(lens, palette, shapes)
    } else {
        Modifier.drawWithContent {
            val now = shapes()
            val outline = Path().apply { addRoundRect(round(now.bead)) }
            clipPath(outline) {
                this@drawWithContent.drawContent()
                drawRect(palette.solid.copy(alpha = 0.1f * (1f - now.press)))
            }
            drawPath(outline, palette.solid.copy(alpha = 0.3f * now.press), style = Stroke(1.dp.toPx()))
        }
    }
    Box(Modifier.fillMaxSize().then(shaped)) {
        Box(Modifier.fillMaxSize().drawBehind { page(palette, layer) })
        Glass(layer, enabled) {
            val now = shapes()
            Shapes(now.bar, now.orb, now.bead, 0f, now.melt, now.press, now.glow)
        }
        content()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.bent(shader: RuntimeShader, palette: Palette, shapes: () -> Shapes): Modifier = graphicsLayer {
    val now = shapes()
    shader.blob("bead", now.bead)
    shader.setFloatUniform("press", now.press)
    shader.setFloatUniform("unit", density)
    shader.color("ink", palette.solid)
    shader.setFloatUniform("shine", if (palette.dark) 0.5f else 0.4f)
    shader.setFloatUniform("shade", if (palette.dark) 0.4f else 0.16f)
    renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "page").asComposeRenderEffect()
    clip = true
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
            drawRoundRect(palette.solid.copy(alpha = 0.1f * now.show * (1f - now.press)), start, size, corner)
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

private const val BLUR = 8f

private const val LENS = """
uniform shader page;
uniform float4 bar;
uniform float4 orb;
uniform float4 bead;
uniform float show;
uniform float melt;
uniform float press;
uniform float glow;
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
    float depth = clamp(1.0 + edge / (24.0 * unit), 0.0, 1.0);
    float2 normal = float2(0.0);
    float2 push = float2(0.0);
    if (depth > 0.0) {
        normal = facing(float2(form(p + x) - form(p - x), form(p + y) - form(p - y)));
        push = -normal * 24.0 * unit * curve(depth);
    }
    float held = show * (1.0 - press) * clamp(0.5 - pill(p, bead), 0.0, 1.0);
    float2 sun = float2(-0.6, -0.8);

    float3 rgb;
    if (length(push) > 0.5) {
        rgb = float3(page.eval(p + push * 1.1).r, page.eval(p + push).g, page.eval(p + push * 0.9).b);
    } else {
        rgb = float3(page.eval(p).rgb);
    }
    float grey = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = clamp(mix(float3(grey), rgb, 1.5), 0.0, 1.0);
    rgb = mix(rgb, tone, cover);
    rgb = mix(rgb, ink, held * 0.1);
    if (glow > 0.0 && pill(p, bar) < 0.0) {
        float span = bar.w * 3.0;
        rgb += glow * (0.06 + 0.15 * smoothstep(span, span * 0.5, distance(p, bead.xy)));
    }

    float rim = smoothstep(-1.5 * unit, -0.3 * unit, edge);
    float lit = abs(dot(normal, sun));
    rgb += shine * rim * (0.22 + 0.78 * lit * lit);
    rgb += shine * 0.16 * depth * depth * lit;
    rgb = clamp(rgb, 0.0, 1.0);
    return half4(half3(rgb * solid), half(solid + dark * (1.0 - solid)));
}
"""

private const val DROP = """
uniform shader page;
uniform float4 bead;
uniform float press;
uniform float unit;
uniform float3 ink;
uniform float shine;
uniform float shade;

float pill(float2 p) {
    float r = min(bead.z, bead.w);
    float2 q = abs(p - bead.xy) - bead.zw + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 p) {
    float edge = pill(p);
    float reach = 16.0 * unit;
    if (edge > reach) return half4(0.0);
    float away = 1.0 - clamp(edge / reach, 0.0, 1.0);
    float dark = shade * press * away * away;
    float solid = clamp(0.5 - edge, 0.0, 1.0);
    if (solid <= 0.0) return half4(0.0, 0.0, 0.0, half(dark));

    float2 x = float2(1.0, 0.0);
    float2 y = float2(0.0, 1.0);
    float2 side = float2(pill(p + x) - pill(p - x), pill(p + y) - pill(p - y));
    side /= max(length(side), 0.0001);
    float depth = clamp(1.0 + edge / (10.0 * unit), 0.0, 1.0);
    float bend = (1.0 - sqrt(max(1.0 - depth * depth, 0.0))) * 14.0 * unit * press;
    float3 rgb = float3(page.eval(p - side * bend).rgb);
    if (bend > 0.3) {
        float2 place = (p - bead.xy) / bead.zw;
        float split = bend * clamp(abs(place.x * place.y) * 1.4, 0.0, 0.7);
        rgb.r = 0.5 * (page.eval(p - side * (bend + split)).r + page.eval(p - side * (bend + split * 0.5)).r);
        rgb.b = 0.5 * (page.eval(p - side * (bend - split)).b + page.eval(p - side * (bend - split * 0.5)).b);
    }
    rgb = mix(rgb, ink, 0.1 * (1.0 - press));
    rgb *= 1.0 - press * (0.03 + 0.16 * smoothstep(-8.0 * unit, 0.0, edge));
    float lit = abs(dot(side, float2(-0.6, -0.8)));
    rgb += shine * press * smoothstep(-1.5 * unit, -0.3 * unit, edge) * (0.25 + 0.75 * lit * lit);
    rgb = clamp(rgb, 0.0, 1.0);
    return half4(half3(rgb * solid), half(solid + dark * (1.0 - solid)));
}
"""
