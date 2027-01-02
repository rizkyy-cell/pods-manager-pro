package io.github.rizkyycell.podsmanager.ui

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.Backup
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PopupRange
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ServiceStatus
import io.github.rizkyycell.podsmanager.service.EarTest
import io.github.rizkyycell.podsmanager.service.FindSide
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Check(val title: String, val good: Boolean, val help: String, val auto: Boolean, val fix: () -> Unit)

@Composable
fun CheckPage() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val preview = rememberPopupPreview()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_500)
            tick++
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        tick++
        if (result.values.any { !it }) openAppSettings(context) else PodsService.sync(context)
    }
    val checks = remember(tick, settings, state.connected) {
        listOf(
            Check("Bluetooth menyala", bluetoothOn(context), "Nyalakan Bluetooth di HP", false) {
                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            },
            Check("Izin Bluetooth", Access.bluetooth(context), "Tanpa ini baterai tidak terbaca", false) {
                launcher.launch(Access.bluetoothPermissions)
            },
            Check("Pantau baterai", settings.monitor, "Harus menyala supaya popup bisa muncul", true) {
                Prefs.update { it.copy(monitor = true) }
                PodsService.sync(context)
            },
            Check("Layanan berjalan", ServiceStatus.running, "Dihentikan sistem, jalankan lagi", true) { PodsService.sync(context) },
            Check("Popup baterai", settings.popup, "Popup sedang dimatikan", true) { Prefs.update { it.copy(popup = true) } },
            Check("Tampil di atas aplikasi lain", Access.overlay(context), "Izin wajib untuk popup", false) { openOverlaySettings(context) },
            Check("Jarak TWS ke HP", settings.popupRange == PopupRange.FAR, "Dibatasi, popup hanya muncul dari dekat", true) {
                Prefs.update { it.copy(popupRange = PopupRange.FAR) }
            },
            Check("Berjalan di latar", Access.background(context), "Supaya tidak dimatikan penghemat baterai", false) { openBatterySettings(context) },
            Check("TWS tersambung", state.connected, "Sambungkan TWS dulu lewat Bluetooth", false) {
                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            },
        )
    }
    val wrong = checks.filter { !it.good }
    Group(null) {
        Text(
            if (wrong.isEmpty()) tr("Semua siap") else tr("{0} hal perlu diperbaiki", wrong.size),
            color = palette.text,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            if (wrong.isEmpty()) {
                Pill("Coba popup", modifier = Modifier.weight(1f), onClick = preview)
            } else {
                Pill("Perbaiki", modifier = Modifier.weight(1f)) {
                    wrong.filter { it.auto }.forEach { it.fix() }
                    wrong.firstOrNull { !it.auto }?.fix?.invoke()
                    tick++
                }
            }
        }
    }
    Group("Hasil cek", R.drawable.ic_shield) {
        checks.forEach { check ->
            if (check.good) {
                Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(check.title), color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Icon(painterResource(R.drawable.ic_check), tr("Siap"), Modifier.size(22.dp), palette.accent)
                }
            } else {
                ActionRow(check.title, check.help, "Perbaiki", onClick = check.fix)
            }
        }
    }
    val navigator = LocalNavigator.current
    Group("Masih tidak muncul", R.drawable.ic_help) {
        LinkRow("Kalibrasi buka case", "Kalau popup jarang atau salah waktu muncul", R.drawable.ic_case) { navigator.open(Page.LID) }
        LinkRow("Kirim laporan masalah", null, R.drawable.ic_log) { navigator.open(Page.LOG) }
    }
}

private fun bluetoothOn(context: Context): Boolean =
    runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false)

