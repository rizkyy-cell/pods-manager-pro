package io.github.rizkyycell.podsmanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.Recent
import io.github.rizkyycell.podsmanager.core.Search
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.Prefs
import kotlinx.coroutines.delay

class Found(val title: String, val tab: Tab?, val page: Page?, val words: String = "", val deep: Boolean = false) {
    val id: String get() = "${tab?.name.orEmpty()}/${page?.name.orEmpty()}/$title"
    val whole: Boolean get() = title == page?.title || title == tab?.label

    fun path(): String = when {
        page != null && !whole -> tr(page.title)
        page != null -> tr("Halaman")
        whole -> tr("Halaman")
        else -> tr(tab?.label.orEmpty())
    }
}

private fun on(tab: Tab, vararg items: Pair<String, String>) = items.map { Found(it.first, tab, null, it.second) }

private fun on(page: Page, vararg items: Pair<String, String>) = items.map { Found(it.first, null, page, it.second) }

private fun inside(tab: Tab, vararg items: Pair<String, String>) = items.map { Found(it.first, tab, null, it.second, true) }

private val pageWords = mapOf(
    Page.THEMES to "theme tema latar foto video stiker background wallpaper",
    Page.WIDGETS to "widget layar utama home screen",
    Page.BUTTONS to "button touch sentuh ketuk remap kontrol",
    Page.CONNECT to "connect sambung otomatis",
    Page.EQUALIZER to "equalizer eq bass treble preset efek hd vokal",
    Page.SPATIAL to "spatial surround 3d 8d 16d keliling putar",
    Page.AMBIENT to "tidur hujan ambient noise sleep relax fokus",
    Page.ANNOUNCE to "baca voice speak tts",
    Page.LISTEN to "mic mikrofon live listen dengar",
    Page.HISTORY to "history grafik baterai battery",
    Page.DEVICES to "device bluetooth nama rename airpods model anc",
    Page.NEARBY to "scan nearby dekat sekitar",
    Page.LID to "case kalibrasi tutup lid",
    Page.NOTICE to "notification notifikasi panel",
    Page.ALERTS to "alert lemah penuh low battery",
    Page.PERMISSIONS to "izin permission akses",
    Page.KEEP to "recent apps autostart auto start background latar mati ditutup",
    Page.GUIDE to "help faq tanya bantuan",
    Page.LOG to "log bug error lapor feedback saran kirim email",
    Page.CHECK to "popup tidak muncul perbaiki fix",
    Page.BACKUP to "backup restore pulihkan cadangan",
    Page.TEST to "test speaker kiri kanan mic left right",
    Page.MAP to "map peta lokasi hilang location",
)

