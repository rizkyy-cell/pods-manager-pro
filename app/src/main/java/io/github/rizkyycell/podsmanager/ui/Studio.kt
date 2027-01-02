package io.github.rizkyycell.podsmanager.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Cutter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Sheet(val picture: Bitmap, val source: Bitmap)

private const val STEPS = 5

@Composable
fun Studio(photo: Bitmap, ratio: Float, onClose: () -> Unit, onDone: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val first = remember(photo) { Sheet(photo.copy(Bitmap.Config.ARGB_8888, true), photo) }
    var sheet by remember(photo) { mutableStateOf(first) }
    var past by remember(photo) { mutableStateOf(emptyList<Sheet>()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf(false) }
    var brush by remember { mutableFloatStateOf(0.06f) }
    var light by remember { mutableFloatStateOf(0f) }
    var drawn by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var touch by remember { mutableStateOf<Offset?>(null) }
    var cropping by remember { mutableStateOf(false) }

    fun keep() {
        past = (past + Sheet(sheet.picture.copy(Bitmap.Config.ARGB_8888, true), sheet.source)).takeLast(STEPS)
    }

    fun show(next: Sheet) {
        sheet = next
        zoom = 1f
        shift = Offset.Zero
    }

    fun change(work: (Bitmap) -> Bitmap) {
        keep()
        show(Sheet(work(sheet.picture), work(sheet.source)))
    }

    fun run(label: String, work: suspend () -> Sheet?) {
        if (busy != null) return
        busy = label
        scope.launch {
            val next = withContext(Dispatchers.Default) { work() }
            busy = null
            if (next == null) {
                Toast.makeText(context, tr("Objek tidak ditemukan. Rapikan dengan kuas."), Toast.LENGTH_LONG).show()
            } else {
                keep()
                show(next)
            }
        }
    }

    fun fitted(next: Sheet): Sheet = Cutter.fit(listOf(next.picture, next.source), ratio)?.let { Sheet(it[0], it[1]) } ?: next

    fun cut() = run("Menghapus latar") {
        val base = sheet.source
        val smart = withContext(Dispatchers.IO) { Cutter.subject(context, base) }
        if (smart == null) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, tr("Memakai cara sederhana. Kalau kurang rapi, tekan Hapus latar lagi nanti."), Toast.LENGTH_LONG).show()
            }
        }
        val clean = smart ?: Cutter.plain(base)
        Cutter.fit(listOf(clean, base), ratio)?.let { Sheet(it[0], it[1]) }
    }
    LaunchedEffect(photo) {
        if (withContext(Dispatchers.Default) { Cutter.clear(photo) }) run("Merapikan") { fitted(sheet) } else cut()
    }
    if (cropping) {
        val picture = sheet.picture
        val area = remember(picture) { intArrayOf(0, 0, picture.width, picture.height) }
        CropDialog(picture, picture.width.toFloat() / picture.height, { cropping = false }, { found -> area[0] = found.left; area[1] = found.top; area[2] = found.width; area[3] = found.height }) {
            cropping = false
            change { Bitmap.createBitmap(it, area[0], area[1], area[2], area[3]).copy(Bitmap.Config.ARGB_8888, true) }
        }
    }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Column(
            Modifier.fillMaxSize().background(palette.background).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Rapikan gambar"), color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (past.isNotEmpty() && busy == null) {
                    Pill("Batalkan", modifier = Modifier.padding(end = 10.dp)) {
                        show(past.last())
                        past = past.dropLast(1)
                    }
                }
                CloseButton(onClose)
            }
            val shape = RoundedCornerShape(22.dp)
            Box(Modifier.fillMaxWidth().weight(1f).clip(shape).border(1.dp, palette.line, shape), contentAlignment = Alignment.Center) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(sheet) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                if (busy != null) return@awaitEachGesture
                                val area = Size(size.width.toFloat(), size.height.toFloat())
                                var last = down.position
                                var painting = false
                                var moving = false
                                touch = last
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size > 1 && !painting) {
                                        moving = true
                                        touch = null
                                        val grow = event.calculateZoom()
                                        val next = (zoom * grow).coerceIn(1f, 8f)
                                        val middle = event.calculateCentroid() - Offset(area.width / 2, area.height / 2)
                                        shift = (shift - middle) * (next / zoom) + middle + event.calculatePan()
                                        zoom = next
                                        if (next == 1f) shift = Offset.Zero
                                    } else if (!moving) {
                                        val now = pressed.firstOrNull()?.position ?: last
                                        if (!painting && (pressed.isEmpty() || (now - last).getDistance() > viewConfiguration.touchSlop / 2)) {
                                            painting = true
                                            keep()
                                        }
                                        if (painting) {
                                            stroke(sheet, area, zoom, shift, last, now, brush, restoring)
                                            last = now
                                            touch = now
                                            drawn++
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                    if (pressed.isEmpty()) break
                                }
                                touch = null
                            }
                        },
                ) {
                    checks(palette)
                    drawn
                    val place = Place(sheet.picture, size, zoom, shift)
                    val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { colorFilter = glow(light) }
                    drawIntoCanvas { it.nativeCanvas.drawBitmap(sheet.picture, place.matrix(), paint) }
                    touch?.let { drawCircle(palette.text, brush * minOf(size.width, size.height) / 2, it, style = Stroke(2.dp.toPx())) }
                }
                busy?.let {
                    Column(
                        Modifier.fillMaxSize().background(palette.background.copy(alpha = 0.7f)),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(Modifier.size(30.dp), palette.text, 3.dp)
                        Text(tr(it), color = palette.text, fontSize = 15.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tool("Hapus latar", R.drawable.ic_spark, Modifier.weight(1f)) { cut() }
                Tool("Crop otomatis", R.drawable.ic_target, Modifier.weight(1f)) { run("Merapikan") { fitted(sheet) } }
                Tool("Potong", R.drawable.ic_cut, Modifier.weight(1f)) { cropping = true }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tool("Putar", R.drawable.ic_turn, Modifier.weight(1f)) { change { turned(it, Matrix().apply { postRotate(90f) }) } }
                Tool("Cermin", R.drawable.ic_mirror, Modifier.weight(1f)) { change { turned(it, Matrix().apply { postScale(-1f, 1f) }) } }
                Tool("Gambar asli", R.drawable.ic_image, Modifier.weight(1f)) {
                    keep()
                    light = 0f
                    show(Sheet(photo.copy(Bitmap.Config.ARGB_8888, true), photo))
                }
            }
            Choice("Kuas", listOf(false to "Hapus", true to "Pulihkan"), restoring) { restoring = it }
            Labeled("Ukuran kuas", brush, 0.02f..0.25f) { brush = it }
            Labeled("Kecerahan", light, -0.5f..0.5f) { light = it }
            Text(
                tr("Satu jari untuk kuas, dua jari untuk memperbesar"),
                color = palette.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Pill("Pakai", busy == null, Modifier.fillMaxWidth()) {
                val result = Bitmap.createBitmap(sheet.picture.width, sheet.picture.height, Bitmap.Config.ARGB_8888)
                Canvas(result).drawBitmap(sheet.picture, 0f, 0f, Paint().apply { colorFilter = glow(light) })
                onDone(result)
            }
        }
    }
}

