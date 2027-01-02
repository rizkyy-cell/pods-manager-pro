package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.Blob
import io.github.rizkyycell.podsmanager.core.Dock
import io.github.rizkyycell.podsmanager.core.tr
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun NavigationDock(
    layer: GraphicsLayer,
    pager: PagerState,
    folded: Boolean,
    glass: Boolean,
    modifier: Modifier,
    onUnfold: () -> Unit,
    onSearch: () -> Unit,
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val inset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val scope = rememberCoroutineScope()
    val last = Tab.entries.lastIndex
    val fold = animateFloatAsState(if (folded) 1f else 0f, spring(dampingRatio = 0.84f, stiffness = 260f), label = "lipat")
    val motion = remember { BeadMotion(scope, last) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val push = animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "tekan")
    val place = { if (motion.free) pager.currentPage + pager.currentPageOffsetFraction else motion.place }
    val turn: suspend (Int) -> Unit = { pager.animateScrollToPage(it) }
    val target by remember { derivedStateOf { if (motion.free) pager.targetPage else motion.goal.roundToInt() } }
    val lifted by remember { derivedStateOf { !motion.free || motion.press > 0.002f } }
    Physical {
        BoxWithConstraints(modifier.fillMaxWidth().height(Dock.HEIGHT.dp + inset)) {
            val wide = constraints.maxWidth.toFloat()
            val dock = remember(wide, density.density, rtl) { Dock(wide, density.density, Tab.entries.size, rtl) }
            val area = dock.bar(0f)
            val shift = { dock.lean(motion.lean / wide) }
            val shapes = {
                val now = fold.value
                val bar = dock.bar(now).grow(dock.swell(motion.press))
                val bead = dock.bead(place(), now, motion.scaleX, motion.scaleY)
                Shapes(
                    bar.copy(x = bar.x + shift()),
                    dock.orb(now).grow(1f + 0.1f * push.value),
                    bead.copy(x = bead.x + shift()),
                    (1f - now * 2.5f).coerceIn(0f, 1f),
                    dock.melt(now),
                    motion.press,
                    motion.press,
                )
            }
            val spot: (Int) -> Modifier = { index ->
                Modifier
                    .absoluteOffset {
                        val now = fold.value
                        val x = dock.item(index.toFloat(), now) - dock.part / 2 - (area.x - area.wide)
                        IntOffset(x.roundToInt(), (dock.bar(now).y - area.y).roundToInt())
                    }
                    .width((dock.part / density.density).dp)
            }
            val frame = Modifier
                .at { area }
                .size((area.wide * 2 / density.density).dp, Dock.BAR.dp)
            val swelling = Modifier.graphicsLayer {
                val size = dock.swell(motion.press)
                scaleX = size
                scaleY = size
                translationX = shift()
            }
            val guide = LocalGuide.current
            Glass(layer, glass, shapes)
            Box(
                frame
                    .onGloballyPositioned { guide?.places?.set(Spot.MENU, it) }
                    .pointerInput(dock, folded) { if (!folded) holdBead(dock, motion, area.x - area.wide, place, turn) }
                    .then(swelling)
                    .then(if (folded) Modifier.clearAndSetSemantics { } else Modifier.selectableGroup()),
            ) {
                Tab.entries.forEachIndexed { index, tab ->
                    Face(
                        tab,
                        index == target && !lifted,
                        spot(index)
                            .graphicsLayer {
                                val near = (1f - abs(place() - index)).coerceIn(0f, 1f)
                                alpha = 1f - (1f - near) * (fold.value * 2.4f).coerceIn(0f, 1f)
                            }
                            .clip(CircleShape)
                            .selectable(index == target, enabled = !folded, role = Role.Tab) {
                                if (index != target) motion.travel(place(), index, turn)
                            },
                        { (1f - fold.value * 2.4f).coerceIn(0f, 1f) },
                    )
                }
            }
            if (folded) {
                Box(
                    Modifier
                        .at { dock.bar(1f).copy(x = dock.item(0f, 1f), wide = Dock.SMALL / 2 * density.density) }
                        .size(Dock.SMALL.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onUnfold)
                        .semantics { contentDescription = tr("Tampilkan menu") },
                )
            }
            Box(
                Modifier
                    .at { dock.orb(fold.value).let { it.copy(wide = Dock.SMALL / 2 * density.density, tall = Dock.SMALL / 2 * density.density) } }
                    .size(Dock.SMALL.dp)
                    .clip(CircleShape)
                    .clickable(source, ripple(), role = Role.Button, onClick = onSearch)
                    .semantics { contentDescription = tr("Cari fitur dan pengaturan") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_search),
                    null,
                    Modifier.size(24.dp).graphicsLayer {
                        val size = 1f + 0.1f * push.value
                        scaleX = size
                        scaleY = size
                    },
                    LocalPalette.current.text,
                )
            }
            if (lifted && !folded) {
                Drop(layer, glass, shapes) {
                    Box(frame.then(swelling).clearAndSetSemantics { }) {
                        Tab.entries.forEachIndexed { index, tab ->
                            Face(
                                tab,
                                true,
                                spot(index).graphicsLayer {
                                    val size = 1f + 0.2f * motion.press
                                    scaleX = size
                                    scaleY = size
                                },
                                { 1f },
                            )
                        }
                    }
                }
            }
        }
    }
}

private suspend fun PointerInputScope.holdBead(
    dock: Dock,
    motion: BeadMotion,
    start: Float,
    place: () -> Float,
    turn: suspend (Int) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    var grabbed = abs(start + down.position.x - dock.item(place(), 0f)) <= dock.part / 2
    var dragging = false
    var last = down.position.x
    if (grabbed) motion.grab(place())
    try {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (dragging) change.consume()
                break
            }
            if (!dragging && abs(change.position.x - last) > viewConfiguration.touchSlop) {
                dragging = true
                if (!grabbed) motion.grab(place())
                grabbed = true
            }
            if (dragging) {
                val distance = change.position.x - last
                motion.drag(dock.steps(distance), distance, change.uptimeMillis)
                last = change.position.x
                change.consume()
            }
        }
    } finally {
        if (dragging) motion.settle(pages = turn) else if (grabbed) motion.letGo(turn)
    }
}

private fun Modifier.at(blob: () -> Blob): Modifier = absoluteOffset {
    val now = blob()
    IntOffset((now.x - now.wide).roundToInt(), (now.y - now.tall).roundToInt())
}

@Composable
private fun Face(tab: Tab, active: Boolean, modifier: Modifier, shown: () -> Float) {
    val palette = LocalPalette.current
    val labelSize = with(LocalDensity.current) { 11.dp.toSp() }
    val tint = if (active) palette.accent else palette.text
    var text by remember { mutableIntStateOf(0) }
    Column(
        modifier.height(Dock.BAR.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painterResource(tab.icon),
            null,
            Modifier.size(22.dp).graphicsLayer { translationY = (1f - shown()) * text / 2f },
            tint,
        )
        Text(
            tr(tab.label),
            color = tint,
            fontSize = labelSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.onSizeChanged { text = it.height }.graphicsLayer { alpha = shown() },
        )
    }
}
