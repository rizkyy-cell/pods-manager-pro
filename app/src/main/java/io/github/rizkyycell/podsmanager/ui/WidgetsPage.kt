package io.github.rizkyycell.podsmanager.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.data.WidgetLook
import io.github.rizkyycell.podsmanager.data.WidgetSize
import io.github.rizkyycell.podsmanager.data.WidgetStore
import io.github.rizkyycell.podsmanager.data.WidgetStyle
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import io.github.rizkyycell.podsmanager.system.PlacedWidget
import io.github.rizkyycell.podsmanager.system.WidgetPainter
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Draft(val size: WidgetSize, val look: WidgetLook, val id: Int?)

private val gallery = listOf(
    Triple("Cincin", WidgetSize.SMALL, WidgetLook(WidgetStyle.RINGS, phone = true, percent = false)),
    Triple("Cincin panjang", WidgetSize.WIDE, WidgetLook(WidgetStyle.RINGS, phone = true)),
    Triple("Gambar", WidgetSize.WIDE, WidgetLook(WidgetStyle.PICTURE)),
    Triple("Bar", WidgetSize.SMALL, WidgetLook(WidgetStyle.BARS)),
    Triple("Daftar", WidgetSize.SMALL, WidgetLook(WidgetStyle.LIST)),
    Triple("Musik", WidgetSize.WIDE, WidgetLook(WidgetStyle.MUSIC)),
    Triple("Vinyl", WidgetSize.SMALL, WidgetLook(WidgetStyle.VINYL)),
    Triple("Strip", WidgetSize.STRIP, WidgetLook(WidgetStyle.STRIP)),
    Triple("Minimal", WidgetSize.TINY, WidgetLook(WidgetStyle.MINIMAL)),
)

