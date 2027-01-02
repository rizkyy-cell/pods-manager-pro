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
import androidx.compose.runtime.LaunchedEffect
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
import io.github.rizkyycell.podsmanager.core.DeviceKind
import io.github.rizkyycell.podsmanager.core.Devices
import io.github.rizkyycell.podsmanager.core.NoiseMode
import io.github.rizkyycell.podsmanager.core.PodsLook
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Accent
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.ArtColor
import io.github.rizkyycell.podsmanager.data.CrashLog
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.NoticeStyle
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ServiceStatus
import io.github.rizkyycell.podsmanager.data.StatusIcon
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.service.DirectLink
import io.github.rizkyycell.podsmanager.service.LinkPhase
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import io.github.rizkyycell.podsmanager.update.UpdateState
import io.github.rizkyycell.podsmanager.update.Updater
import kotlinx.coroutines.delay

@Composable
fun SettingsTab() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val update by Updater.state.collectAsStateWithLifecycle()
    var cache by remember { mutableStateOf(MediaFiles.cacheSize(context)) }

    var choosing by remember { mutableStateOf(false) }
    if (choosing) LanguageDialog { choosing = false }

    PageTitle("Pengaturan", R.drawable.ic_settings)
    Group("TWS", R.drawable.ic_buds) {
        SwitchRow("Pantau baterai", "Tetap membaca saat aplikasi ditutup", settings.monitor, R.drawable.ic_battery) { value ->
            Prefs.update { it.copy(monitor = value) }
            PodsService.sync(context)
        }
        LinkRow("Perangkat", state.shownName ?: "Belum ada perangkat", R.drawable.ic_device) { navigator.open(Page.DEVICES) }
        LinkRow("Tombol TWS", if (settings.buttonsOn) "Aktif" else "Mati", R.drawable.ic_button) { navigator.open(Page.BUTTONS) }
        LinkRow("Saat tersambung", "Musik, volume, notifikasi, dan aplikasi", R.drawable.ic_automatic) { navigator.open(Page.CONNECT) }
        LinkRow("Tetap berjalan", "Supaya tidak mati saat aplikasi ditutup", R.drawable.ic_shield) { navigator.open(Page.KEEP) }
        LinkRow("Peringatan baterai", "Lemah, penuh, dan tidak mengisi", R.drawable.ic_battery) { navigator.open(Page.ALERTS) }
    }
    Group("Widget dan notifikasi", R.drawable.ic_widget) {
        LinkRow("Widget", "Pasang dan ubah tampilannya", R.drawable.ic_widget) { navigator.open(Page.WIDGETS) }
        LinkRow("Notifikasi", settings.noticeStyle.label, R.drawable.ic_bell) { navigator.open(Page.NOTICE) }
    }
    Group("Tampilan aplikasi", R.drawable.ic_theme) {
        LinkRow("Bahasa", Languages.name(settings.language) ?: "Ikuti bahasa HP", R.drawable.ic_language) { choosing = true }
        SwitchRow("Animasi pembuka", "Diputar saat aplikasi dibuka", settings.intro) { value ->
            Prefs.update { it.copy(intro = value) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow("Efek kaca pada navigasi", "Matikan kalau HP terasa berat", settings.glass) { value ->
                Prefs.update { it.copy(glass = value) }
            }
        }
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
    }
    Group("Aplikasi", R.drawable.ic_settings) {
        val busy = update is UpdateState.Checking || update is UpdateState.Downloading
        ActionRow(tr("Versi {0}", BuildConfig.VERSION_NAME), updateText(update), "Cek update", !busy, R.drawable.ic_update) {
            Updater.check(manual = true)
        }
        SwitchRow("Update otomatis", "Saat HP dicas dan memakai Wi-Fi", settings.autoUpdate) { value ->
            Prefs.update { it.copy(autoUpdate = value) }
        }
        if (settings.autoUpdate && !Updater.canInstall(context)) {
            ActionRow("Izin memasang aplikasi", "Diperlukan untuk update otomatis", "Izinkan") { openInstallSettings(context) }
        }
        LinkRow("Izin aplikasi", "Lihat yang belum aktif", R.drawable.ic_shield) { navigator.open(Page.PERMISSIONS) }
        LinkRow("Bantuan", "Popup tidak muncul, pertanyaan, dan tips", R.drawable.ic_help, Modifier.spot(Spot.HELP)) { navigator.open(Page.GUIDE) }
        LinkRow("Cadangkan pengaturan", "Simpan atau pulihkan tema dan widget", R.drawable.ic_backup) { navigator.open(Page.BACKUP) }
        LinkRow("Laporan masalah", "Kirim keluhan atau saran ke pengembang", R.drawable.ic_log) { navigator.open(Page.LOG) }
    }
    Group("Mulai lagi", R.drawable.ic_spark) {
        LinkRow("Lihat tutorial", "Tangan penunjuk di layar", R.drawable.ic_button) { Replay.tutorial.value = true }
        LinkRow("Lihat sambutan lagi", null, R.drawable.ic_spark) { Replay.welcome.value = true }
    }
    Advanced {
        Choice("Kecepatan pantau", listOf(true to "Hemat baterai", false to "Cepat"), settings.saver) { value ->
            Prefs.update { it.copy(saver = value) }
        }
        SwitchRow("Sembunyikan dari aplikasi terbaru", null, settings.hideRecents) { value ->
            Prefs.update { it.copy(hideRecents = value) }
        }
        ActionRow("File sementara", Formatter.formatShortFileSize(context, cache), "Hapus", cache > 0, R.drawable.ic_trash) {
            MediaFiles.clearCache(context)
            cache = MediaFiles.cacheSize(context)
        }
    }
    Group(null) {
        LinkRow("Traktir kopi", "Dukung pengembangan aplikasi ini", R.drawable.ic_coffee) { openWeb(context, DONATE) }
        LinkRow("Lisensi", "Komponen sumber terbuka yang dipakai", R.drawable.ic_help) { openWeb(context, CREDITS) }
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
        LinkRow("Tambah perangkat", "Sambungkan lewat pengaturan Bluetooth", R.drawable.ic_add) {
            runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)) }
        }
    }
    val address = state.deviceAddress
    if (address != null && !state.wired) {
        Group("Jenis perangkat", R.drawable.ic_headset) {
            val options = listOf<Pair<DeviceKind?, String>>(null to "Otomatis") +
                listOf(DeviceKind.TWS, DeviceKind.HEADPHONE, DeviceKind.HEADSET).map { it to it.label }
            Choice("Jenis", options, Devices.chosen(settings.kinds, address)) { value ->
                Prefs.update { it.copy(kinds = Devices.choose(it.kinds, address, value)) }
            }
            Note("Mengubah gambar dan cara baterai ditampilkan. Pilih sendiri kalau salah terdeteksi.")
        }
    }
    Group("Model dan gambar", R.drawable.ic_buds) {
        Choice("Warna", ArtColor.entries.map { it to it.label }, settings.art) { value ->
            Prefs.update { it.copy(art = value) }
            BatteryWidget.refresh(context)
        }
        LookGrid(settings.look, settings.art) { value ->
            val name = PodsLook.name(settings.customName, value)
            Prefs.update {
                it.copy(
                    look = value,
                    customName = name,
                    kinds = if (address != null && value != PodsLook.AUTO) Devices.choose(it.kinds, address, null) else it.kinds,
                )
            }
            PodsRepository.rename(name)
            if (address != null && !state.wired) {
                val chosen = Devices.chosen(Prefs.settings.value.kinds, address)
                PodsRepository.kind(chosen ?: value.kind ?: Devices.detect(state.deviceName.orEmpty(), null, state.model))
            }
            BatteryWidget.refresh(context)
        }
        Note("Mengubah nama dan gambar di Beranda, popup, dan widget. Nama Bluetooth di HP tidak berubah.")
    }
    Group("Gambar sendiri", R.drawable.ic_image) {
        StickerRows(settings) { change -> Prefs.update { change(it).copy(mediaVersion = it.mediaVersion + 1) } }
    }
    Group("Nama dan sisi", R.drawable.ic_edit) {
        OutlinedTextField(
            value = settings.customName,
            onValueChange = { value ->
                val name = value.take(30)
                Prefs.update { it.copy(customName = name) }
                PodsRepository.rename(name)
            },
            label = { Text(tr("Nama perangkat di aplikasi")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        SwitchRow("Tukar kiri dan kanan", "Kalau angka kiri dan kanan terbalik", settings.swapSides) { value ->
            Prefs.update { it.copy(swapSides = value) }
        }
    }
    Group("Info", R.drawable.ic_help) {
        InfoRow("Status", if (state.connected) "Tersambung" else "Terputus")
        InfoRow("Model", state.model?.let { "%s 0x%04X".format(Devices.model(it).orEmpty(), it).trim() } ?: "Belum terbaca")
        InfoRow("Sinyal", state.rssi?.let { "$it dBm" } ?: "–")
        InfoRow("Sensor telinga", if (state.earSeen) "Terbaca" else "Belum terbaca")
    }
    NoiseGroup()
}

@Composable
private fun NoiseGroup() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val link by DirectLink.status.collectAsStateWithLifecycle()
    Group("Peredam bising (uji coba)", R.drawable.ic_ear) {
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

@Composable
fun LogPage() {
    val context = LocalContext.current
    val log by PodsRepository.log.collectAsStateWithLifecycle()
    ReportForm()
    Group("Catatan sinyal", R.drawable.ic_log) {
        ActionRow("Salin", "Lalu tempel saat melapor", "Salin") { copyLog(context, log) }
        ActionRow("Bagikan", "Kirim lewat aplikasi lain", "Bagikan", icon = R.drawable.ic_share) {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report(context, log))
            context.startActivity(Intent.createChooser(send, tr("Kirim laporan masalah")))
        }
        ActionRow("Hapus", "Mulai catatan baru", "Hapus", icon = R.drawable.ic_trash) {
            PodsRepository.clearLog()
            CrashLog.clear()
        }
    }
    Group("Keadaan sekarang", R.drawable.ic_shield) {
        var tick by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(2_000)
                tick++
            }
        }
        Text(
            remember(tick) { health(context).joinToString("\n") },
            color = LocalPalette.current.muted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
    Group("Isi", R.drawable.ic_chart) {
        Text(
            if (log.isEmpty()) tr("Belum ada sinyal") else log.take(40).joinToString("\n"),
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
        Text(tr(name), color = LocalPalette.current.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        RadioButton(selected = selected, onClick = null)
    }
}

private fun updateText(state: UpdateState): String = when (state) {
    UpdateState.Idle -> "Dicek otomatis saat aplikasi dibuka"
    UpdateState.Checking -> "Sedang mengecek"
    UpdateState.Latest -> "Sudah versi terbaru"
    is UpdateState.Available -> tr("Versi {0} tersedia", state.release.version)
    is UpdateState.Downloading -> tr("Mengunduh {0}%", (state.progress * 100).toInt())
    is UpdateState.Installing -> "Memasang update"
    is UpdateState.Failed -> state.message
}

private fun health(context: Context): List<String> {
    val settings = Prefs.settings.value
    val state = PodsRepository.state.value
    fun mark(value: Boolean) = if (value) "ya" else "tidak"
    return listOf(
        "Pemantauan: ${mark(settings.monitor)}, layanan jalan: ${mark(ServiceStatus.running)}",
        "Izin Bluetooth: ${mark(Access.bluetooth(context))}, latar: ${mark(Access.background(context))}, " +
            "popup: ${mark(Access.overlay(context))}, notifikasi: ${mark(Access.notifications(context))}",
        "Perangkat audio tersambung: ${ServiceStatus.devices.joinToString().ifEmpty { "tidak ada" }}",
        "Tersambung di aplikasi: ${mark(state.connected)}, jenis: ${state.kind.name}",
        "Scan: ${ServiceStatus.pace.label}, ${if (settings.saver) "hemat" else "cepat"}, masalah: ${ServiceStatus.scanError ?: "tidak ada"}",
        "Sinyal terakhir: ${ServiceStatus.beaconAge()?.let { "$it detik lalu" } ?: "belum ada"}",
        "Case: ${settings.lidMode.name}, ${when (ServiceStatus.lidOpen) {
            true -> "terbuka"
            false -> "tertutup"
            null -> "belum terbaca"
        }}",
    )
}

private fun report(context: Context, log: List<String>): String {
    val state = PodsRepository.state.value
    val crash = CrashLog.read()?.let { listOf("Crash terakhir:", it) }.orEmpty()
    val header = listOf(
        "Pods Manager Pro ${BuildConfig.VERSION_NAME}",
        "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
        "TWS ${state.deviceName}, model ${state.model?.let { "0x%04X".format(it) }}",
        "Baterai L ${state.left.percent} R ${state.right.percent} C ${state.case.percent} tunggal ${state.single}" +
            if (state.connected) "" else " (data lama)",
        "Status dipakai pernah terbaca: ${if (state.earSeen) "ya" else "tidak"}",
    )
    return (header + health(context) + log + crash).joinToString("\n")
}

private fun copyLog(context: Context, log: List<String>) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Laporan", report(context, log)))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, tr("Tersalin"), Toast.LENGTH_SHORT).show()
    }
}
