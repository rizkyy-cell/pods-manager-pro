package io.github.rizkyycell.podsmanager.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.core.ImagePlace
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.ArtColor
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PopupBackground
import io.github.rizkyycell.podsmanager.data.PopupShape
import io.github.rizkyycell.podsmanager.data.PopupTheme
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.data.ThemeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ThemesPage() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    val custom = remember(settings.savedThemes) { ThemeStore.custom(settings) }
    val active = custom.firstOrNull { it.id == settings.popupTheme }
    Levels(editing, { it }) { open -> if (open) {
        EditorHeader("Atur popup sendiri") { editing = false }
        PopupSample(settings)
        ThemeEditor(settings)
        Group("Simpan", R.drawable.ic_check) {
            if (active != null) {
                ActionRow(tr("Perbarui {0}", active.name), "Timpa tema yang sedang dipakai", "Perbarui") {
                    ThemeStore.save(context, active.name, active.id)
                    editing = false
                }
            }
            ActionRow("Simpan sebagai tema baru", "Muncul di Temaku", "Simpan") { naming = true }
        }
        Pill("Selesai", modifier = Modifier.fillMaxWidth()) { editing = false }
    } else {
        PopupSample(settings)
        Group(null) {
            LinkRow("Atur sendiri", "Latar, gambar, stiker, dan animasi", R.drawable.ic_edit) { editing = true }
        }
        Section("Tema bawaan", R.drawable.ic_theme) { ThemeGrid(ThemeStore.builtIn, settings) }
        Section("Temaku", R.drawable.ic_spark) {
            ThemeGrid(custom, settings, onAdd = { editing = true })
            if (active != null) {
                Group(null) {
                    ActionRow(active.name, "Tema buatan yang sedang dipakai", "Hapus", icon = R.drawable.ic_trash) {
                        ThemeStore.remove(context, active.id)
                    }
                }
            }
        }
    } }
    if (naming) {
        InputDialog("Nama tema", "Nama", tr("Temaku") + " ${custom.size + 1}", "Simpan", { naming = false }) { name ->
            ThemeStore.save(context, name, null)
            naming = false
            editing = false
        }
    }
}

