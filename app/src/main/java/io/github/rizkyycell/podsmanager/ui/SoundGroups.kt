package io.github.rizkyycell.podsmanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.core.NoiseKind
import io.github.rizkyycell.podsmanager.data.Apps
import io.github.rizkyycell.podsmanager.data.Exposure
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.service.AmbientPlayer
import io.github.rizkyycell.podsmanager.service.LiveListen
import io.github.rizkyycell.podsmanager.service.SleepTimer
import kotlinx.coroutines.delay

@Composable
fun AmbientGroup(settings: Settings) {
    val context = LocalContext.current
    val playing by AmbientPlayer.playing.collectAsStateWithLifecycle()
    Group("Suara latar") {
        Choice("Jenis", NoiseKind.entries.map { it to it.label }, settings.noiseKind) { value ->
            Prefs.update { it.copy(noiseKind = value) }
            if (playing != null) AmbientPlayer.start(context, value, settings.noiseVolume, settings.noiseMix)
        }
        SliderRow("Volume", settings.noiseVolume, 0..100, 5, { "$it%" }) { value ->
            Prefs.update { it.copy(noiseVolume = value) }
            AmbientPlayer.setVolume(value)
        }
        SwitchRow("Gabung dengan musik", "Kalau mati, musik lain berhenti", settings.noiseMix) { value ->
            Prefs.update { it.copy(noiseMix = value) }
        }
        ActionRow(
            if (playing != null) "Sedang diputar" else "Untuk fokus atau tidur",
            "Dibuat langsung di HP",
            if (playing != null) "Berhenti" else "Putar",
        ) {
            if (playing != null) {
                AmbientPlayer.stop()
            } else {
                AmbientPlayer.start(context, settings.noiseKind, settings.noiseVolume, settings.noiseMix)
            }
        }
    }
}

@Composable
fun SleepGroup(settings: Settings) {
    val context = LocalContext.current
    val end by SleepTimer.endsAt.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(end) {
        while (end != null) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    Group("Tidur") {
        val left = end?.let { ((it - now).coerceAtLeast(0) + 59_999) / 60_000 }
        Choice(
            if (left == null) "Timer tidur" else "Timer tidur · sisa $left mnt",
            listOf(0 to "Mati", 15 to "15 mnt", 30 to "30 mnt", 60 to "60 mnt"),
            if (end == null) 0 else -1,
        ) { value -> if (value == 0) SleepTimer.cancel() else SleepTimer.start(context, value) }
        SwitchRow("Jeda saat tertidur", "Perkiraan: jam 21-08, layar mati, HP diam", settings.sleepPause) { value ->
            Prefs.update { it.copy(sleepPause = value) }
        }
        if (settings.sleepPause) {
            Choice("HP diam selama", listOf(10, 20, 30).map { it to "$it mnt" }, settings.sleepMinutes) { value ->
                Prefs.update { it.copy(sleepMinutes = value) }
            }
            Note("Bisa salah kalau kamu masih bangun dan HP tergeletak di meja.")
        }
    }
}

@Composable
fun ConnectGroup(settings: Settings) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    Group("Saat TWS tersambung") {
        Choice(
            "Batasi volume",
            listOf(0 to "Mati", 30 to "30%", 50 to "50%", 70 to "70%"),
            settings.connectVolume,
        ) { value -> Prefs.update { it.copy(connectVolume = value) } }
        val app = settings.connectApp
        ActionRow(
            "Buka aplikasi",
            app?.let { remember(it) { Apps.label(context, it) } } ?: "Tidak ada",
            if (app == null) "Pilih" else "Hapus",
        ) {
            if (app == null) picking = true else Prefs.update { it.copy(connectApp = null) }
        }
        if (app != null && !io.github.rizkyycell.podsmanager.data.Access.overlay(context)) {
            ActionRow("Izin tampil di atas aplikasi lain", "Diperlukan untuk membuka aplikasi", "Izinkan") {
                openOverlaySettings(context)
            }
        }
    }
    if (picking) {
        AppPicker("Pilih aplikasi", emptySet(), { name ->
            Prefs.update { it.copy(connectApp = name) }
            picking = false
        }) { picking = false }
    }
}

@Composable
fun ExposureGroup(settings: Settings) {
    val days by Exposure.days.collectAsStateWithLifecycle()
    val today = days.lastOrNull { it.day == Exposure.today() }
    Group("Paparan suara") {
        InfoRow("Hari ini", "${today?.total ?: 0} mnt")
        InfoRow("Volume tinggi hari ini", "${today?.loud ?: 0} mnt")
        InfoRow("7 hari terakhir", "${days.sumOf { it.total }} mnt")
        SwitchRow("Ingatkan", "Setelah 60 menit volume tinggi", settings.loudAlert) { value ->
            Prefs.update { it.copy(loudAlert = value) }
        }
        Note("Perkiraan dari posisi volume HP, bukan pengukuran desibel.")
    }
}

@Composable
fun LiveListenGroup() {
    val context = LocalContext.current
    val active by LiveListen.active.collectAsStateWithLifecycle()
    var gain by remember { mutableIntStateOf(LiveListen.gain) }
    val start = {
        if (!LiveListen.start(context.applicationContext)) {
            Toast.makeText(context, "TWS harus tersambung ke HP", Toast.LENGTH_SHORT).show()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else openAppSettings(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { LiveListen.stop() }
    DisposableEffect(Unit) { onDispose { LiveListen.stop() } }
    Group("Dengar sekitar") {
        Choice("Penguatan", listOf(1 to "1x", 2 to "2x", 4 to "4x"), gain) { value ->
            gain = value
            LiveListen.gain = value
        }
        ActionRow(
            if (active) "Mikrofon HP aktif" else "Mikrofon HP ke TWS",
            "Berhenti saat pindah halaman. Tidak direkam, ada jeda suara.",
            if (active) "Berhenti" else "Mulai",
        ) {
            when {
                active -> LiveListen.stop()
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED -> start()
                else -> permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}
