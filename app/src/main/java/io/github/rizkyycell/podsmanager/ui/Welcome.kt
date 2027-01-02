package io.github.rizkyycell.podsmanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.PodsLook
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.ArtColor
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val INTRO = 4

@Composable
fun Welcome(onClose: (() -> Unit)?, onDone: () -> Unit) {
    val palette = LocalPalette.current
    val steps = permissionSteps()
    var index by rememberSaveable { mutableIntStateOf(0) }
    val last = INTRO + steps.size
    var choosing by remember { mutableStateOf(false) }
    if (choosing) LanguageDialog { choosing = false }
    val step = steps.getOrNull(index - INTRO)
    BackHandler(index > 0 || onClose != null) { if (index > 0) index-- else onClose?.invoke() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipe = Modifier.pointerInput(last, rtl) {
        var moved = 0f
        detectHorizontalDragGestures(
            onDragStart = { moved = 0f },
            onDragEnd = {
                val way = if (rtl) -moved else moved
                if (way > 60.dp.toPx() && index > 0) index--
                if (way < -60.dp.toPx() && index < last) index++
            },
        ) { change, amount ->
            change.consume()
            moved += amount
        }
    }
    LaunchedEffect(step?.done) {
        if (step?.done == true) {
            delay(900)
            if (index < last) index++
        }
    }
    Backdrop {
        Column(
            swipe.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                Dots(index, last + 1)
                if (onClose != null) Box(Modifier.align(Alignment.CenterEnd)) { CloseButton(onClose) }
            }
            AnimatedContent(
                index,
                Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val way = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(420)) { it / 2 * way } + fadeIn(tween(420))) togetherWith
                        (slideOutHorizontally(tween(420)) { -it / 2 * way } + fadeOut(tween(260)))
                },
                contentAlignment = Alignment.Center,
                label = "sambutan",
            ) { place ->
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when {
                        place == 0 -> Hello()
                        place == 1 -> Explain("Popup baterai", "Buka case (kotak pengisi daya), lalu baterai kiri, kanan, dan case langsung muncul.") {
                            DemoPopup()
                        }
                        place == 2 -> Explain("Widget dan warna", "Pasang di layar utama. Kuning saat hampir habis, merah saat kritis.") {
                            DemoLevels()
                        }
                        place == 3 -> Explain("Lebih dari baterai", "Equalizer, ganti fungsi tombol, cari TWS, dan suara latar.") {
                            DemoFeatures()
                        }
                        place == last -> Finish()
                        else -> steps.getOrNull(place - INTRO)?.let { StepView(it) }
                    }
                }
            }
            when {
                index == last -> Pill("Mulai pakai", modifier = Modifier.fillMaxWidth(), onClick = onDone)
                step == null -> Pill(if (index == 0) "Mulai" else "Lanjut", modifier = Modifier.fillMaxWidth()) { index++ }
                step.done -> Pill("Lanjut", modifier = Modifier.fillMaxWidth()) { index++ }
                else -> Pill(step.action, modifier = Modifier.fillMaxWidth(), onClick = step.request)
            }
            Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                if (index == 0) {
                    TextButton(onClick = { choosing = true }) {
                        Icon(painterResource(R.drawable.ic_language), null, Modifier.padding(end = 8.dp).size(18.dp), palette.muted)
                        Text(Languages.name(Languages.code).orEmpty(), color = palette.muted)
                    }
                }
                if (index in 1 until last && step?.done != true) {
                    TextButton(onClick = { if (index < INTRO) index = INTRO else index++ }) {
                        Text(tr(if (step?.needed == true) "Nanti saja" else "Lewati"), color = palette.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun Dots(active: Int, count: Int) {
    val palette = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            val wide by animateDpAsState(if (index == active) 22.dp else 6.dp, spring(dampingRatio = 0.7f), label = "titik")
            Box(
                Modifier
                    .width(wide)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(if (index <= active) palette.text else palette.divider),
            )
        }
    }
}

@Composable
private fun Hello() {
    val palette = LocalPalette.current
    var open by remember { mutableStateOf(false) }
    val rise = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(350)
        open = true
        delay(420)
        launch { rise.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 120f)) }
        delay(380)
        words.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    Box(Modifier.size(270.dp, 330.dp), contentAlignment = Alignment.BottomCenter) {
        OpeningCase(ArtColor.WHITE, PodsLook.AUTO, open, Modifier.size(230.dp, 244.dp))
        Row(
            Modifier.align(Alignment.TopCenter).graphicsLayer {
                alpha = rise.value.coerceIn(0f, 1f)
                translationY = (1f - rise.value) * 90.dp.toPx()
            },
        ) {
            ArtImage(ArtKind.BUD, ArtColor.WHITE, Modifier.size(82.dp, 104.dp))
            Spacer(Modifier.width(10.dp))
            ArtImage(ArtKind.BUD, ArtColor.WHITE, Modifier.size(82.dp, 104.dp), mirror = true)
        }
    }
    Column(
        Modifier.padding(top = 26.dp).graphicsLayer {
            alpha = words.value
            translationY = (1f - words.value) * 24.dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(tr("Selamat datang"), color = palette.muted, fontSize = 16.sp)
        Text("Pods Manager Pro", color = palette.text, fontSize = 29.sp, fontWeight = FontWeight.SemiBold)
        Text(
            tr("Baterai dan kendali TWS dalam satu tempat"),
            color = palette.muted,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun Explain(title: String, detail: String, picture: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 140f)) }
    Box(
        Modifier.graphicsLayer {
            alpha = enter.value.coerceIn(0f, 1f)
            scaleX = 0.85f + 0.15f * enter.value
            scaleY = 0.85f + 0.15f * enter.value
        },
    ) { picture() }
    Text(
        tr(title),
        color = palette.text,
        fontSize = 25.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 34.dp),
    )
    Text(
        tr(detail),
        color = palette.muted,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 10.dp),
    )
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape).background(palette.glass).border(1.dp, palette.line, shape).padding(20.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun DemoPopup() = Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SpinningBud(ArtColor.WHITE, Modifier.size(84.dp, 106.dp))
        SpinningBud(ArtColor.WHITE, Modifier.size(84.dp, 106.dp), mirror = true)
        ArtImage(ArtKind.CASE, ArtColor.WHITE, Modifier.size(112.dp, 92.dp))
    }
}

