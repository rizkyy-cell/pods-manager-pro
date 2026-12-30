package io.github.rizkyycell.podsmanager.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.camera.CameraActivity
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.core.EqPreset
import io.github.rizkyycell.podsmanager.core.NoiseMode
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.LastPlace
import io.github.rizkyycell.podsmanager.data.Place
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.service.DirectLink
import io.github.rizkyycell.podsmanager.service.EffectState
import io.github.rizkyycell.podsmanager.service.FindSide
import io.github.rizkyycell.podsmanager.service.FindSound
import io.github.rizkyycell.podsmanager.service.LinkPhase
import io.github.rizkyycell.podsmanager.service.SoundEffects
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ControlTab() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    PageTitle("Kontrol")
    CameraGroup()
    FindGroup(settings)
    AutomaticGroup(settings)
    BatteryAlertGroup(settings)
    AnnounceGroup(settings)
    ConnectGroup(settings)
    EqualizerGroup(settings)
    AmbientGroup(settings)
    SleepGroup(settings)
    LiveListenGroup()
    ExposureGroup(settings)
    NoiseGroup(settings)
}

@Composable
private fun AutomaticGroup(settings: Settings) {
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    Group("Musik otomatis") {
        if (!state.earSeen) {
            Note("Jeda otomatis belum aktif: TWS belum pernah mengirim tanda dipakai atau dilepas. Aktif sendiri kalau tandanya terbaca.")
            return@Group
        }
        SwitchRow("Jeda musik", "Saat satu earbud dilepas dari telinga", settings.autoPause) { value ->
            Prefs.update { it.copy(autoPause = value) }
        }
        if (settings.autoPause) {
            SwitchRow("Lanjutkan musik", "Saat earbud dipakai lagi", settings.autoResume) { value ->
                Prefs.update { it.copy(autoResume = value) }
            }
        }
    }
}

@Composable
private fun BatteryAlertGroup(settings: Settings) {
    Group("Peringatan baterai") {
        SwitchRow("Baterai lemah", "Notifikasi sekali per earbud", settings.lowBattery) { value ->
            Prefs.update { it.copy(lowBattery = value) }
        }
        if (settings.lowBattery) {
            Choice("Batas", listOf(10, 20, 30).map { it to "$it%" }, settings.lowBatteryLevel) { value ->
                Prefs.update { it.copy(lowBatteryLevel = value) }
            }
            SwitchRow("Bacakan saat lemah", "Suara di TWS", settings.announceLow) { value ->
                Prefs.update { it.copy(announceLow = value) }
            }
        }
        SwitchRow("Baterai penuh", "Notifikasi saat pengisian mencapai 100%", settings.fullAlert) { value ->
            Prefs.update { it.copy(fullAlert = value) }
        }
        SwitchRow("Bacakan saat tersambung", "Sebut baterai kiri, kanan, dan case", settings.announceConnect) { value ->
            Prefs.update { it.copy(announceConnect = value) }
        }
    }
}

