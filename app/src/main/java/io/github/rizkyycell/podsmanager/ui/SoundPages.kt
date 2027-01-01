package io.github.rizkyycell.podsmanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.FocusMode
import io.github.rizkyycell.podsmanager.core.NoiseGroup
import io.github.rizkyycell.podsmanager.core.NoiseKind
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.AmbientPlayer
import io.github.rizkyycell.podsmanager.service.Announcer
import io.github.rizkyycell.podsmanager.service.Automation
import io.github.rizkyycell.podsmanager.service.LiveListen
import io.github.rizkyycell.podsmanager.service.SleepTimer
import kotlinx.coroutines.delay

@Composable
fun AmbientPage() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val playing by AmbientPlayer.playing.collectAsStateWithLifecycle()
    Group("Suara latar", R.drawable.ic_moon) {
        ActionRow(
            if (playing != null) "Sedang diputar" else "Untuk fokus atau tidur",
            null,
            if (playing != null) "Berhenti" else "Putar",
        ) { AmbientPlayer.toggle(context) }
        InfoRow(settings.noiseKind.label, settings.noiseKind.detail)
        SliderRow("Volume", settings.noiseVolume, 0..100, 5, { "$it%" }) { value ->
            Prefs.update { it.copy(noiseVolume = value) }
            AmbientPlayer.setVolume(value)
        }
        SwitchRow("Gabung dengan musik", "Kalau mati, musik lain berhenti", settings.noiseMix) { value ->
            Prefs.update { it.copy(noiseMix = value) }
        }
    }
    Group("Pilih suara", R.drawable.ic_music) {
        NoiseGroup.entries.forEach { group ->
            Chips(group.label, NoiseKind.entries.filter { it.group == group }.map { it to it.label }, settings.noiseKind) { value ->
                Prefs.update { it.copy(noiseKind = value) }
                if (playing != null) AmbientPlayer.start(context, value, settings.noiseVolume, settings.noiseMix)
            }
        }
        Note("Desis dibuat langsung di HP, sisanya rekaman. Berhenti sendiri saat TWS terputus dan jeda saat ada telepon.")
    }
    val end by SleepTimer.endsAt.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(end) {
        while (end != null) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    Group("Timer tidur", R.drawable.ic_history) {
        val left = end?.let { ((it - now).coerceAtLeast(0) + 59_999) / 60_000 }
        Choice(
            if (left == null) "Matikan suara setelah" else tr("Sisa {0} mnt", left),
            listOf(0 to "Mati") + listOf(15, 30, 60).map { it to minutes(it) },
            if (end == null) 0 else -1,
        ) { value -> if (value == 0) SleepTimer.cancel() else SleepTimer.start(context, value) }
    }
    Group("Jeda saat tertidur", R.drawable.ic_automatic) {
        SwitchRow("Aktifkan", "Saat layar mati dan HP diam", settings.sleepPause) { value ->
            Prefs.update { it.copy(sleepPause = value) }
        }
        if (settings.sleepPause) {
            Choice("HP diam selama", listOf(10, 20, 30, 45).map { it to minutes(it) }, settings.sleepMinutes) { value ->
                Prefs.update { it.copy(sleepMinutes = value) }
            }
            SwitchRow("Hanya malam hari", "Jam 21.00 sampai 08.00", settings.sleepNight) { value ->
                Prefs.update { it.copy(sleepNight = value) }
            }
            Note("Bisa salah kalau kamu masih bangun dan HP tergeletak di meja.")
        }
    }
}

