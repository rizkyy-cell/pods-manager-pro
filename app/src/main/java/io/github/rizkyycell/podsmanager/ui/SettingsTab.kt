package io.github.rizkyycell.podsmanager.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.BuildConfig
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.NoiseMode
import io.github.rizkyycell.podsmanager.data.Accent
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.CrashLog
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.NoticeStyle
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.StatusIcon
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.service.DirectLink
import io.github.rizkyycell.podsmanager.service.LinkPhase
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.update.UpdateState
import io.github.rizkyycell.podsmanager.update.Updater

@Composable
fun SettingsTab() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val update by Updater.state.collectAsStateWithLifecycle()
    var cache by remember { mutableStateOf(MediaFiles.cacheSize(context)) }

    PageTitle("Pengaturan", R.drawable.ic_settings)
    Group("TWS", R.drawable.ic_buds) {
        SwitchRow("Pantau baterai", "Tetap membaca saat aplikasi ditutup", settings.monitor, R.drawable.ic_battery) { value ->
            Prefs.update { it.copy(monitor = value) }
            PodsService.sync(context)
        }
        LinkRow("Perangkat", state.shownName ?: "Belum ada TWS", R.drawable.ic_device) { navigator.open(Page.DEVICES) }
        LinkRow("Tombol TWS", if (settings.buttonsOn) "Aktif" else "Mati", R.drawable.ic_button) { navigator.open(Page.BUTTONS) }
        LinkRow("Peringatan baterai", "Lemah, penuh, dan tidak mengisi", R.drawable.ic_battery) { navigator.open(Page.ALERTS) }
    }
    Group("Widget dan notifikasi", R.drawable.ic_widget) {
        LinkRow("Widget", "Pasang dan ubah tampilannya", R.drawable.ic_widget) { navigator.open(Page.WIDGETS) }
        LinkRow("Notifikasi", settings.noticeStyle.label, R.drawable.ic_bell) { navigator.open(Page.NOTICE) }
    }
    Group("Tampilan aplikasi", R.drawable.ic_theme) {
        Choice("Mode warna", ThemeMode.entries.map { it to it.label }, settings.theme) { value ->
            Prefs.update { it.copy(theme = value) }
        }
        val dark = LocalPalette.current.dark
        val accents = Accent.entries.map { (if (dark) it.dark else it.light).toInt() to it.label }
        val chosen = if (settings.accentCustom != 0) settings.accentCustom else accents[settings.accent.ordinal].first
        Swatches("Warna aksen", accents, chosen) { value ->
            val built = accents.indexOfFirst { it.first == value }
            Prefs.update {
                if (built >= 0) it.copy(accent = Accent.entries[built], accentCustom = 0) else it.copy(accentCustom = value)
            }
        }
        SwitchRow("Sembunyikan dari aplikasi terbaru", null, settings.hideRecents) { value ->
            Prefs.update { it.copy(hideRecents = value) }
        }
    }
    Group("Aplikasi", R.drawable.ic_settings) {
        val busy = update is UpdateState.Checking || update is UpdateState.Downloading
        ActionRow("Versi ${BuildConfig.VERSION_NAME}", updateText(update), "Cek update", !busy, R.drawable.ic_update) {
            Updater.check(manual = true)
        }
        LinkRow("Izin aplikasi", "Lihat yang belum aktif", R.drawable.ic_shield) { navigator.open(Page.PERMISSIONS) }
        LinkRow("Bantuan", "Popup tidak muncul dan pertanyaan lain", R.drawable.ic_help) { navigator.open(Page.GUIDE) }
        LinkRow("Diagnosa", "Catatan sinyal untuk melapor", R.drawable.ic_log) { navigator.open(Page.LOG) }
        ActionRow("File sementara", Formatter.formatShortFileSize(context, cache), "Hapus", cache > 0, R.drawable.ic_trash) {
            MediaFiles.clearCache(context)
            cache = MediaFiles.cacheSize(context)
        }
        LinkRow("Lihat sambutan lagi", null, R.drawable.ic_spark) { Prefs.update { it.copy(onboarded = false) } }
    }
    Text("Made by JR乂REZKYY", color = LocalPalette.current.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
}

