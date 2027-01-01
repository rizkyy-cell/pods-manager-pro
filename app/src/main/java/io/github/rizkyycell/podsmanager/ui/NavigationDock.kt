package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.lerp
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
import kotlinx.coroutines.launch

@Composable
fun NavigationDock(
    layer: GraphicsLayer,
    pager: PagerState,
    folded: Boolean,
    glass: Boolean,
    modifier: Modifier,
    onUnfold: () -> Unit,
    onSearch: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val inset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val scope = rememberCoroutineScope()
    val fold = animateFloatAsState(if (folded) 1f else 0f, spring(dampingRatio = 0.84f, stiffness = 260f), label = "lipat")
    val grab = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }
    var touching by remember { mutableStateOf(false) }
    val lift = animateFloatAsState(if (touching) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 420f), label = "angkat")
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val push = animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "tekan")
    val place = { if (holding) grab.value else pager.currentPage + pager.currentPageOffsetFraction }
    val target by remember { derivedStateOf { if (holding) grab.value.roundToInt() else pager.targetPage } }
    val last = Tab.entries.lastIndex
    Physical {
        BoxWithConstraints(modifier.fillMaxWidth().height(Dock.HEIGHT.dp + inset)) {
            val wide = constraints.maxWidth.toFloat()
            val dock = remember(wide, density.density, rtl) { Dock(wide, density.density, Tab.entries.size, rtl) }
            Glass(layer, glass) {
                val now = fold.value
                Shapes(
                    dock.bar(now),
                    dock.orb(now).grow(1f + 0.1f * push.value),
                    dock.bead(place(), now, lift.value),
                    (1f - now * 2.5f).coerceIn(0f, 1f),
                    dock.melt(now),
                )
            }
            val area = dock.bar(0f)
            val guide = LocalGuide.current
            val drag = rememberDraggableState { distance ->
                scope.launch { grab.snapTo((grab.value + dock.steps(distance)).coerceIn(0f, last.toFloat())) }
            }
            Box(
                Modifier
                    .at { area }
                    .size((area.wide * 2 / density.density).dp, Dock.BAR.dp)
                    .onGloballyPositioned { guide?.places?.set(Spot.MENU, it) }
                    .draggable(
                        drag,
                        Orientation.Horizontal,
                        enabled = !folded,
                        onDragStarted = {
                            grab.snapTo(place().coerceIn(0f, last.toFloat()))
                            holding = true
                            touching = true
                        },
                        onDragStopped = { speed ->
                            touching = false
                            val goal = (grab.value + dock.steps(speed) * 0.08f).roundToInt().coerceIn(0, last)
                            val pages = scope.launch { pager.animateScrollToPage(goal) }
                            grab.animateTo(goal.toFloat(), spring(dampingRatio = 0.72f, stiffness = 380f))
                            pages.join()
                            holding = false
                        },
                    )
                    .then(if (folded) Modifier.clearAndSetSemantics { } else Modifier.selectableGroup()),
            ) {
                Tab.entries.forEachIndexed { index, tab ->
                    Item(
                        tab,
                        index == target,
                        !folded,
                        Modifier
                            .absoluteOffset {
                                val now = fold.value
                                val x = dock.item(index.toFloat(), now) - dock.part / 2 - (area.x - area.wide)
                                IntOffset(x.roundToInt(), (dock.bar(now).y - area.y).roundToInt())
                            }
                            .width((dock.part / density.density).dp)
                            .graphicsLayer {
                                val near = (1f - abs(place() - index)).coerceIn(0f, 1f)
                                alpha = 1f - (1f - near) * (fold.value * 2.4f).coerceIn(0f, 1f)
                            },
                        { (1f - fold.value * 2.4f).coerceIn(0f, 1f) },
                    ) { onSelect(index) }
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
                    .semantics { contentDescription = tr("Cari fitur dan setelan") },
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
        }
    }
}

private fun Modifier.at(blob: () -> Blob): Modifier = absoluteOffset {
    val now = blob()
    IntOffset((now.x - now.wide).roundToInt(), (now.y - now.tall).roundToInt())
}

@Composable
private fun Item(tab: Tab, active: Boolean, enabled: Boolean, modifier: Modifier, shown: () -> Float, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val density = LocalDensity.current
    val labelSize = with(density) { 11.dp.toSp() }
    val tint by animateColorAsState(if (active) palette.text else lerp(palette.muted, palette.text, 0.4f), label = "warna")
    val scale by animateFloatAsState(if (active) 1.14f else 1f, spring(dampingRatio = 0.45f), label = "ikon")
    var text by remember { mutableIntStateOf(0) }
    Column(
        modifier
            .height(Dock.BAR.dp)
            .clip(CircleShape)
            .selectable(active, enabled = enabled, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painterResource(tab.icon),
            null,
            Modifier.size(22.dp).graphicsLayer {
                translationY = (1f - shown()) * text / 2f
                scaleX = scale
                scaleY = scale
            },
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
