package io.github.rizkyycell.podsmanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val LENGTH = 2_600

private fun part(time: Float, from: Float, to: Float): Float =
    FastOutSlowInEasing.transform(((time - from) / (to - from)).coerceIn(0f, 1f))

@Composable
fun Intro(onDone: () -> Unit) {
    val palette = LocalPalette.current
    val clock = remember { Animatable(0f) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        clock.animateTo(1f, tween(LENGTH, easing = LinearEasing))
        done()
    }
    BackHandler { done() }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - part(clock.value, 0.9f, 1f) }
            .background(palette.background)
            .pointerInput(Unit) { detectTapGestures { done() } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { scene(clock.value, palette.text, palette.accent, palette.background) }
        Column(
            Modifier.offset(y = 150.dp).graphicsLayer {
                val shown = part(clock.value, 0.55f, 0.72f)
                alpha = shown
                translationY = (1f - shown) * 24.dp.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Pods Manager Pro", color = palette.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                "Made by JR\u4E42REZKYY",
                color = palette.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp).graphicsLayer { alpha = part(clock.value, 0.68f, 0.82f) },
            )
        }
    }
}

private fun DrawScope.scene(time: Float, ink: androidx.compose.ui.graphics.Color, accent: androidx.compose.ui.graphics.Color, back: androidx.compose.ui.graphics.Color) {
    val unit = 1.dp.toPx()
    val middle = Offset(size.width / 2, size.height / 2)
    val spark = part(time, 0f, 0.14f)
    val fade = 1f - part(time, 0.16f, 0.24f)
    if (fade > 0f) {
        drawCircle(accent, 5 * unit * spark, middle, fade)
        repeat(9) { index ->
            val x = middle.x + (index - 4) * 11 * unit
            val tall = (6 + 22 * sin(time * 40 + index).let { it * it }) * unit * spark * (1f - kotlin.math.abs(index - 4) / 6f)
            drawLine(ink, Offset(x, middle.y - tall), Offset(x, middle.y + tall), 3 * unit, StrokeCap.Round, alpha = fade * 0.7f)
        }
    }
    repeat(3) { index ->
        val wave = part(time, 0.44f + index * 0.07f, 0.72f + index * 0.07f)
        if (wave > 0f && wave < 1f) {
            drawCircle(accent, (50 + 170 * wave) * unit, middle, (1f - wave) * 0.6f, Stroke(2 * unit))
        }
    }
    val ring = part(time, 0.46f, 0.66f)
    if (ring > 0f) {
        val radius = 86 * unit
        drawArc(ink, -90f, 360f * ring, false, Offset(middle.x - radius, middle.y - radius), Size(radius * 2, radius * 2), 0.35f, Stroke(2 * unit, cap = StrokeCap.Round))
    }
    val show = part(time, 0.12f, 0.26f)
    if (show <= 0f) return
    val rise = part(time, 0.26f, 0.48f)
    val turn = part(time, 0.34f, 0.62f)
    listOf(-1f, 1f).forEach { side ->
        val angle = (turn * 2 * PI).toFloat()
        val spread = 26 * unit + 14 * unit * sin(turn * PI).toFloat()
        val x = middle.x + side * spread * cos(angle)
        val y = middle.y - rise * 38 * unit + side * spread * sin(angle) * 0.5f + (1f - rise) * 14 * unit
        drawRoundRect(ink, Offset(x - 4.5f * unit, y), Size(9 * unit, 30 * unit), CornerRadius(4.5f * unit), alpha = show)
        drawCircle(ink, 13 * unit, Offset(x, y), show)
        drawCircle(accent, 4 * unit, Offset(x, y), show)
    }
    val width = 104 * unit * (0.85f + 0.15f * show)
    val body = Offset(middle.x - width / 2, middle.y + 4 * unit)
    drawRoundRect(back, body, Size(width, 54 * unit), CornerRadius(24 * unit), alpha = show)
    drawRoundRect(ink, body, Size(width, 54 * unit), CornerRadius(24 * unit), Stroke(3 * unit), alpha = show)
    val open = part(time, 0.24f, 0.4f)
    val lidY = body.y - 30 * unit - open * 62 * unit
    drawRoundRect(ink, Offset(body.x, lidY), Size(width, 24 * unit), CornerRadius(12 * unit), Stroke(3 * unit), alpha = show * (1f - part(time, 0.34f, 0.46f)))
    drawCircle(accent, 3.5f * unit, Offset(middle.x, body.y + 30 * unit), show)
}