@Composable
private fun Labeled(name: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr(name), color = LocalPalette.current.text, fontSize = 14.sp, modifier = Modifier.width(104.dp))
        Box(Modifier.weight(1f)) { PlainSlider(name, value, range, onChange) }
    }
}

@Composable
private fun Tool(name: String, @DrawableRes icon: Int, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .pressable(onClick)
            .clip(shape)
            .background(palette.glass)
            .border(1.dp, palette.line, shape)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), palette.text)
        Text(tr(name), color = palette.text, fontSize = 11.sp, maxLines = 1)
    }
}

private class Place(private val image: Bitmap, area: Size, zoom: Float, shift: Offset) {
    val scale = minOf(area.width / image.width, area.height / image.height) * 0.94f * zoom
    private val left = area.width / 2 + shift.x - image.width * scale / 2
    private val top = area.height / 2 + shift.y - image.height * scale / 2

    fun matrix() = Matrix().apply {
        postScale(scale, scale)
        postTranslate(left, top)
    }

    fun inside(point: Offset) = Offset((point.x - left) / scale, (point.y - top) / scale)
}

private fun stroke(sheet: Sheet, area: Size, zoom: Float, shift: Offset, from: Offset, to: Offset, brush: Float, restoring: Boolean) {
    val place = Place(sheet.picture, area, zoom, shift)
    val wide = (brush * minOf(area.width, area.height) / place.scale).coerceAtLeast(1f)
    val start = place.inside(from)
    val end = place.inside(to)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = wide
        maskFilter = BlurMaskFilter((wide * 0.08f).coerceAtLeast(0.6f), BlurMaskFilter.Blur.NORMAL)
        if (restoring) {
            shader = BitmapShader(sheet.source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        } else {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
    }
    Canvas(sheet.picture).drawLine(start.x, start.y, end.x + 0.01f, end.y, paint)
}

private fun turned(image: Bitmap, matrix: Matrix): Bitmap =
    Bitmap.createBitmap(image, 0, 0, image.width, image.height, matrix, true).copy(Bitmap.Config.ARGB_8888, true)

private fun glow(value: Float): ColorMatrixColorFilter? {
    if (value == 0f) return null
    val gain = 1f + value
    return ColorMatrixColorFilter(ColorMatrix().apply { setScale(gain, gain, gain, 1f) })
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.checks(palette: Palette) {
    val side = 12.dp.toPx()
    val tone = if (palette.dark) Color(0x14FFFFFF) else Color(0x14000000)
    var y = 0
    while (y * side < size.height) {
        var x = y % 2
        while (x * side < size.width) {
            drawRect(tone, Offset(x * side, y * side), Size(side, side))
            x += 2
        }
        y++
    }
}
