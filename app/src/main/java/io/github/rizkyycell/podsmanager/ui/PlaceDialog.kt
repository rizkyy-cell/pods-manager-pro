package io.github.rizkyycell.podsmanager.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.rizkyycell.podsmanager.core.ImagePlace
import io.github.rizkyycell.podsmanager.core.tr

@Composable
fun PlaceDialog(
    image: Bitmap,
    ratio: Float,
    initial: ImagePlace,
    extra: @Composable () -> Unit = {},
    onClose: () -> Unit,
    onDone: (ImagePlace) -> Unit,
) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(28.dp)
    val picture = remember(image) { image.asImageBitmap() }
    var place by remember(image) { mutableStateOf(initial) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .popIn()
                .clip(shape)
                .background(palette.bar)
                .border(1.dp, palette.line, shape)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("Atur posisi gambar"),
                    color = palette.text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                CloseButton(onClose)
            }
            Box(Modifier.fillMaxWidth().height(if (ratio < 1.2f) 300.dp else 230.dp), contentAlignment = Alignment.Center) {
                Canvas(
                    Modifier
                        .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1.2f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF141417))
                        .border(1.dp, palette.divider, RoundedCornerShape(22.dp))
                        .pointerInput(image, ratio) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                place = place.moved(
                                    pan.x, pan.y, zoom, image.width, image.height, size.width.toFloat(), size.height.toFloat(),
                                )
                            }
                        },
                ) {
                    val frame = place.frame(image.width, image.height, size.width, size.height)
                    drawImage(
                        picture,
                        dstOffset = IntOffset(frame.left.toInt(), frame.top.toInt()),
                        dstSize = IntSize(frame.width.toInt().coerceAtLeast(1), frame.height.toInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.Medium,
                    )
                }
            }
            Text(tr("Geser untuk memindah, cubit untuk memperbesar"), color = palette.muted, fontSize = 13.sp)
            extra()
            Choice("Cara tampil", listOf(false to "Penuh", true to "Utuh"), place.fit) { value -> place = place.fitted(value) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Ukuran gambar"), color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("${(place.zoom * 100).toInt()}%", color = palette.muted, fontSize = 14.sp)
            }
            PlainSlider("Ukuran gambar", place.zoom, place.smallest..ImagePlace.MAX_ZOOM) { place = place.zoomed(it) }
            Pill("Pakai", modifier = Modifier.fillMaxWidth()) { onDone(place) }
            TextButton({ place = place.fitted(place.fit) }, Modifier.fillMaxWidth()) {
                Text(tr("Kembalikan ke tengah"), color = palette.muted)
            }
        }
    }
}