@Composable
fun BackupPage() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val tell = { text: String -> Toast.makeText(context, text, Toast.LENGTH_LONG).show() }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val error = withContext(Dispatchers.IO) { runCatching { Backup.save(context, uri) }.exceptionOrNull() }
                busy = false
                tell(error?.let { it.message ?: tr("Terjadi kesalahan") } ?: tr("Cadangan tersimpan"))
            }
        }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val error = withContext(Dispatchers.IO) { runCatching { Backup.restore(context, uri) }.exceptionOrNull() }
                busy = false
                tell(error?.let { it.message ?: tr("Terjadi kesalahan") } ?: tr("Pengaturan dipulihkan"))
                if (error == null) {
                    val settings = Prefs.settings.value
                    Languages.apply(context, settings.language)
                    PodsRepository.rename(settings.customName)
                    PodsService.sync(context)
                    BatteryWidget.refresh(context)
                    activity?.recreate()
                }
            }
        }
    }
    Group("Cadangan", R.drawable.ic_backup) {
        ActionRow("Simpan cadangan", "Satu file berisi semua pengaturanmu", "Simpan", !busy) { saver.launch(Backup.FILE_NAME) }
        ActionRow("Pulihkan", "Mengganti semua pengaturan sekarang", "Pilih file", !busy) {
            opener.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
        }
    }
    Note("Berisi pengaturan, tema popup, gaya widget, equalizer, dan gambar yang kamu pakai. Riwayat baterai dan lokasi tidak ikut.")
    Note("Setelah ganti HP, widget perlu dipasang lagi. Gayanya ada di Widget → Gaya tersimpan.")
}

@Composable
fun EarTestPage() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val side by EarTest.side.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { EarTest.stop() }
    DisposableEffect(Unit) { onDispose { EarTest.stop() } }
    fun play(vararg sides: FindSide) {
        if (!EarTest.play(context, *sides)) Toast.makeText(context, tr("Sambungkan TWS atau headset dulu"), Toast.LENGTH_SHORT).show()
    }
    Group("Tes suara", R.drawable.ic_sound) {
        Physical {
            Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(FindSide.LEFT, FindSide.RIGHT).forEach { ear ->
                    val active = side == ear || side == FindSide.BOTH
                    val scale by animateFloatAsState(if (active) 1.15f else 1f, spring(dampingRatio = 0.5f), label = "bunyi")
                    val light by animateFloatAsState(if (active || side == null) 1f else 0.35f, label = "terang")
                    ArtImage(
                        ArtKind.bud(settings.look),
                        settings.art,
                        Modifier.size(92.dp, 116.dp).graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = light
                        },
                        mirror = ear == FindSide.RIGHT,
                    )
                }
            }
        }
        Text(
            tr(
                when (side) {
                    FindSide.LEFT -> "Sekarang kiri"
                    FindSide.RIGHT -> "Sekarang kanan"
                    FindSide.BOTH -> "Sekarang keduanya"
                    null -> "Pakai earbud, lalu mulai"
                },
            ),
            color = palette.text,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        )
        ActionRow("Tes lengkap", "Kiri, kanan, lalu keduanya", if (side == null) "Mulai" else "Hentikan") {
            if (side == null) play(FindSide.LEFT, FindSide.RIGHT, FindSide.BOTH) else EarTest.stop()
        }
        ActionRow("Kiri saja", null, "Bunyikan") { play(FindSide.LEFT) }
        ActionRow("Kanan saja", null, "Bunyikan") { play(FindSide.RIGHT) }
    }
    Note("Suara harus terdengar hanya di sisi yang disebut. Kalau satu sisi mati, bersihkan lubangnya, masukkan ke case, lalu sambungkan ulang.")
    Note("Kalau terbalik, itu urutan sisi dari TWS atau posisi pemakaian. Kalau pelan sebelah, cek keseimbangan audio di pengaturan aksesibilitas HP.")
    HealthGroup()
    MicGroup()
}