@Composable
private fun DemoLevels() = Panel {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(PodLevel(80), PodLevel(20), PodLevel(10), PodLevel(60, charging = true)).forEach { level ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BatteryIcon(level, Modifier.size(50.dp, 24.dp))
                Text("${level.percent}%", color = palette.text, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun DemoFeatures() = Panel {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(R.drawable.ic_eq, R.drawable.ic_button, R.drawable.ic_find, R.drawable.ic_moon).forEach { IconBadge(it, 54) }
    }
}

@Composable
private fun StepView(step: PermissionStep) {
    val palette = LocalPalette.current
    Explain(step.title, step.detail) {
        Box(contentAlignment = Alignment.BottomEnd) {
            IconBadge(step.icon, 112)
            if (step.done) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    tr("Aktif"),
                    Modifier.size(36.dp).clip(CircleShape).background(palette.accent).padding(7.dp),
                    palette.background,
                )
            }
        }
    }
    Text(
        tr(
            when {
                step.done -> "Sudah aktif"
                step.needed -> "Wajib"
                else -> "Boleh dilewati"
            },
        ),
        color = if (step.done) palette.accent else palette.muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 14.dp),
    )
}

@Composable
private fun Finish() = Explain("Semua siap", "Buka case TWS kamu, lalu lihat popupnya muncul. Pengaturan ini bisa diubah kapan saja.") {
    val palette = LocalPalette.current
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 180f)) }
    Icon(
        painterResource(R.drawable.ic_check),
        null,
        Modifier
            .size(120.dp)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
            .clip(CircleShape)
            .background(palette.solid)
            .padding(28.dp),
        palette.onSolid,
    )
}