@Composable
fun WidgetsPage() {
    val context = LocalContext.current
    var draft by remember { mutableStateOf<Draft?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val placed = remember(refresh) { BatteryWidget.placed(context) }
    val current = draft
    BackHandler(current != null) { draft = null }
    if (current != null) {
        WidgetEditor(current.size, current.look, if (current.id == null) "Pasang di layar utama" else "Simpan", current.id == null) { size, look ->
            if (current.id != null) {
                WidgetStore.save(current.id, look)
                BatteryWidget.refresh(context)
            } else {
                WidgetStore.prepare(size, look)
                if (!BatteryWidget.pin(context, size)) {
                    Toast.makeText(context, tr("Tekan lama layar utama, lalu pilih Widget"), Toast.LENGTH_LONG).show()
                }
            }
            draft = null
            refresh++
        }
        return
    }
    if (placed.isNotEmpty()) {
        Section("Widget Saya", R.drawable.ic_spark) {
            Cards(placed.map { placedCard(it) }) { draft = it }
        }
    }
    Section("Pilih gaya", R.drawable.ic_widget) {
        Cards(gallery.map { (name, size, look) -> name to Draft(size, look, null) }) { draft = it }
    }
    Note("Ketuk salah satu untuk mengubah warna, gambar, dan transparansinya.")
}

private fun placedCard(widget: PlacedWidget): Pair<String, Draft> {
    val look = WidgetStore.look(widget.id, widget.size)
    return look.style.label to Draft(widget.size, look, widget.id)
}

@Composable
private fun Cards(items: List<Pair<String, Draft>>, onPick: (Draft) -> Unit) {
    val palette = LocalPalette.current
    val rows = ArrayList<List<Pair<String, Draft>>>()
    var waiting: Pair<String, Draft>? = null
    items.forEach { item ->
        val half = item.second.size.width < 200
        val first = waiting
        when {
            !half -> rows.add(listOf(item))
            first == null -> waiting = item
            else -> {
                rows.add(listOf(first, item))
                waiting = null
            }
        }
    }
    waiting?.let { rows.add(listOf(it)) }
    rows.forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { (name, item) ->
                Column(Modifier.weight(1f).pressable { onPick(item) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    WidgetPreview(item.size, item.look, Modifier.fillMaxWidth())
                    Text(tr(name) + " · ${item.size.label}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (row.size == 1 && row.first().second.size.width < 200) Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun WidgetPreview(size: WidgetSize, look: WidgetLook, modifier: Modifier) {
    val context = LocalContext.current
    val dark = LocalPalette.current.dark
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val now by MediaHub.now.collectAsStateWithLifecycle()
    val shown = if (state.hasPods || state.wired) state.copy(rssi = null, updatedAt = null) else popupSample
    val fixed = if (look.theme == ThemeMode.SYSTEM) look.copy(theme = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) else look
    val image = remember(size, fixed, shown, now) {
        WidgetPainter(context, fixed, shown, now).paint(size.width, size.height, 2.6f).asImageBitmap()
    }
    Image(image, tr("Pratinjau"), modifier.aspectRatio(size.width.toFloat() / size.height))
}

@Composable
fun WidgetEditor(initialSize: WidgetSize, initial: WidgetLook, action: String, resizable: Boolean, onSave: (WidgetSize, WidgetLook) -> Unit) {
    var size by remember { mutableStateOf(initialSize) }
    var cropping by remember { mutableStateOf<Bitmap?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var look by remember { mutableStateOf(initial) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val image = withContext(Dispatchers.IO) { MediaFiles.photo(context, uri) }
                if (image != null) cropping = image
                else Toast.makeText(context, tr("Foto tidak bisa dipakai"), Toast.LENGTH_SHORT).show()
            }
        }
    }
    cropping?.let { image ->
        CropDialog(image, size.width.toFloat() / size.height, { cropping = null }) { result ->
            cropping = null
            scope.launch {
                val name = "widget_${System.currentTimeMillis()}"
                withContext(Dispatchers.IO) { MediaFiles.store(context, result, File(context.filesDir, name)) }
                look = look.copy(photo = name, colored = false)
            }
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        WidgetPreview(size, look, Modifier.widthIn(max = if (size.width < 200) 190.dp else 340.dp))
    }
    Group("Isi", R.drawable.ic_widget) {
        if (resizable) {
            Choice("Ukuran", WidgetSize.entries.map { it to it.label }, size) { size = it }
        } else {
            Note("Untuk mengubah ukuran, tekan lama widget di layar utama lalu tarik tepinya.")
        }
        Chips("Gaya", WidgetStyle.entries.map { it to it.label }, look.style) { look = look.copy(style = it) }
        if (!look.style.music) {
            if (look.style != WidgetStyle.MINIMAL) {
                SwitchRow("Gambar TWS", "Kalau mati, memakai huruf", look.picture) { look = look.copy(picture = it) }
                SwitchRow("Baterai HP", "Tampilkan juga baterai HP ini", look.phone) { look = look.copy(phone = it) }
            }
            if (look.style != WidgetStyle.MINIMAL) {
                SwitchRow("Kiri", null, look.left) { look = look.copy(left = it) }
                SwitchRow("Kanan", null, look.right) { look = look.copy(right = it) }
            }
            SwitchRow("Case", null, look.case) { look = look.copy(case = it) }
            SwitchRow("Tampilkan persen", null, look.percent) { look = look.copy(percent = it) }
        } else {
            NotificationAccessRow("Untuk membaca judul lagu")
        }
    }
    Group("Latar", R.drawable.ic_theme) {
        val kind = when {
            look.photo != null -> 2
            look.colored -> 1
            else -> 0
        }
        Choice("Jenis", listOf(0 to "Bawaan", 1 to "Warna", 2 to "Foto"), kind) { value ->
            when (value) {
                0 -> look = look.copy(colored = false, photo = null)
                1 -> look = look.copy(colored = true, photo = null)
                else -> picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        if (kind == 0) {
            Choice("Tema", ThemeMode.entries.map { it to it.label }, look.theme) { look = look.copy(theme = it) }
        }
        if (kind == 1) {
            Swatches("Warna awal", popupColors, look.start) { look = look.copy(start = it) }
            Swatches("Warna akhir", popupColors, look.end) { look = look.copy(end = it) }
        }
        SliderRow("Kepekatan latar", look.opacity, 0..100, 5, { if (it == 0) "Transparan" else "$it%" }) {
            look = look.copy(opacity = it)
        }
    }
    Group("Warna dan bentuk", R.drawable.ic_edit) {
        TintChoice("Warna teks", look.ink, 0xFFF2F2F5.toInt()) { look = look.copy(ink = it) }
        TintChoice("Warna baterai", look.bar, 0xFF8FCBA6.toInt()) { look = look.copy(bar = it) }
        SliderRow("Sudut", look.corner, 0..40, 4, { if (it == 0) "Tajam" else "$it" }) { look = look.copy(corner = it) }
    }
    Pill(action, modifier = Modifier.fillMaxWidth()) { onSave(size, look) }
}

@Composable
private fun TintChoice(title: String, value: Int, start: Int, onChange: (Int) -> Unit) {
    Choice(title, listOf(false to "Otomatis", true to "Pilih sendiri"), value != 0) { onChange(if (it) start else 0) }
    if (value != 0) Swatches("Warna", widgetColors, value, onChange)
}

private val widgetColors = listOf(
    0xFFF2F2F5.toInt() to "Putih",
    0xFF111113.toInt() to "Hitam",
    0xFF8FCBA6.toInt() to "Hijau",
    0xFF9DB8E0.toInt() to "Biru",
    0xFFD9C49A.toInt() to "Emas",
    0xFFE0A9B4.toInt() to "Merah",
)