@Composable
fun DevicesPage() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val paired = remember(refresh) { Access.pairedAudio(context) }
    Group("Dipantau", R.drawable.ic_device) {
        DeviceRow("Otomatis", settings.deviceAddress == null) { Prefs.update { it.copy(deviceAddress = null) } }
        paired.forEach { (address, name) ->
            DeviceRow(name, settings.deviceAddress == address) { Prefs.update { it.copy(deviceAddress = address) } }
        }
        LinkRow("Tambah TWS", "Sambungkan lewat pengaturan Bluetooth", R.drawable.ic_add) {
            runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)) }
        }
    }
    Group("Nama dan sisi", R.drawable.ic_edit) {
        OutlinedTextField(
            value = settings.customName,
            onValueChange = { value ->
                val name = value.take(30)
                Prefs.update { it.copy(customName = name) }
                PodsRepository.rename(name)
            },
            label = { Text("Nama TWS di aplikasi") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        SwitchRow("Tukar kiri dan kanan", "Kalau angka kiri dan kanan terbalik", settings.swapSides) { value ->
            Prefs.update { it.copy(swapSides = value) }
        }
    }
    Group("Info", R.drawable.ic_help) {
        InfoRow("Status", if (state.connected) "Tersambung" else "Terputus")
        InfoRow("Kode model", state.model?.let { "0x%04X".format(it) } ?: "Belum terbaca")
        InfoRow("Sinyal", state.rssi?.let { "$it dBm" } ?: "–")
        InfoRow("Sensor telinga", if (state.earSeen) "Terbaca" else "Belum terbaca")
    }
    NoiseGroup()
}

@Composable
private fun NoiseGroup() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val link by DirectLink.status.collectAsStateWithLifecycle()
    Group("Mode ANC, uji coba", R.drawable.ic_ear) {
        val detail = when {
            !settings.directLink -> "Sambungan langsung ke TWS, belum tentu didukung"
            link.phase == LinkPhase.CONNECTED -> "Tersambung"
            link.phase == LinkPhase.CONNECTING -> "Menyambungkan"
            link.phase == LinkPhase.FAILED -> "TWS ini tidak menjawab, fitur ANC tidak tersedia"
            else -> "Menunggu TWS tersambung"
        }
        SwitchRow("Kontrol langsung", detail, settings.directLink) { value -> Prefs.update { it.copy(directLink = value) } }
        if (settings.directLink && link.phase == LinkPhase.FAILED) {
            ActionRow("Coba sambungkan lagi", null, "Coba lagi") { DirectLink.retry() }
        }
        if (settings.directLink && link.phase == LinkPhase.CONNECTED) {
            Choice("Mode", NoiseMode.entries.map { it to it.label }, link.noise) { value -> value?.let { DirectLink.setNoise(it) } }
        }
    }
}

@Composable
fun NoticePage() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    Group("Panel notifikasi", R.drawable.ic_bell) {
        Choice("Gaya", NoticeStyle.entries.map { it to it.label }, settings.noticeStyle) { value ->
            Prefs.update { it.copy(noticeStyle = value) }
        }
        Choice("Ikon status bar", StatusIcon.entries.map { it to it.label }, settings.statusIcon) { value ->
            Prefs.update { it.copy(statusIcon = value) }
        }
        SwitchRow("Beri tahu saat tersambung", "Notifikasi terpisah berisi baterai", settings.connectNotice) { value ->
            Prefs.update { it.copy(connectNotice = value) }
        }
    }
    Note("Gaya bergambar terlihat saat notifikasi dibuka lebar. Sebagian HP memakai ikon aplikasi, bukan ikon pilihan.")
}

@Composable
fun AlertsPage() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    Group("Baterai lemah", R.drawable.ic_battery) {
        SwitchRow("Peringatkan", "Sekali per earbud", settings.lowBattery) { value -> Prefs.update { it.copy(lowBattery = value) } }
        if (settings.lowBattery) {
            Choice("Batas", listOf(10, 20, 30, 40).map { it to "$it%" }, settings.lowBatteryLevel) { value ->
                Prefs.update { it.copy(lowBatteryLevel = value) }
            }
            SwitchRow("Bacakan", "Suara di TWS", settings.announceLow) { value -> Prefs.update { it.copy(announceLow = value) } }
        }
    }
    Group("Pengisian", R.drawable.ic_bolt) {
        SwitchRow("Baterai penuh", "Saat pengisian mencapai 100%", settings.fullAlert) { value ->
            Prefs.update { it.copy(fullAlert = value) }
        }
        SwitchRow("Earbud tidak mengisi", "Sudah di case, tapi dayanya tidak masuk", settings.notCharging) { value ->
            Prefs.update { it.copy(notCharging = value) }
        }
        if (settings.notCharging) Note("Hanya bekerja kalau TWS pernah mengirim tanda mengisi.")
    }
}

