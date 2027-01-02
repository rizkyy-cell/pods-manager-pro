package io.github.rizkyycell.podsmanager.ui

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import io.github.rizkyycell.podsmanager.art.Art
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.art.BatteryPaint
import io.github.rizkyycell.podsmanager.core.BatteryTone
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.PodsLook
import io.github.rizkyycell.podsmanager.core.batteryTone
import io.github.rizkyycell.podsmanager.data.ArtColor

@Composable
fun ArtImage(kind: ArtKind, color: ArtColor, modifier: Modifier = Modifier, mirror: Boolean = false, frame: Int = 0) {
    val context = LocalContext.current
    val sheet = remember(kind, color) { Art.sheet(context, kind, color) }
    Canvas(modifier) {
        drawIntoCanvas { canvas ->
            Art.draw(canvas.nativeCanvas, sheet, kind, frame, mirror, RectF(0f, 0f, size.width, size.height))
        }
    }
}

@Composable
fun OpeningCase(color: ArtColor, look: PodsLook, open: Boolean, modifier: Modifier = Modifier) {
    val kind = ArtKind.lid(look)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(open) {
        progress.animateTo(if (open) 1f else 0f, tween(700, easing = FastOutSlowInEasing))
    }
    ArtImage(kind, color, modifier, frame = (progress.value * (kind.frames - 1)).toInt())
}

@Composable
fun SpinningBud(color: ArtColor, modifier: Modifier = Modifier, mirror: Boolean = false) {
    val turn = rememberInfiniteTransition(label = "putar")
    val frame by turn.animateFloat(
        0f,
        ArtKind.SPIN_BUD.frames.toFloat(),
        infiniteRepeatable(tween(3_600, easing = LinearEasing)),
        label = "bingkai",
    )
    ArtImage(ArtKind.SPIN_BUD, color, modifier, mirror, frame.toInt())
}

@Composable
fun BatteryIcon(level: PodLevel, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val tint = toneColor(level)
    val fill by animateFloatAsState((level.percent ?: 0) / 100f, tween(900), label = "isi")
    val low = !level.charging && level.percent != null && batteryTone(level.percent) == BatteryTone.LOW
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val pulse = if (low || level.charging) {
        val turn = rememberInfiniteTransition(label = "denyut")
        val value by turn.animateFloat(
            1f,
            if (low) 0.4f else 0.72f,
            infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "redup",
        )
        value
    } else {
        1f
    }
    Canvas(modifier.graphicsLayer { alpha = pulse }) {
        drawIntoCanvas { canvas ->
            BatteryPaint.draw(
                canvas.nativeCanvas,
                RectF(0f, 0f, size.width, size.height),
                fill,
                level.charging,
                tint.toArgb(),
                palette.muted.toArgb(),
                paint,
            )
        }
    }
}
