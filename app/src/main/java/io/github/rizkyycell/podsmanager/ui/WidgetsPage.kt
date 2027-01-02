package io.github.rizkyycell.podsmanager.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.ImagePlace
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.data.WidgetLook
import io.github.rizkyycell.podsmanager.data.WidgetSize
import io.github.rizkyycell.podsmanager.data.WidgetStore
import io.github.rizkyycell.podsmanager.data.WidgetStyle
import io.github.rizkyycell.podsmanager.data.WidgetTheme
import io.github.rizkyycell.podsmanager.data.WidgetThemes
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import io.github.rizkyycell.podsmanager.system.PlacedWidget
import io.github.rizkyycell.podsmanager.system.WidgetPainter
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Draft(val size: WidgetSize, val look: WidgetLook, val id: Int?, val saved: String? = null)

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
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val placed = remember(refresh) { BatteryWidget.placed(context) }
    val saved = remember(refresh) { WidgetStore.saved() }
    val close: () -> Unit = {
        draft = null
        refresh++
    }
    val done: (String) -> Unit = { text -> Toast.makeText(context, tr(text), Toast.LENGTH_LONG).show() }
    Levels(draft, { it != null }) { current ->
        if (current != null) {
            EditorHeader(if (current.id == null) "Atur gaya widget" else "Ubah widget", close)
            WidgetEditor(
                current.size,
                current.look,
                if (current.id == null) "Pasang di layar utama" else "Simpan",
                current.id == null,
                onKeep = { size, look ->
                    if (current.saved != null) WidgetStore.keep(size, look, current.saved) else WidgetStore.keep(size, look)
                    done("Tersimpan di Gaya tersimpan")
                    close()
                },
                onDrop = current.saved?.let { id ->
                    {
                        WidgetStore.drop(context, id)
                        close()
                    }
                },
            ) { size, look ->
                if (current.id != null) {
                    WidgetStore.save(current.id, look)
                    WidgetStore.sweep(context)
                    BatteryWidget.refresh(context)
                } else {
                    WidgetStore.prepare(size, look)
                    if (!BatteryWidget.pin(context, size)) done("Tekan lama layar utama, lalu pilih Widget")
                }
                close()
            }
        } else {
            if (placed.isNotEmpty()) {
                Section("Widget terpasang", R.drawable.ic_check) { Cards(placed.map { placedCard(it) }) { draft = it } }
            }
            if (saved.isNotEmpty()) {
                Section("Gaya tersimpan", R.drawable.ic_spark) {
                    Cards(saved.map { it.look.style.label to Draft(it.size, it.look, null, it.id) }) { draft = it }
                }
            }
            Section("Pilih gaya", R.drawable.ic_widget) {
                Cards(gallery.map { (name, size, look) -> name to Draft(size, look, null) }, Spot.WIDGET) { draft = it }
            }
            Note("Ketuk satu gaya untuk mengatur foto, posisi gambar, warna, dan transparansinya.")
        }
    }
}

private fun placedCard(widget: PlacedWidget): Pair<String, Draft> {
    val look = WidgetStore.look(widget.id, widget.size)
    return look.style.label to Draft(widget.size, look, widget.id)
}

