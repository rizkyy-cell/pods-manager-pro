package io.github.rizkyycell.podsmanager.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.MapPoint
import io.github.rizkyycell.podsmanager.core.Mercator
import io.github.rizkyycell.podsmanager.core.Tile
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.LastPlace
import io.github.rizkyycell.podsmanager.data.MapTiles
import io.github.rizkyycell.podsmanager.data.Place
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START_LEVEL = 16.5f
private const val MAX_HELD = 80

@Composable
fun MapPage() {
    val context = LocalContext.current
    val back = rememberBack()
    val place by LastPlace.state.collectAsStateWithLifecycle()
    val last = place
    if (last == null) {
        Note("Belum ada lokasi tersimpan. Nyalakan Simpan lokasi di tab Cari.")
        return
    }
    StreetMap(last)
    Group("Tempat ini", R.drawable.ic_location) {
        InfoRow("Waktu", SimpleDateFormat("d MMM, HH.mm", Languages.locale).format(Date(last.time)))
        InfoRow("Akurasi", tr("{0} meter", last.accuracy))
        ActionRow("Petunjuk jalan", "Lewat aplikasi peta di HP", "Buka", icon = R.drawable.ic_map) { openMap(context, last) }
        ActionRow("Hapus lokasi", "Hanya tersimpan di HP ini", "Hapus", icon = R.drawable.ic_trash) {
            LastPlace.clear()
            back()
        }
    }
    Note("Ini posisi HP saat TWS terakhir tersambung. Gambar peta diunduh dari OpenStreetMap saat halaman ini dibuka.")
}

@Composable
private fun StreetMap(place: Place) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val target = remember(place) { Mercator.point(place.latitude, place.longitude) }
    var center by remember(place) { mutableStateOf(target) }
    var level by remember(place) { mutableFloatStateOf(START_LEVEL) }
    val tiles = remember { mutableStateMapOf<Tile, ImageBitmap>() }
    val shape = RoundedCornerShape(26.dp)
    val base = with(LocalDensity.current) { 200.dp.toPx().toDouble() }
    val zoom = level.roundToInt().coerceIn(3, 19)
    val side = base * 2.0.pow((level - zoom).toDouble())
    val filter = remember(palette.dark) { if (palette.dark) ColorFilter.colorMatrix(nightMatrix()) else null }
    LaunchedEffect(Unit) { MapTiles.trim(context) }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(380.dp).appear().clip(shape).background(palette.glass).border(1.dp, palette.line, shape),
    ) {
        val wide = constraints.maxWidth.toDouble()
        val tall = constraints.maxHeight.toDouble()
        val wanted = Mercator.visible(center, zoom, side, wide, tall)
        LaunchedEffect(wanted.toSet()) {
            delay(120)
            if (tiles.size > MAX_HELD) tiles.keys.filter { it !in wanted }.forEach { tiles.remove(it) }
            wanted.filter { it !in tiles }.forEach { tile ->
                launch { MapTiles.load(context, tile)?.let { tiles[tile] = it.asImageBitmap() } }
            }
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = tr("Peta lokasi terakhir") }
                .pointerInput(place) {
                    detectTransformGestures { focus, pan, change, _ ->
                        val before = base * 2.0.pow(level.toDouble())
                        val next = (level + kotlin.math.log2(change)).coerceIn(Mercator.MIN_LEVEL, Mercator.MAX_LEVEL)
                        val after = base * 2.0.pow(next.toDouble())
                        val x = focus.x - size.width / 2.0
                        val y = focus.y - size.height / 2.0
                        center = MapPoint(
                            (center.x + x / before - (x + pan.x) / after).coerceIn(0.0, 1.0),
                            (center.y + y / before - (y + pan.y) / after).coerceIn(0.0, 1.0),
                        )
                        level = next
                    }
                },
        ) {
            val world = base * 2.0.pow(level.toDouble())
            fun spot(point: MapPoint) = Offset(
                ((point.x - center.x) * world + size.width / 2).toFloat(),
                ((point.y - center.y) * world + size.height / 2).toFloat(),
            )
            wanted.forEach { tile ->
                val image = tiles[tile] ?: return@forEach
                val left = floor((tile.x * side) - center.x * world + size.width / 2).toInt()
                val top = floor((tile.y * side) - center.y * world + size.height / 2).toInt()
                val length = side.toInt() + 2
                drawImage(image, dstOffset = IntOffset(left, top), dstSize = IntSize(length, length), colorFilter = filter)
            }
            val pin = spot(target)
            val reach = (Mercator.metersToWorld(place.accuracy.toDouble(), place.latitude) * world).toFloat()
            if (reach in 12f..4_000f) {
                drawCircle(palette.accent.copy(alpha = 0.16f), reach, pin)
                drawCircle(palette.accent.copy(alpha = 0.6f), reach, pin, style = Stroke(1.5.dp.toPx()))
            }
            drawCircle(Color.White, 10.dp.toPx(), pin)
            drawCircle(palette.accent, 7.dp.toPx(), pin)
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MapButton(R.drawable.ic_add, "Perbesar") { level = (level + 1).coerceAtMost(Mercator.MAX_LEVEL) }
            MapButton(R.drawable.ic_minus, "Perkecil") { level = (level - 1).coerceAtLeast(Mercator.MIN_LEVEL) }
            MapButton(R.drawable.ic_target, "Kembali ke titik") {
                center = target
                level = START_LEVEL
            }
        }
        Text(
            "© OpenStreetMap",
            color = palette.text,
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(CircleShape)
                .background(palette.bar.copy(alpha = 0.85f))
                .clickable { openWeb(context, "https://www.openstreetmap.org/copyright") }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun MapButton(icon: Int, name: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .size(44.dp)
            .pressable(onClick)
            .clip(CircleShape)
            .background(palette.bar.copy(alpha = 0.92f))
            .border(1.dp, palette.line, CircleShape)
            .semantics { contentDescription = tr(name) },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), null, Modifier.size(20.dp), palette.text) }
}

private fun nightMatrix(): ColorMatrix {
    val red = -0.24f
    val green = -0.55f
    val blue = -0.11f
    val row = floatArrayOf(red, green, blue, 0f, 245f)
    return ColorMatrix(row + row + row + floatArrayOf(0f, 0f, 0f, 1f, 0f))
}

fun openMap(context: Context, place: Place) {
    val point = "${place.latitude},${place.longitude}"
    val map = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$point?q=$point(${Uri.encode(place.name)})"))
    runCatching { context.startActivity(map) }.onFailure {
        Toast.makeText(context, tr("Tidak ada aplikasi peta"), Toast.LENGTH_SHORT).show()
    }
}
