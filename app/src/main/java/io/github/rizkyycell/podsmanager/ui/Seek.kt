package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

object Seek {
    var target by mutableStateOf<String?>(null)
    var deep by mutableStateOf(false)

    fun start(title: String?, inside: Boolean) {
        target = title
        deep = inside
    }

    fun stop() = start(null, false)
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.sought(title: String): Modifier = composed {
    val active = Seek.target == title
    val requester = remember { BringIntoViewRequester() }
    val flash = remember { Animatable(0f) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val palette = LocalPalette.current
    val room = with(LocalDensity.current) { 130.dp.toPx() }
    LaunchedEffect(active) {
        if (!active) {
            flash.animateTo(0f, tween(200))
            return@LaunchedEffect
        }
        repeat(2) {
            delay(360)
            requester.bringIntoView(Rect(0f, -room, area.width.toFloat(), area.height + room * 1.3f))
        }
        repeat(2) {
            flash.animateTo(1f, tween(260))
            flash.animateTo(0f, tween(420))
        }
        Seek.stop()
    }
    onSizeChanged { area = it }
        .bringIntoViewRequester(requester)
        .drawBehind {
            if (flash.value <= 0f) return@drawBehind
            val side = 8.dp.toPx()
            drawRoundRect(
                palette.solid.copy(alpha = 0.18f * flash.value),
                Offset(-side, 0f),
                Size(size.width + side * 2, size.height),
                CornerRadius(14.dp.toPx()),
            )
        }
}