@Composable
private fun EqualizerGroup(settings: Settings) {
    val effect by SoundEffects.state.collectAsStateWithLifecycle()
    Group("Equalizer") {
        val detail = when {
            !settings.equalizer -> "Aktif hanya saat TWS tersambung"
            effect == EffectState.ACTIVE -> "Sedang aktif"
            effect == EffectState.UNSUPPORTED -> "Ditolak HP ini atau dipakai aplikasi lain"
            else -> "Menunggu TWS tersambung"
        }
        SwitchRow("Equalizer", detail, settings.equalizer) { value ->
            Prefs.update { it.copy(equalizer = value) }
        }
        if (settings.equalizer) {
            SliderRow("Bass boost", settings.bassBoost, 0..100, 10, { if (it == 0) "Mati" else "$it%" }) { value ->
                Prefs.update { it.copy(bassBoost = value) }
            }
            SliderRow("Surround", settings.surround, 0..100, 10, { if (it == 0) "Mati" else "$it%" }) { value ->
                Prefs.update { it.copy(surround = value) }
            }
            Chips("Preset", EqPreset.entries.map { it to it.label }, settings.eqPreset) { value ->
                Prefs.update { it.copy(eqPreset = value) }
            }
            if (settings.eqPreset == EqPreset.CUSTOM) {
                EqCurve.frequencies.forEachIndexed { index, frequency ->
                    val name = if (frequency >= 1_000) "${frequency / 1_000.0} kHz".replace(".0 ", " ") else "$frequency Hz"
                    SliderRow(
                        name,
                        settings.eqBands[index],
                        -EqCurve.MAX_GAIN..EqCurve.MAX_GAIN,
                        1,
                        { "$it dB" },
                    ) { value ->
                        Prefs.update { it.copy(eqBands = it.eqBands.toMutableList().apply { set(index, value) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraGroup() {
    val context = LocalContext.current
    Group("Kamera") {
        ActionRow("Jepret lewat TWS", "Tekan TWS atau tombol volume untuk memotret", "Buka") {
            context.startActivity(Intent(context, CameraActivity::class.java))
        }
    }
}

@Composable
private fun FindGroup(settings: Settings) {
    val context = LocalContext.current
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val playing by FindSound.playing.collectAsStateWithLifecycle()
    val place by LastPlace.state.collectAsStateWithLifecycle()
    var side by remember { mutableStateOf(FindSide.BOTH) }
    var warned by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val located = remember(refresh) { Access.location(context) }
    val always = remember(refresh) { Access.backgroundLocation(context) }
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh++
        if (!granted) openAppSettings(context)
    }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        if (!Access.location(context)) openAppSettings(context)
    }
    Group("Cari TWS") {
        InfoRow("Jarak dari HP", distance(state.rssi))
        Choice("Sisi yang dibunyikan", FindSide.entries.map { it to it.label }, side) { value ->
            side = value
            if (playing) FindSound.start(context, value)
        }
        when {
            playing -> ActionRow("Sedang berbunyi", "Berhenti sendiri setelah 1 menit", "Hentikan") { FindSound.stop() }
            warned -> ActionRow("Lepas TWS dari telinga dulu", "Suaranya makin lama makin keras", "Sudah, bunyikan") {
                warned = false
                if (!FindSound.start(context, side)) {
                    Toast.makeText(context, "TWS harus tersambung ke HP", Toast.LENGTH_SHORT).show()
                }
            }
            else -> ActionRow("Bunyikan TWS", "Hanya saat tersambung dan di luar case", "Bunyikan", state.connected) {
                warned = true
            }
        }
        SwitchRow("Simpan lokasi terakhir", "Lokasi HP saat TWS tersambung dan terputus", settings.savePlace) { value ->
            Prefs.update { it.copy(savePlace = value) }
            if (value && !located) location.launch(locationPermissions)
        }
        if (settings.savePlace && !located) {
            ActionRow("Izin lokasi", "Diperlukan untuk menyimpan lokasi", "Izinkan") { location.launch(locationPermissions) }
        }
        if (settings.savePlace && located && !always && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ActionRow("Izin sepanjang waktu", "Supaya tersimpan saat aplikasi ditutup", "Izinkan") {
                background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }
        place?.let { last ->
            val time = SimpleDateFormat("d MMM, HH.mm", Locale("id", "ID")).format(Date(last.time))
            ActionRow("Terakhir di sini", "$time · akurasi ${last.accuracy} m", "Buka peta") { openMap(context, last) }
            ActionRow("Hapus lokasi", "Hanya tersimpan di HP ini", "Hapus") { LastPlace.clear() }
        }
    }
}

@Composable
private fun NoiseGroup(settings: Settings) {
    val link by DirectLink.status.collectAsStateWithLifecycle()
    Group("Mode ANC (uji coba)") {
        val detail = when {
            !settings.directLink -> "Sambungan langsung ke TWS, belum tentu didukung"
            link.phase == LinkPhase.CONNECTED -> "Tersambung"
            link.phase == LinkPhase.CONNECTING -> "Menyambungkan"
            link.phase == LinkPhase.FAILED -> "TWS ini tidak menjawab, fitur ANC tidak tersedia"
            else -> "Menunggu TWS tersambung"
        }
        SwitchRow("Kontrol langsung", detail, settings.directLink) { value ->
            Prefs.update { it.copy(directLink = value) }
        }
        if (settings.directLink && link.phase == LinkPhase.FAILED) {
            ActionRow("Coba sambungkan lagi", null, "Coba lagi") { DirectLink.retry() }
        }
        if (settings.directLink && link.phase == LinkPhase.CONNECTED) {
            Choice("Mode", NoiseMode.entries.map { it to it.label }, link.noise) { value ->
                value?.let { DirectLink.setNoise(it) }
            }
            Note("Pilihan berpindah setelah TWS membalas. Kalau diam, mode itu tidak didukung.")
        }
    }
}

private val locationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

private fun distance(rssi: Int?): String = when {
    rssi == null -> "Tidak terdeteksi"
    rssi >= -50 -> "Sangat dekat"
    rssi >= -65 -> "Dekat"
    rssi >= -80 -> "Agak jauh"
    else -> "Jauh"
}

private fun openMap(context: Context, place: Place) {
    val point = "${place.latitude},${place.longitude}"
    val map = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$point?q=$point(${Uri.encode(place.name)})"))
    runCatching { context.startActivity(map) }.onFailure {
        Toast.makeText(context, "Tidak ada aplikasi peta", Toast.LENGTH_SHORT).show()
    }
}