private val catalog: List<Found> = buildList {
    addAll(Tab.entries.map { Found(it.label, it, null, if (it == Tab.FIND) "find hilang lost sinyal" else "") })
    addAll(Page.entries.filter { it != Page.SEARCH }.map { Found(it.title, null, it, pageWords[it].orEmpty()) })
    addAll(
        on(
            Tab.POPUP,
            "Popup baterai" to "nyala mati popup on off",
            "Coba popup" to "test preview",
            "Gaya" to "style bentuk popup",
            "Posisi" to "letak atas bawah popup",
            "Posisi judul" to "title nama",
            "Ukuran teks" to "font huruf besar kecil",
            "Cara muncul" to "animasi animation",
            "Getar" to "vibrate",
            "Saat tersambung" to "connect popup",
            "Di layar terkunci" to "lock screen",
            "Lama tampil" to "durasi detik waktu popup",
        ),
    )
    addAll(
        inside(
            Tab.POPUP,
            "Saat layar miring" to "landscape game",
            "Jeda antar popup" to "delay cooldown",
            "Jarak TWS ke HP" to "range dekat jauh",
        ),
    )
    addAll(
        on(
            Tab.SOUND,
            "Mode Game" to "game latency delay ringan",
            "Mode Musik" to "music",
            "Pelankan lagi" to "volume kecil halus",
            "Batas volume" to "limit maksimal telinga",
            "Bass tetap terasa saat pelan" to "loudness bass",
            "Aksi otomatis" to "jeda dilepas pause telinga otomatis",
            "Lama mendengarkan (7 hari)" to "durasi statistik telinga",
            "Ingatkan volume tinggi" to "keras loud peringatan",
        ),
    )
    addAll(
        on(
            Tab.FIND,
            "Kekuatan sinyal" to "signal radar jarak",
            "Bunyikan TWS" to "ring cari hilang find",
            "Bunyikan HP" to "ring phone",
            "Simpan lokasi" to "gps lokasi location",
        ),
    )
    addAll(
        on(
            Tab.SETTINGS,
            "Pantau baterai" to "monitor",
            "Bahasa" to "language english indonesia",
            "Animasi pembuka" to "intro splash",
            "Efek kaca pada navigasi" to "liquid glass blur transparan nav",
            "Mode warna" to "gelap terang dark light tema",
            "Warna aksen" to "accent color",
            "Update otomatis" to "auto update versi",
            "Lihat tutorial" to "cara pakai panduan",
            "Lihat sambutan lagi" to "welcome",
            "Traktir kopi" to "donasi donate",
        ),
    )
    addAll(
        inside(
            Tab.SETTINGS,
            "Kecepatan pantau" to "scan hemat baterai cepat",
            "Sembunyikan dari aplikasi terbaru" to "recent apps hide",
            "File sementara" to "cache hapus",
        ),
    )
    addAll(on(Page.DEVICES, "Model dan gambar" to "airpods pro max minibest", "Gambar sendiri" to "foto galeri hapus latar background crop potong kuas png", "Nama dan sisi" to "ubah nama rename", "Tukar kiri dan kanan" to "swap terbalik", "Peredam bising (uji coba)" to "anc transparency noise"))
    addAll(on(Page.BUTTONS, "Ubah fungsi tombol" to "remap next play", "Tes tombol" to "test"))
    addAll(on(Page.CONNECT, "Musik saat tersambung" to "play otomatis", "Bisukan notifikasi" to "jangan ganggu dnd", "Bacakan baterai" to "voice"))
    addAll(on(Page.EQUALIZER, "Penguat" to "bass boost virtualizer volume booster keras", "Reverb" to "gema ruangan", "Simpan efek ini" to "preset", "Pustaka efek" to "library impor"))
    addAll(on(Page.AMBIENT, "Timer tidur" to "sleep timer", "Jeda saat tertidur" to "sleep pause"))
    addAll(on(Page.LISTEN, "Fokus suara" to "focus arah"))
    addAll(on(Page.ANNOUNCE, "Notifikasi aplikasi" to "whatsapp", "Panggilan masuk" to "telepon call", "Saat baterai lemah" to "low"))
    addAll(on(Page.NOTICE, "Ikon status bar" to "icon", "Beri tahu saat tersambung" to "connect"))
    addAll(on(Page.ALERTS, "Baterai penuh" to "full 100", "Earbud tidak mengisi" to "charging"))
    addAll(on(Page.TEST, "Cek kesehatan earbud" to "health", "Tes mic TWS" to "mikrofon rekam"))
    addAll(on(Page.KEEP, "Mulai otomatis" to "auto start"))
    addAll(on(Page.LOG, "Kirim laporan" to "feedback saran keluhan email hubungi developer pengembang", "Unggah screenshot" to "gambar foto lampiran", "Catatan sinyal" to "log salin bagikan"))
    addAll(on(Page.BACKUP, "Simpan cadangan" to "backup export", "Pulihkan" to "restore import"))
}

@Composable
fun SearchPage() {
    val palette = LocalPalette.current
    val navigator = LocalNavigator.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        if (query.isNotEmpty()) return@LaunchedEffect
        delay(320)
        runCatching { focus.requestFocus() }
    }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it.take(60) },
        placeholder = { Text(tr("Cari fitur dan pengaturan"), color = palette.muted) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(22.dp), palette.text) },
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            { IconButton({ query = "" }) { Icon(painterResource(R.drawable.ic_close), tr("Hapus"), Modifier.size(18.dp), palette.text) } }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val english = remember { Languages.english(context) }
    val visit = { item: Found ->
        keyboard?.hide()
        Prefs.update { it.copy(recent = Recent.add(it.recent, item.id)) }
        navigator.jump(item)
    }
    val found = remember(query) {
        if (query.isBlank()) {
            catalog.filter { it.page != null && it.whole }
        } else {
            catalog
                .map { it to Search.score(query, listOfNotNull(tr(it.title), it.title, english[it.title]), it.words) }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
                .take(25)
                .map { it.first }
        }
    }
    if (found.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr("Tidak ada hasil untuk {0}", query.trim()), color = palette.text, fontSize = 17.sp)
            Text(tr("Coba kata lain, misalnya bass atau popup"), color = palette.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        }
        return
    }
    val recent = remember { Recent.list(settings.recent).mapNotNull { id -> catalog.firstOrNull { it.id == id } } }
    Reveal(query.isBlank() && recent.isNotEmpty() && settings.recent.isNotEmpty()) {
        Group("Terakhir dibuka", R.drawable.ic_history) {
            recent.forEach { item -> key(item.id) { Result(item) { visit(item) } } }
            ActionRow("Riwayat ini hanya di HP", null, "Hapus") { Prefs.update { it.copy(recent = "") } }
        }
    }
    Group(if (query.isBlank()) "Semua halaman" else null, if (query.isBlank()) R.drawable.ic_widget else null) {
        found.forEach { item ->
            key(item.title, item.tab, item.page) {
                Result(item) { visit(item) }
            }
        }
    }
}

@Composable
private fun Result(item: Found, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(item.page?.icon ?: item.tab?.icon ?: R.drawable.ic_search), null, Modifier.padding(end = 12.dp).size(22.dp), palette.text)
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(tr(item.title), color = palette.text, fontSize = 16.sp)
            Text(item.path(), color = palette.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Icon(painterResource(R.drawable.ic_arrow), null, Modifier.size(20.dp).mirrored(), palette.muted)
    }
}
