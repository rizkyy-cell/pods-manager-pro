package io.github.rizkyycell.podsmanager.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.rizkyycell.podsmanager.core.CropArea
import io.github.rizkyycell.podsmanager.core.CropBox
import io.github.rizkyycell.podsmanager.core.tr

private const val MAX_WIDTH = 1_200

@Composable
fun CropDialog(image: Bitmap, ratio: Float, onClose: () -> Unit, onArea: (CropArea) -> Unit = {}, onDone: (Bitmap) -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(28.dp)
    val picture = remember(image) { image.asImageBitmap() }
    var box by remember(image) { mutableStateOf(CropBox(image.width, image.height, ratio)) }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(palette.bar).border(1.dp, palette.line, shape).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr("Potong foto"), color = palette.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(18.dp))
                    .pointerInput(image) {
                        detectTransformGestures { _, pan, zoom, _ -> box = box.moved(pan.x / size.width, pan.y / size.height, zoom) }
                    },
            ) {
                val area = box.area()
                drawImage(
                    picture,
                    IntOffset(area.left, area.top),
                    IntSize(area.width, area.height),
                    IntOffset.Zero,
                    IntSize(size.width.toInt(), size.height.toInt()),
                )
            }
            Text(tr("Geser untuk memindah, cubit untuk memperbesar"), color = palette.muted, fontSize = 13.sp)
            Pill("Pakai", modifier = Modifier.fillMaxWidth()) {
                onArea(box.area())
                onDone(cut(image, box))
            }
            TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(tr("Batal"), color = palette.muted) }
        }
    }
}

private fun cut(image: Bitmap, box: CropBox): Bitmap {
    val area = box.area()
    val part = Bitmap.createBitmap(image, area.left, area.top, area.width, area.height)
    if (part.width <= MAX_WIDTH) return part
    return Bitmap.createScaledBitmap(part, MAX_WIDTH, (part.height.toLong() * MAX_WIDTH / part.width).toInt().coerceAtLeast(1), true)
}
