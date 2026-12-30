package io.github.rizkyycell.podsmanager.ui

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.CrashLog
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.system.BatteryTile
import io.github.rizkyycell.podsmanager.system.CameraTile
import io.github.rizkyycell.podsmanager.system.NoiseTile
import io.github.rizkyycell.podsmanager.system.Pin
import io.github.rizkyycell.podsmanager.system.SmallWidget
import io.github.rizkyycell.podsmanager.system.StripWidget
import io.github.rizkyycell.podsmanager.system.WideWidget
import io.github.rizkyycell.podsmanager.update.UpdateState
import io.github.rizkyycell.podsmanager.update.Updater

@Composable
fun SettingsTab() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val update by Updater.state.collectAsStateWithLifecycle()
    val log by PodsRepository.log.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val paired = remember(refresh) { Access.pairedAudio(context) }
    val bluetoothReady = remember(refresh) { Access.bluetooth(context) }
    val notificationReady = remember(refresh) { Access.notifications(context) }
    val overlayReady = remember(refresh) { Access.overlay(context) }
    val backgroundReady = remember(refresh) { Access.background(context) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refresh++
        PodsService.sync(context)
        if (result.values.any { !it }) openAppSettings(context)
    }

    PageTitle("Pengaturan")
    Group("Perangkat") {
        SwitchRow("Pantau baterai", "Tetap membaca saat aplikasi ditutup", settings.monitor) { value ->
            Prefs.update { it.copy(monitor = value) }
            PodsService.sync(context)
        }
        SwitchRow("Persen di ikon notifikasi", "Angka baterai terendah di status bar", settings.statusPercent) { value ->
            Prefs.update { it.copy(statusPercent = value) }
        }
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
        DeviceRow("Otomatis", settings.deviceAddress == null) {
            Prefs.update { it.copy(deviceAddress = null) }
        }
        paired.forEach { (address, name) ->
            DeviceRow(name, settings.deviceAddress == address) {
                Prefs.update { it.copy(deviceAddress = address) }
            }
        }
    }
    if (!(bluetoothReady && notificationReady && overlayReady && backgroundReady)) {
        Group("Izin yang belum aktif") {
            if (!bluetoothReady) {
                ActionRow("Bluetooth", "Membaca baterai TWS", "Izinkan") {
                    launcher.launch(Access.bluetoothPermissions)
                }
            }
            if (!notificationReady && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ActionRow("Notifikasi", "Menampilkan baterai di panel atas", "Izinkan") {
                    launcher.launch(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS))
                }
            }
            if (!overlayReady) {
                ActionRow("Tampil di atas aplikasi lain", "Untuk popup baterai", "Izinkan") {
                    openOverlaySettings(context)
                }
            }
            if (!backgroundReady) {
                ActionRow("Berjalan di latar", "Supaya tidak dimatikan sistem", "Izinkan") {
                    openBatterySettings(context)
                }
            }
        }
    }
    ShortcutGroup(settings)
    Group("Versi dan update") {
        val busy = update is UpdateState.Checking || update is UpdateState.Downloading
        ActionRow("Versi ${BuildConfig.VERSION_NAME}", updateText(update), "Cek update", enabled = !busy) {
            Updater.check(manual = true)
        }
    }
    Group("Diagnosa") {
        ActionRow("Catatan sinyal", "Salin lalu kirim kalau baterai tidak terbaca", "Salin", enabled = log.isNotEmpty() || CrashLog.read() != null) {
            copyLog(context, log)
        }
        Text(
            if (log.isEmpty()) "Belum ada sinyal" else log.take(6).joinToString("\n"),
            color = palette.muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
    Text("Made by JR乂REZKYY", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
}

@Composable
private fun ShortcutGroup(settings: Settings) {
    val context = LocalContext.current
    val manager = remember { AppWidgetManager.getInstance(context) }
    Group("Pintasan") {
        if (manager?.isRequestPinAppWidgetSupported == true) {
            ActionRow("Widget lebar", "Kiri, kanan, dan case di layar utama", "Pasang") {
                manager.requestPinAppWidget(ComponentName(context, WideWidget::class.java), null, null)
            }
            ActionRow("Widget strip", "Satu baris kiri, kanan, case", "Pasang") {
                manager.requestPinAppWidget(ComponentName(context, StripWidget::class.java), null, null)
            }
            ActionRow("Widget kecil", "Satu angka baterai di layar utama", "Pasang") {
                manager.requestPinAppWidget(ComponentName(context, SmallWidget::class.java), null, null)
            }
        } else {
            Note("Pasang widget lewat tekan lama di layar utama.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActionRow("Tombol baterai", "Untuk Control Center", "Pasang") {
                Pin.tile(context, BatteryTile::class.java, "Baterai TWS", R.drawable.ic_buds)
            }
            ActionRow("Tombol kamera", "Untuk Control Center", "Pasang") {
                Pin.tile(context, CameraTile::class.java, "Kamera TWS", R.drawable.ic_camera)
            }
            if (settings.directLink) {
                ActionRow("Tombol mode ANC", "Untuk Control Center", "Pasang") {
                    Pin.tile(context, NoiseTile::class.java, "Mode suara TWS", R.drawable.ic_control)
                }
            }
        } else {
            Note("Tombol Control Center bisa ditambah lewat mode edit panel atas.")
        }
    }
}

@Composable
private fun DeviceRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 10.dp),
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

private fun copyLog(context: Context, log: List<String>) {
    val state = PodsRepository.state.value
    val crash = CrashLog.read()?.let { listOf("Crash terakhir:", it) }.orEmpty()
    val header = listOf(
        "Pods Manager Pro ${BuildConfig.VERSION_NAME}",
        "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
        "TWS ${state.deviceName}, model ${state.model?.let { "0x%04X".format(it) }}",
        state.summary(),
        "Status dipakai pernah terbaca: ${if (state.earSeen) "ya" else "tidak"}",
    )
    val clip = ClipData.newPlainText("Diagnosa", (header + log + crash).joinToString("\n"))
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Tersalin", Toast.LENGTH_SHORT).show()
    }
}