private val questions: List<Pair<String, String>>
    get() = listOf(
        "Popup tidak muncul" to tr("Pastikan izin tampil di atas aplikasi lain dan berjalan di latar aktif.") +
            if (AutoStart.needed) " " + tr(AutoStart.guide) else "",
        "Popup jarang muncul saat case dibuka" to "Jalankan Kalibrasi buka case di tab Muncul.",
        "Popup terlalu sering" to "Naikkan jeda antar popup, atau matikan Saat tersambung di tab Muncul.",
        "Apa itu case?" to "Case adalah kotak pengisi daya tempat menyimpan earbud, bukan sarung pelindungnya.",
        "Aplikasi boros baterai" to "Pilih Hemat baterai di Pengaturan, lalu matikan sambungan langsung dan jeda saat tertidur kalau tidak dipakai.",
        "Angka baterai kelipatan 10" to "TWS memang mengirimnya per 10%. Aplikasi lain juga menerima data yang sama.",
        "Case tidak berubah" to "Data case paling akurat saat salah satu earbud ada di dalamnya. Jam di sebelah tulisan Case menunjukkan data terakhir.",
        "Tombol TWS tidak berubah" to "Coba Tes tombol dulu. Kalau perintahnya terbaca, izinkan akses notifikasi lalu putar musik.",
        "Equalizer tidak terasa" to "Tutup equalizer lain, lalu putar ulang lagunya. Beberapa pemutar tidak mendukungnya.",
        "Reverb tidak terasa" to "Tutup pemutar musik lalu buka lagi. Reverb hanya bekerja di pemutar yang membagikan sesi suaranya.",
        "Widget tidak berubah" to "Nyalakan Pantau baterai dan izin berjalan di latar.",
        "ANC tidak bisa diatur dari aplikasi" to "Hanya TWS yang menjawab sambungan langsung yang bisa. Coba nyalakan Kontrol langsung di halaman Perangkat.",
        "Ganti HP atau instal ulang" to "Simpan dulu lewat Pengaturan → Cadangkan pengaturan, lalu pulihkan di HP baru.",
    )

private val tips = listOf(
    "Baterai lebih awet" to "Simpan di suhu ruang dan jangan biarkan case kosong berhari-hari.",
    "Suara mengecil" to "Kotoran di jaring earbud paling sering jadi penyebabnya. Bersihkan dengan sikat kering.",
    "Popup ada di Control Center" to "Tambahkan tombol Popup lewat halaman Izin aplikasi, lalu tampilkan kapan saja.",
    "Lupa menaruh TWS" to "Nyalakan Simpan lokasi di tab Cari sebelum hilang, bukan sesudahnya.",
)

@Composable
fun GuidePage() {
    val navigator = LocalNavigator.current
    Group("Cek cepat", R.drawable.ic_shield) {
        LinkRow("Popup tidak muncul?", "Cek dan perbaiki otomatis", R.drawable.ic_popup) { navigator.open(Page.CHECK) }
        LinkRow("Tes earbud", "Pastikan kiri dan kanan berbunyi", R.drawable.ic_buds) { navigator.open(Page.TEST) }
        LinkRow("Lihat tutorial", "Tangan penunjuk di layar", R.drawable.ic_button) { Replay.tutorial.value = true }
    }
    Answers("Pertanyaan umum", R.drawable.ic_help, questions)
    Answers("Tips", R.drawable.ic_spark, tips)
    Group("Masih bermasalah", R.drawable.ic_log) {
        LinkRow("Cek izin", null, R.drawable.ic_shield) { navigator.open(Page.PERMISSIONS) }
        LinkRow("Kirim laporan masalah", null, R.drawable.ic_log) { navigator.open(Page.LOG) }
    }
}

@Composable
private fun Answers(title: String, icon: Int, items: List<Pair<String, String>>) {
    var open by remember { mutableIntStateOf(-1) }
    Group(title, icon) {
        items.forEachIndexed { index, (question, answer) ->
            ExpandRow(question, if (open == index) answer else null, open == index, icon) { open = if (open == index) -1 else index }
        }
    }
}

fun openWeb(context: Context, address: String) {
    val session = android.os.Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) }
    val dark = Prefs.settings.value.theme == io.github.rizkyycell.podsmanager.data.ThemeMode.DARK
    val page = Intent(Intent.ACTION_VIEW, Uri.parse(address))
        .putExtras(session)
        .putExtra("android.support.customtabs.extra.TITLE_VISIBILITY", 1)
        .putExtra("androidx.browser.customtabs.extra.COLOR_SCHEME", if (dark) 2 else 0)
    runCatching { context.startActivity(page) }.onFailure {
        Toast.makeText(context, tr("Tidak ada browser"), Toast.LENGTH_SHORT).show()
    }
}

const val DONATE = "https://sociabuzz.com/rizkyy_25/tribe"
const val CREDITS = "https://github.com/rizkyy-cell/pods-manager-pro/blob/main/docs/CREDITS.md"
