package io.github.rizkyycell.podsmanager.ui

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import kotlinx.coroutines.delay

class Entrance(private val once: Boolean = false) {
    private var start = 0L
    private var count = 0

    fun wait(): Long? {
        if (!ValueAnimator.areAnimatorsEnabled()) return null
        val now = SystemClock.uptimeMillis()
        if (start == 0L) start = now
        if (now - start > WINDOW) return if (once) null else 0L
        return count++.coerceAtMost(MAX_STEPS) * STEP
    }

    private companion object {
        const val WINDOW = 400L
        const val MAX_STEPS = 8
        const val STEP = 45L
    }
}

val LocalEntrance = staticCompositionLocalOf<Entrance?> { null }

val LocalPageScroll = staticCompositionLocalOf<ScrollState?> { null }

fun Modifier.appear(): Modifier = composed {
    val entrance = LocalEntrance.current
    val wait = remember { entrance?.wait() }
    val shown = remember { Animatable(if (wait == null) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (wait != null) {
            delay(wait)
            shown.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 22.dp.toPx()
    }
}

fun Modifier.popIn(): Modifier = composed {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 420f)) }
    graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        scaleX = 0.9f + 0.1f * shown.value
        scaleY = 0.9f + 0.1f * shown.value
    }
}

fun Modifier.fadeStart(): Modifier = composed {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(320)) }
    graphicsLayer { alpha = shown.value }
}

@Composable
fun <T> Levels(value: T, deeper: (T) -> Boolean, content: @Composable (T) -> Unit) {
    KeepScroll(deeper(value))
    AnimatedContent(
        value,
        Modifier.fillMaxWidth(),
        transitionSpec = {
            val way = if (deeper(targetState)) 1 else -1
            (slideInHorizontally(tween(320)) { it / 4 * way } + fadeIn(tween(320))) togetherWith
                (slideOutHorizontally(tween(320)) { -it / 6 * way } + fadeOut(tween(180))) using
                SizeTransform(clip = false) { _, _ -> snap() }
        },
        contentKey = deeper,
        label = "tingkat",
    ) { current ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) { content(current) }
    }
}

@Composable
private fun KeepScroll(deep: Boolean) {
    val scroll = LocalPageScroll.current ?: return
    var place by rememberSaveable { mutableIntStateOf(0) }
    var known by remember { mutableStateOf(deep) }
    LaunchedEffect(deep) {
        if (deep == known) return@LaunchedEffect
        known = deep
        if (deep) {
            place = scroll.value
            scroll.scrollTo(0)
        } else {
            repeat(2) { withFrameNanos { } }
            scroll.scrollTo(place)
        }
    }
}

@Composable
fun EditorHeader(title: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            tr(title),
            color = LocalPalette.current.text,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).padding(start = 4.dp, end = 12.dp),
        )
        CloseButton(onClose)
    }
}

@Composable
fun CloseButton(onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .size(44.dp)
            .pressable(onClick)
            .clip(CircleShape)
            .background(palette.glass)
            .border(1.dp, palette.line, CircleShape)
            .semantics { contentDescription = tr("Tutup") },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(R.drawable.ic_close), null, Modifier.size(20.dp), palette.text) }
}

@Composable
fun rememberBack(): () -> Unit {
    val owner = LocalOnBackPressedDispatcherOwner.current
    return { owner?.onBackPressedDispatcher?.onBackPressed() }
}

@Composable
fun Reveal(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible,
        Modifier.fillMaxWidth(),
        enter = fadeIn(tween(260, 60)) + expandVertically(tween(300), clip = false),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(260), clip = false),
        label = "tampil",
    ) { Column(Modifier.fillMaxWidth()) { content() } }
}

private fun shape(text: String): String = text.filterNot { it.isDigit() }

@Composable
fun Shift(
    text: String,
    color: Color,
    size: TextUnit,
    modifier: Modifier = Modifier,
    lineHeight: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
) {
    var now by remember { mutableStateOf(text) }
    var old by remember { mutableStateOf<String?>(null) }
    val turn = remember { Animatable(1f) }
    LaunchedEffect(text) {
        if (text == now) return@LaunchedEffect
        if (shape(text) == shape(now)) {
            now = text
            return@LaunchedEffect
        }
        turn.snapTo(0f)
        old = now
        now = text
        turn.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        old = null
    }
    Box(modifier) {
        Text(
            now,
            color = color,
            fontSize = size,
            lineHeight = lineHeight,
            fontWeight = weight,
            modifier = Modifier.graphicsLayer {
                alpha = turn.value
                translationY = (1f - turn.value) * 12.dp.toPx()
            },
        )
        old?.let { gone ->
            Text(
                gone,
                color = color,
                fontSize = size,
                lineHeight = lineHeight,
                fontWeight = weight,
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .layout { item, limits ->
                        val placed = item.measure(limits.copy(minWidth = 0, minHeight = 0))
                        layout(0, 0) { placed.place(0, 0) }
                    }
                    .graphicsLayer {
                        alpha = (1f - turn.value * 1.8f).coerceIn(0f, 1f)
                        translationY = -turn.value * 12.dp.toPx()
                    },
            )
        }
    }
}