private val questions = listOf(
    "Popup tidak muncul" to "Pastikan izin tampil di atas aplikasi lain dan berjalan di latar aktif. Di Infinix, Tecno, dan itel, " +
        "nyalakan juga mulai otomatis di Phone Master.",
    "Popup terlalu sering" to "Naikkan jeda antar popup, atau matikan Saat tersambung di tab Popup.",
    "Angka baterai kelipatan 10" to "TWS memang mengirimnya per 10%. Aplikasi lain juga menerima data yang sama.",
    "Case tidak berubah" to "Data case paling akurat saat salah satu earbud ada di dalamnya. Jam di sebelah tulisan Case " +
        "menunjukkan data terakhir.",
    "Tombol TWS tidak berubah" to "Coba Tes tombol dulu. Kalau perintahnya terbaca, izinkan akses notifikasi lalu putar musik.",
    "Equalizer tidak terasa" to "Tutup equalizer lain, lalu putar ulang lagunya. Beberapa pemutar tidak mendukungnya.",
    "Widget tidak berubah" to "Nyalakan Pantau baterai dan izin berjalan di latar.",
)

@Composable
fun GuidePage() {
    val navigator = LocalNavigator.current
    var open by remember { mutableIntStateOf(0) }
    Group("Pertanyaan", R.drawable.ic_help) {
        questions.forEachIndexed { index, (title, answer) ->
            LinkRow(title, if (open == index) answer else null, R.drawable.ic_help) { open = if (open == index) -1 else index }
        }
    }
    Group("Masih bermasalah", R.drawable.ic_log) {
        LinkRow("Cek izin", null, R.drawable.ic_shield) { navigator.open(Page.PERMISSIONS) }
        LinkRow("Kirim catatan Diagnosa", null, R.drawable.ic_log) { navigator.open(Page.LOG) }
    }
}

@Composable
fun LogPage() {
    val context = LocalContext.current
    val log by PodsRepository.log.collectAsStateWithLifecycle()
    Group("Catatan sinyal", R.drawable.ic_log) {
        ActionRow("Salin", "Lalu tempel saat melapor", "Salin") { copyLog(context, log) }
        ActionRow("Bagikan", "Kirim lewat aplikasi lain", "Bagikan", icon = R.drawable.ic_share) {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report(log))
            context.startActivity(Intent.createChooser(send, "Kirim Diagnosa"))
        }
        ActionRow("Hapus", "Mulai catatan baru", "Hapus", icon = R.drawable.ic_trash) {
            PodsRepository.clearLog()
            CrashLog.clear()
        }
    }
    Group("Isi", R.drawable.ic_chart) {
        Text(
            if (log.isEmpty()) "Belum ada sinyal" else log.take(40).joinToString("\n"),
            color = LocalPalette.current.muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
}

@Composable
private fun DeviceRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = LocalPalette.current.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        RadioButton(selected = selected, onClick = null)
    }
}

private fun updateText(state: UpdateState): String = when (state) {
    UpdateState.Idle -> "Dicek otomatis saat aplikasi dibuka"
    UpdateState.Checking -> "Sedang mengecek"
    UpdateState.Latest -> "Sudah versi terbaru"
    is UpdateState.Available -> "Versi ${state.release.version} tersedia"
    is UpdateState.Downloading -> "Mengunduh ${(state.progress * 100).toInt()}%"
    is UpdateState.Installing -> "Memasang update"
    is UpdateState.Failed -> state.message
}

private fun report(log: List<String>): String {
    val state = PodsRepository.state.value
    val crash = CrashLog.read()?.let { listOf("Crash terakhir:", it) }.orEmpty()
    val header = listOf(
        "Pods Manager Pro ${BuildConfig.VERSION_NAME}",
        "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
        "TWS ${state.deviceName}, model ${state.model?.let { "0x%04X".format(it) }}",
        state.summary(),
        "Status dipakai pernah terbaca: ${if (state.earSeen) "ya" else "tidak"}",
    )
    return (header + log + crash).joinToString("\n")
}

private fun copyLog(context: Context, log: List<String>) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Diagnosa", report(log)))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Tersalin", Toast.LENGTH_SHORT).show()
    }
}