@Composable
private fun ThemeGrid(themes: List<PopupTheme>, settings: Settings, onAdd: (() -> Unit)? = null) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val cells: List<PopupTheme?> = if (onAdd == null) themes else themes + null
    cells.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEach { theme ->
                if (theme != null) {
                    ThemeCell(theme, theme.id == settings.popupTheme, Modifier.weight(1f)) { ThemeStore.apply(context, theme) }
                } else {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(132.dp)
                            .pressable { onAdd?.invoke() }
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, palette.divider, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(R.drawable.ic_add), tr("Buat tema"), Modifier.size(30.dp), palette.text) }
                }
            }
            if (pair.size == 1) Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ThemeCell(theme: PopupTheme, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    val fill = if (theme.background == PopupBackground.COLOR) {
        Brush.linearGradient(listOf(Color(theme.start), Color(theme.end)))
    } else {
        Brush.linearGradient(listOf(palette.bar, palette.bar))
    }
    val photo by produceState<ImageBitmap?>(null, theme) {
        value = if (!theme.custom || theme.background != PopupBackground.IMAGE) null else withContext(Dispatchers.IO) {
            MediaFiles.bitmap(MediaFiles.themeFile(context, theme.id, MediaSlot.IMAGE), 400)?.asImageBitmap()
        }
    }
    Column(modifier.pressable(onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(shape)
                .background(fill)
                .border(if (active) 2.dp else 1.dp, if (active) palette.text else palette.divider, shape),
            contentAlignment = Alignment.Center,
        ) {
            photo?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val size = Modifier.size(38.dp, 50.dp)
                if (theme.spin) SpinningBud(theme.art, size) else ArtImage(ArtKind.BUD, theme.art, size)
                if (theme.spin) SpinningBud(theme.art, size, true) else ArtImage(ArtKind.BUD, theme.art, size, true)
                ArtImage(ArtKind.CASE, theme.art, Modifier.size(58.dp, 46.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                tr(theme.name),
                color = palette.text,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (active) Text(tr("Dipakai"), color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ThemeEditor(settings: Settings) {
    val context = LocalContext.current
    val bump = { change: (Settings) -> Settings -> Prefs.update { change(it).copy(mediaVersion = it.mediaVersion + 1) } }
    val slot = if (settings.popupBackground == PopupBackground.VIDEO) MediaSlot.VIDEO else MediaSlot.IMAGE
    var placing by remember { mutableStateOf(false) }
    val background = rememberMediaPicker(slot) {
        bump { it.copy(popupPlace = "") }
        placing = true
    }
    if (placing) PlaceBackground(settings, slot) { placing = false }
    Group("Latar", R.drawable.ic_image) {
        Choice("Jenis", PopupBackground.entries.map { it to it.label }, settings.popupBackground) { value ->
            Prefs.update { it.copy(popupBackground = value) }
        }
        when (settings.popupBackground) {
            PopupBackground.GLASS -> Note("Kaca blur yang mengikuti tema aplikasi.")
            PopupBackground.COLOR -> {
                Swatches("Warna awal", popupColors, settings.popupColorStart) { value ->
                    Prefs.update { it.copy(popupColorStart = value) }
                }
                Swatches("Warna akhir", popupColors, settings.popupColorEnd) { value ->
                    Prefs.update { it.copy(popupColorEnd = value) }
                }
            }
            PopupBackground.IMAGE, PopupBackground.VIDEO -> {
                val image = settings.popupBackground == PopupBackground.IMAGE
                val ready = remember(slot, settings.mediaVersion) { MediaFiles.exists(context, slot) }
                ActionRow(
                    if (image) "Foto atau GIF" else "Video",
                    if (ready) "Sudah dipilih" else "Belum dipilih, maksimal 60 MB",
                    if (ready) "Ganti" else "Pilih",
                ) { background(!image) }
                if (ready) {
                    ActionRow("Atur posisi gambar", "Geser, perbesar, dan pilih cara tampil", "Atur") { placing = true }
                    ShapeChoice(settings.popupShape) { value -> Prefs.update { it.copy(popupShape = value) } }
                }
                SliderRow("Gelapkan latar", settings.popupDim, 0..90, 10, { "$it%" }) { value ->
                    Prefs.update { it.copy(popupDim = value) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SliderRow("Blur latar", settings.popupBlur, 0..24, 4, { if (it == 0) "Mati" else "$it" }) { value ->
                        Prefs.update { it.copy(popupBlur = value) }
                    }
                }
            }
        }
    }
    Group("Gambar TWS", R.drawable.ic_buds) {
        Choice("Warna", ArtColor.entries.map { it to it.label }, settings.art) { value -> Prefs.update { it.copy(art = value) } }
        Choice("Jenis", listOf(false to "Statis", true to "Dinamis"), settings.popupSpin) { value ->
            Prefs.update { it.copy(popupSpin = value) }
        }
        if (!settings.popupSpin) {
            SwitchRow("Case terbuka", "Tutup membuka, lalu earbud naik", settings.popupIntro) { value ->
                Prefs.update { it.copy(popupIntro = value) }
            }
        }
        PhotoRow(settings, bump)
    }
    Group("Gambar sendiri", R.drawable.ic_spark) {
        StickerRows(settings, bump)
    }
    val intro = rememberMediaPicker(MediaSlot.INTRO) { bump { it.copy(introVideo = true) } }
    Group("Animasi pembuka", R.drawable.ic_play) {
        ActionRow("Video MP4", "Diputar sekali sebelum baterai muncul", if (settings.introVideo) "Hapus" else "Pilih") {
            if (settings.introVideo) {
                MediaFiles.remove(context, MediaSlot.INTRO)
                bump { it.copy(introVideo = false) }
            } else {
                intro(true)
            }
        }
    }
}

@Composable
private fun ShapeChoice(shape: PopupShape, onChange: (PopupShape) -> Unit) =
    Choice("Bentuk", PopupShape.entries.map { it to it.label }, shape, onChange)

@Composable
private fun PlaceBackground(settings: Settings, slot: MediaSlot, onClose: () -> Unit) {
    val context = LocalContext.current
    var shape by remember { mutableStateOf(settings.popupShape) }
    val image by produceState<Bitmap?>(null, slot, settings.mediaVersion) {
        value = withContext(Dispatchers.IO) { MediaFiles.still(context, slot) }
        if (value == null) onClose()
    }
    val picture = image ?: return
    val ratio = if (shape.height > 0f) 1f / shape.height else 1.35f
    PlaceDialog(picture, ratio, ImagePlace.decode(settings.popupPlace), { ShapeChoice(shape) { shape = it } }, onClose) { place ->
        Prefs.update { it.copy(popupPlace = place.encode(), popupShape = shape) }
        onClose()
    }
}

@Composable
private fun PhotoRow(settings: Settings, bump: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val picker = rememberMediaPicker(MediaSlot.PODS, 1f) { bump { it.copy(podsPhoto = true) } }
    ActionRow("Foto TWS asli", "Satu foto menggantikan semua gambar", if (settings.podsPhoto) "Hapus" else "Pilih") {
        if (settings.podsPhoto) {
            MediaFiles.remove(context, MediaSlot.PODS)
            bump { it.copy(podsPhoto = false) }
        } else {
            picker(false)
        }
    }
}

@Composable
fun StickerRows(settings: Settings, bump: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val left = MediaSlot.STICKER_LEFT
    val right = MediaSlot.STICKER_RIGHT
    StickerRow("Earbud kiri", left, settings, bump)
    StickerRow("Earbud kanan", right, settings, bump)
    val hasLeft = left.name in settings.stickers
    Reveal(hasLeft != right.name in settings.stickers) {
        ActionRow("Buat sisi satunya", "Cermin dari gambar yang sudah ada", "Buat") {
            val from = if (hasLeft) left else right
            val to = if (hasLeft) right else left
            scope.launch {
                val made = withContext(Dispatchers.IO) { MediaFiles.mirror(context, from, to) }
                if (made) bump { it.copy(stickers = it.stickers + to.name) }
            }
        }
    }
    StickerRow("Case", MediaSlot.STICKER_CASE, settings, bump)
    Note("Latar foto dihapus dan dipotong otomatis. Dipakai di Beranda dan popup.")
}

@Composable
private fun StickerRow(title: String, slot: MediaSlot, settings: Settings, bump: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val used = slot.name in settings.stickers
    val picker = rememberMediaPicker(slot, if (slot == MediaSlot.STICKER_CASE) 1.25f else 0.79f, true) { bump { it.copy(stickers = it.stickers + slot.name) } }
    ActionRow(title, if (used) "Gambar sendiri" else "Gambar bawaan", if (used) "Hapus" else "Pilih") {
        if (used) {
            MediaFiles.remove(context, slot)
            bump { it.copy(stickers = it.stickers - slot.name) }
        } else {
            picker(false)
        }
    }
}
