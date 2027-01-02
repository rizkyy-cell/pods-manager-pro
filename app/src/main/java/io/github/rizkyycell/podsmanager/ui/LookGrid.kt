package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.core.DeviceKind
import io.github.rizkyycell.podsmanager.core.PodsLook
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.ArtColor
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val COLUMNS = 3

@Composable
fun LookGrid(selected: PodsLook, color: ArtColor, onSelect: (PodsLook) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PodsLook.entries.chunked(COLUMNS).forEach { looks ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                looks.forEach { look -> Tile(look, look == selected, color, Modifier.weight(1f)) { onSelect(look) } }
                repeat(COLUMNS - looks.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Tile(look: PodsLook, active: Boolean, color: ArtColor, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    val line by animateColorAsState(if (active) palette.accent else palette.line, label = "garis")
    val thick by animateDpAsState(if (active) 2.dp else 1.dp, label = "tebal")
    Column(
        modifier
            .clip(shape)
            .background(palette.glass)
            .border(thick, line, shape)
            .selectable(active, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.height(58.dp), contentAlignment = Alignment.Center) {
            if (look == PodsLook.AUTO) {
                Icon(painterResource(R.drawable.ic_automatic), null, Modifier.size(28.dp), palette.text)
            } else {
                Figure(look.kind ?: DeviceKind.TWS, look, color, 60)
            }
        }
        Box(Modifier.heightIn(min = 30.dp), contentAlignment = Alignment.Center) {
            Text(
                tr(look.label),
                color = if (active) palette.text else palette.muted,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun Figure(kind: DeviceKind, look: PodsLook, color: ArtColor, tall: Int) {
    if (kind == DeviceKind.TWS) {
        Physical {
            Row(Modifier.wrapContentWidth(unbounded = true), horizontalArrangement = Arrangement.spacedBy((tall * -0.24f).dp)) {
                ArtImage(ArtKind.bud(look), color, Modifier.requiredSize((tall * 0.79f).dp, tall.dp))
                ArtImage(ArtKind.bud(look), color, Modifier.requiredSize((tall * 0.79f).dp, tall.dp), mirror = true)
            }
        }
    } else {
        ArtImage(ArtKind.of(kind, look), color, Modifier.size(tall.dp))
    }
}

@Composable
fun DeviceBadge(state: PodsState, settings: Settings) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(17.dp)
    Box(
        Modifier.size(50.dp).clip(shape).background(palette.glass).border(1.dp, palette.line, shape),
        contentAlignment = Alignment.Center,
    ) { Figure(if (state.solo == null) DeviceKind.TWS else state.kind, settings.look, settings.art, 42) }
}

@Composable
fun OwnPicture(slot: MediaSlot, settings: Settings, modifier: Modifier, fallback: @Composable () -> Unit) {
    if (slot.name !in settings.stickers) {
        fallback()
        return
    }
    val context = LocalContext.current
    val picture by produceState<ImageBitmap?>(null, slot, settings.mediaVersion) {
        value = withContext(Dispatchers.IO) { MediaFiles.cached(MediaFiles.file(context, slot), 420)?.asImageBitmap() }
    }
    Box(modifier) { picture?.let { Image(it, null, Modifier.fillMaxSize()) } }
}
