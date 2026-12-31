package io.github.rizkyycell.podsmanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

object Replay {
    val welcome = MutableStateFlow(false)
    val tutorial = MutableStateFlow(false)
}

class Guide {
    var active by mutableStateOf<Spot?>(null)
    val places = HashMap<Spot, LayoutCoordinates>()

    fun area(spot: Spot): Rect? = places[spot]?.takeIf { it.isAttached }?.boundsInRoot()?.takeIf { it.width > 0f && it.height > 0f }
}

enum class Spot { BATTERY, MENU, POPUP, WIDGET, HELP }

val LocalGuide = staticCompositionLocalOf<Guide?> { null }

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.spot(key: Spot): Modifier = composed {
    val guide = LocalGuide.current
    if (guide == null) {
        Modifier
    } else {
        val requester = remember { BringIntoViewRequester() }
        LaunchedEffect(guide.active == key) {
            if (guide.active != key) return@LaunchedEffect
            repeat(2) {
                delay(420)
                val size = guide.area(key)?.size
                if (size != null) requester.bringIntoView(Rect(0f, -size.height * 0.2f, size.width, size.height + 420f)) else requester.bringIntoView()
            }
        }
        Modifier.bringIntoViewRequester(requester).onGloballyPositioned { guide.places[key] = it }
    }
}

private enum class Gesture { TAP, SIDE, DOWN }

private class Lesson(val spot: Spot, val tab: Tab, val page: Page?, val gesture: Gesture, val title: String, val detail: String)

private val lessons = listOf(
    Lesson(Spot.BATTERY, Tab.HOME, null, Gesture.TAP, "Baterai TWS", "Kiri, kanan, dan case (kotak pengisi daya). Kuning saat hampir habis, merah saat kritis."),
    Lesson(Spot.MENU, Tab.HOME, null, Gesture.SIDE, "Pindah halaman", "Ketuk menu di bawah, atau geser layar ke samping."),
    Lesson(Spot.POPUP, Tab.POPUP, null, Gesture.DOWN, "Popup baterai", "Muncul saat case dibuka. Geser ke bawah atau ketuk X untuk menutupnya."),
    Lesson(Spot.WIDGET, Tab.HOME, Page.WIDGETS, Gesture.TAP, "Widget", "Ketuk satu gaya untuk mengubah gambar dan warnanya, lalu pasang di layar utama."),
    Lesson(Spot.HELP, Tab.SETTINGS, null, Gesture.TAP, "Butuh bantuan?", "Cek popup, pertanyaan umum, dan laporan masalah ada di sini."),
)

@Composable
fun Tutorial(guide: Guide, navigator: Navigator, onDone: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val lesson = lessons[index]
    val palette = LocalPalette.current
    val finish = {
        guide.active = null
        navigator.show(Tab.HOME)
        onDone()
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(index) {
        guide.active = null
        if (lesson.page != null) navigator.open(lesson.page) else navigator.show(lesson.tab)
        delay(200)
        guide.active = lesson.spot
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60)
            tick++
        }
    }
    key(guide.active) { BackHandler { if (index > 0) index-- else finish() } }
    val seen = remember(index, tick) { guide.area(lesson.spot) }
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        },
    ) {
        val wide = constraints.maxWidth.toFloat()
        val tall = constraints.maxHeight.toFloat()
        val empty = Rect(wide / 2, tall / 2, wide / 2, tall / 2)
        val hole by animateRectAsState(seen?.inflate(14f) ?: empty, spring(dampingRatio = 0.9f, stiffness = 260f), label = "sorot")
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color(0xB8000000))
            if (hole.width > 4f) {
                drawRoundRect(Color.Black, hole.topLeft, hole.size, CornerRadius(26.dp.toPx()), blendMode = BlendMode.Clear)
            }
        }
        if (seen != null) Hand(lesson.gesture, hole)
        val below = (seen ?: empty).center.y < tall / 2
        val shape = RoundedCornerShape(26.dp)
        Column(
            Modifier
                .align(if (below) Alignment.BottomCenter else Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(18.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(palette.bar)
                .border(1.dp, palette.line, shape)
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}/${lessons.size}", color = palette.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                CloseButton(finish)
            }
            AnimatedContent(
                lesson,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(120)) },
                label = "pelajaran",
            ) { current ->
                Column(Modifier.fillMaxWidth().padding(end = 8.dp)) {
                    Text(tr(current.title), color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        tr(current.detail),
                        color = palette.muted,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (index < lessons.lastIndex) {
                    TextButton(finish) { Text(tr("Lewati"), color = palette.muted) }
                }
                Box(Modifier.weight(1f))
                if (index > 0) TextButton({ index-- }) { Text(tr("Kembali"), color = palette.text) }
                Pill(if (index == lessons.lastIndex) "Selesai" else "Lanjut") { if (index == lessons.lastIndex) finish() else index++ }
            }
        }
    }
}

@Composable
private fun Hand(gesture: Gesture, area: Rect) {
    val loop = rememberInfiniteTransition(label = "tangan")
    val phase by loop.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(1_100, 250, FastOutSlowInEasing), if (gesture == Gesture.TAP) RepeatMode.Reverse else RepeatMode.Restart),
        label = "gerak",
    )
    Canvas(Modifier.fillMaxSize()) {
        val point = place(gesture, area, phase)
        val ring = if (gesture == Gesture.TAP) phase else 0.35f
        drawCircle(Color.White.copy(alpha = 0.35f * (1f - ring * 0.6f)), 12.dp.toPx() + 18.dp.toPx() * ring, point)
    }
    Box(
        Modifier.size(76.dp).graphicsLayer {
            val point = place(gesture, area, phase)
            translationX = point.x - size.width * 0.43f
            translationY = point.y - size.height * 0.12f
            val press = if (gesture == Gesture.TAP) 1f - 0.12f * phase else 1f
            scaleX = press
            scaleY = press
            alpha = if (gesture == Gesture.TAP) 0.95f else (4f * minOf(phase + 0.05f, 1.05f - phase)).coerceIn(0f, 0.95f)
        },
    ) { Icon(painterResource(R.drawable.ic_hand), null, Modifier.fillMaxSize(), Color.Unspecified) }
}

private fun place(gesture: Gesture, area: Rect, phase: Float): Offset = when (gesture) {
    Gesture.TAP -> area.center
    Gesture.SIDE -> Offset(area.left + area.width * (0.78f - 0.56f * phase), area.center.y - area.height * 0.2f)
    Gesture.DOWN -> Offset(area.center.x, area.top + area.height * (0.3f + 0.6f * phase))
}