@Composable
fun ListenPage() {
    val context = LocalContext.current
    val active by LiveListen.active.collectAsStateWithLifecycle()
    val real by LiveListen.real.collectAsStateWithLifecycle()
    var gain by remember { mutableIntStateOf(LiveListen.gain) }
    var stereo by remember { mutableStateOf(LiveListen.stereo) }
    var focus by remember { mutableStateOf(LiveListen.focus) }
    var strength by remember { mutableIntStateOf(LiveListen.strength) }
    val start = {
        if (!LiveListen.start(context.applicationContext)) {
            Toast.makeText(context, tr("TWS harus tersambung ke HP"), Toast.LENGTH_SHORT).show()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else openAppSettings(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { LiveListen.stop() }
    DisposableEffect(Unit) { onDispose { LiveListen.stop() } }
    Group("Mikrofon HP ke TWS", R.drawable.ic_mic) {
        ActionRow(
            if (active) "Mikrofon HP aktif" else "Dengar suara di dekat HP",
            "Tidak direkam, ada sedikit jeda suara",
            if (active) "Berhenti" else "Mulai",
        ) {
            when {
                active -> LiveListen.stop()
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED -> start()
                else -> permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        Choice("Penguatan", listOf(1 to "1x", 2 to "2x", 4 to "4x"), gain) { value ->
            gain = value
            LiveListen.gain = value
        }
        Choice("Suara", listOf(false to "Mono", true to "Stereo"), stereo) { value ->
            stereo = value
            LiveListen.stereo = value
            if (active) start()
        }
        if (stereo) {
            Note(
                when {
                    !active -> "Pegang HP mendatar supaya kiri dan kanan lebih terasa."
                    real == null -> "Mengecek mikrofon HP"
                    real == true -> "Stereo asli dari dua mikrofon HP."
                    else -> "HP ini hanya memberi satu suara, jadi stereo dibuat oleh aplikasi."
                },
            )
        }
    }
    Group("Fokus suara", R.drawable.ic_target) {
        Choice("Fokus", FocusMode.entries.map { it to it.label }, focus) { value ->
            focus = value
            LiveListen.focus = value
        }
        if (focus != FocusMode.NORMAL) {
            SliderRow("Kekuatan filter", strength, 10..100, 10, { "$it%" }) { value ->
                strength = value
                LiveListen.strength = value
            }
            Note(
                if (focus == FocusMode.VOICE) {
                    "Mengurangi kipas, AC, dan deru jalan. Tidak bisa memilih satu orang saja."
                } else {
                    "Meredam suara orang. Bunyi lain yang mirip bisa ikut berkurang."
                },
            )
        }
    }
    Note("Taruh HP di dekat sumber suara. Berhenti sendiri saat kamu keluar dari halaman ini.")
}

@Composable
fun AnnouncePage() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    val announcer = remember { Announcer(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { announcer.close() } }
    Group("Baterai", R.drawable.ic_battery) {
        SwitchRow("Saat tersambung", "Sebut baterai kiri, kanan, dan case", settings.announceConnect) { value ->
            Prefs.update { it.copy(announceConnect = value) }
        }
        if (settings.announceConnect) {
            OutlinedTextField(
                value = settings.connectText,
                onValueChange = { value -> Prefs.update { it.copy(connectText = value.take(80)) } },
                label = { Text(tr("Kalimat pembuka, boleh kosong")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        }
        SwitchRow("Saat baterai lemah", null, settings.announceLow) { value ->
            Prefs.update { it.copy(announceLow = value) }
        }
        ActionRow("Coba dengarkan", "Suara keluar dari TWS atau HP", "Putar", icon = R.drawable.ic_play) {
            announcer.say(Automation.greeting(settings.connectText, PodsRepository.state.value))
        }
    }
    Group("Notifikasi", R.drawable.ic_bell) {
        SwitchRow("Notifikasi aplikasi", "Hanya dari aplikasi yang dipilih", settings.announceApps) { value ->
            Prefs.update { it.copy(announceApps = value) }
        }
        if (settings.announceApps) {
            ActionRow("Aplikasi", tr("{0} dipilih", settings.announcePackages.size), "Pilih") { picking = true }
            SwitchRow("Bacakan isinya", "Kalau mati, hanya nama aplikasi", settings.announceContent) { value ->
                Prefs.update { it.copy(announceContent = value) }
            }
            SwitchRow("Hanya saat layar mati", null, settings.announceScreenOff) { value ->
                Prefs.update { it.copy(announceScreenOff = value) }
            }
        }
        SwitchRow("Panggilan masuk", "Suara saat ada telepon", settings.announceCalls) { value ->
            Prefs.update { it.copy(announceCalls = value) }
        }
        if (settings.announceApps || settings.announceCalls) NotificationAccessRow("Belum diizinkan")
    }
    if (picking) {
        AppPicker("Aplikasi yang dibacakan", settings.announcePackages, { name ->
            Prefs.update {
                val next = if (name in it.announcePackages) it.announcePackages - name else it.announcePackages + name
                it.copy(announcePackages = next)
            }
        }) { picking = false }
    }
}