@Composable
private fun Cards(items: List<Pair<String, Draft>>, spot: Spot? = null, onPick: (Draft) -> Unit) {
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
                val mark = if (spot != null && item === items.first().second) Modifier.spot(spot) else Modifier
                Column(mark.weight(1f).pressable { onPick(item) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    WidgetPreview(item.size, item.look, Modifier.fillMaxWidth())
                    Text(tr(name) + " · ${item.size.label}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (row.size == 1 && row.first().second.size.width < 200) Box(Modifier.weight(1f))
        }
    }
}

@Composable
fun WidgetPreview(size: WidgetSize, look: WidgetLook, modifier: Modifier) {
    val context = LocalContext.current
    val dark = LocalPalette.current.dark
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val now by MediaHub.now.collectAsStateWithLifecycle()
    val shown = if (state.hasPods || state.wired) state.copy(rssi = null, updatedAt = null) else popupSample
    val fixed = if (look.theme == ThemeMode.SYSTEM) look.copy(theme = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) else look
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val image = remember(size, fixed, shown, now, settings.art, settings.mediaVersion) {
        WidgetPainter(context, fixed, shown, now).paint(size.width, size.height, 2.6f).asImageBitmap()
    }
    Image(image, tr("Pratinjau"), modifier.aspectRatio(size.width.toFloat() / size.height))
}

@Composable
fun WidgetEditor(
    initialSize: WidgetSize,
    initial: WidgetLook,
    action: String,
    resizable: Boolean,
    onKeep: ((WidgetSize, WidgetLook) -> Unit)? = null,
    onDrop: (() -> Unit)? = null,
    onSave: (WidgetSize, WidgetLook) -> Unit,
) {
    var size by remember { mutableStateOf(initialSize) }
    var placing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var look by remember { mutableStateOf(initial) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = "widget_${System.currentTimeMillis()}"
                val ready = withContext(Dispatchers.IO) {
                    runCatching {
                        MediaFiles.store(context, MediaFiles.photo(context, uri)!!, File(context.filesDir, name))
                    }.isSuccess
                }
                if (ready) {
                    look = look.copy(photo = name, colored = false, album = false, place = "")
                    placing = true
                } else {
                    Toast.makeText(context, tr("Foto tidak bisa dipakai"), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val photo = look.photo
    if (placing && photo != null) {
        val image by produceState<Bitmap?>(null, photo) {
            value = withContext(Dispatchers.IO) { MediaFiles.bitmap(File(context.filesDir, photo), 1_200) }
            if (value == null) placing = false
        }
        image?.let { picture ->
            PlaceDialog(picture, size.width.toFloat() / size.height, ImagePlace.decode(look.place), onClose = { placing = false }) { place ->
                look = look.copy(place = place.encode())
                placing = false
            }
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        WidgetPreview(size, look, Modifier.widthIn(max = if (size.width < 200) 190.dp else 340.dp))
    }
    Group("Latar widget", R.drawable.ic_image) {
        ActionRow(
            "Gambar latar sendiri",
            if (look.photo != null) "Sedang dipakai" else "Ambil dari galeri",
            if (look.photo != null) "Ganti" else "Pilih",
            onClick = pick,
        )
        val kind = when {
            look.album -> 3
            look.photo != null -> 2
            look.colored -> 1
            else -> 0
        }
        Choice("Jenis", listOf(0 to "Bawaan", 1 to "Warna", 2 to "Gambar", 3 to "Album lagu"), kind) { value ->
            when (value) {
                0 -> look = look.copy(colored = false, photo = null, album = false)
                1 -> look = look.copy(colored = true, photo = null, album = false)
                3 -> look = look.copy(colored = false, photo = null, album = true)
                else -> pick()
            }
        }
        if (kind == 0) {
            Choice("Tema", ThemeMode.entries.map { it to it.label }, look.theme) { look = look.copy(theme = it) }
        }
        if (kind == 2) {
            ActionRow("Atur posisi gambar", "Geser, perbesar, dan pilih cara tampil", "Atur") { placing = true }
        }
        if (kind == 3) {
            NotificationAccessRow("Untuk mengambil sampul lagu")
            Note("Latar mengikuti sampul lagu yang diputar. Tanpa musik, latarnya hitam.")
        }
        if (kind == 1) {
            Swatches("Warna awal", popupColors, look.start) { look = look.copy(start = it) }
            Swatches("Warna akhir", popupColors, look.end) { look = look.copy(end = it) }
        }
        SliderRow("Kepekatan latar", look.opacity, 0..100, 5, { if (it == 0) "Transparan" else "$it%" }) {
            look = look.copy(opacity = it)
        }
    }
    Section("Tema siap pakai", R.drawable.ic_theme) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WidgetThemes.all.forEach { theme ->
                val active = WidgetThemes.matches(theme, look)
                ThemeChip(theme, active) { look = WidgetThemes.apply(theme, look) }
            }
        }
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
                if (look.picture) {
                    SwitchRow("Ganti gambar earbud dan case", "Bukan gambar latar", look.own) { look = look.copy(own = it) }
                    if (look.own) OwnPictures()
                }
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
    Group("Warna dan bentuk", R.drawable.ic_edit) {
        TintChoice("Warna teks", look.ink, 0xFFF2F2F5.toInt()) { look = look.copy(ink = it) }
        TintChoice("Warna baterai", look.bar, 0xFF8FCBA6.toInt()) { look = look.copy(bar = it) }
        SliderRow("Sudut", look.corner, 0..40, 4, { if (it == 0) "Tajam" else "$it" }) { look = look.copy(corner = it) }
    }
    Pill(action, modifier = Modifier.fillMaxWidth()) { onSave(size, look) }
    if (onKeep != null) {
        Group(null) {
            ActionRow("Simpan sebagai gaya", "Muncul di Gaya tersimpan", "Simpan", icon = R.drawable.ic_spark) { onKeep(size, look) }
            if (onDrop != null) ActionRow("Hapus gaya ini", null, "Hapus", icon = R.drawable.ic_trash, onClick = onDrop)
        }
    }
}

@Composable
private fun ThemeChip(theme: WidgetTheme, active: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.pressable(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(72.dp)
                .clip(shape)
                .background(palette.glass)
                .background(Brush.linearGradient(listOf(Color(theme.start), Color(theme.end))), alpha = theme.opacity / 100f)
                .border(if (active) 2.dp else 1.dp, if (active) palette.text else palette.divider, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "80%",
                color = Color(if (theme.ink != 0) theme.ink else 0xFFF2F2F5.toInt()),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(tr(theme.name), color = if (active) palette.text else palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun OwnPictures() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    listOf(
        "Earbud kiri" to MediaSlot.WIDGET_LEFT,
        "Earbud kanan" to MediaSlot.WIDGET_RIGHT,
        "Case" to MediaSlot.WIDGET_CASE,
    ).forEach { (title, slot) ->
        val used = remember(slot, settings.mediaVersion) { MediaFiles.exists(context, slot) }
        val bump = {
            Prefs.update { it.copy(mediaVersion = it.mediaVersion + 1) }
            BatteryWidget.refresh(context)
        }
        val picker = rememberMediaPicker(slot, if (slot == MediaSlot.WIDGET_CASE) 1.25f else 0.79f, true, bump)
        ActionRow(title, if (used) "Gambar sendiri" else "Gambar bawaan", if (used) "Hapus" else "Pilih") {
            if (used) {
                MediaFiles.remove(context, slot)
                bump()
            } else {
                picker(false)
            }
        }
    }
    Note("Dipakai semua widget yang menyalakan pilihan ini. Latar foto dihapus otomatis.")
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
