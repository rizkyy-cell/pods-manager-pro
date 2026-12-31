package io.github.rizkyycell.podsmanager.ui

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.Apps
import io.github.rizkyycell.podsmanager.data.ConnectMusic
import io.github.rizkyycell.podsmanager.data.Prefs

@Composable
fun ConnectPage() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val manager = remember { context.getSystemService(NotificationManager::class.java) }
    var quiet by remember { mutableStateOf(manager.isNotificationPolicyAccessGranted) }
    var overlay by remember { mutableStateOf(Access.overlay(context)) }
    var picking by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        quiet = manager.isNotificationPolicyAccessGranted
        overlay = Access.overlay(context)
    }
    Group("Musik", R.drawable.ic_music) {
        Choice("Musik saat tersambung", ConnectMusic.entries.map { it to it.label }, settings.connectMusic) { value ->
            Prefs.update { it.copy(connectMusic = value) }
        }
        when (settings.connectMusic) {
            ConnectMusic.OFF -> Note("Mengikuti bawaan HP dan aplikasi musik.")
            ConnectMusic.BLOCK -> {
                Choice("Cegah selama", listOf(3, 5, 10).map { it to seconds(it) }, settings.guardSeconds) { value ->
                    Prefs.update { it.copy(guardSeconds = value) }
                }
                Note("Kalau musik menyala sendiri saat TWS tersambung atau keluar dari case, langsung dijeda. Bisa sempat bunyi sekejap.")
            }
            ConnectMusic.PLAY -> Note("Melanjutkan lagu terakhir begitu tersambung.")
        }
        Choice(
            "Batasi volume",
            listOf(0 to "Mati", 30 to "30%", 50 to "50%", 70 to "70%"),
            settings.connectVolume,
        ) { value -> Prefs.update { it.copy(connectVolume = value) } }
    }
    Group("Notifikasi dan suara", R.drawable.ic_bell) {
        SwitchRow("Bisukan notifikasi", "Memakai mode Jangan Ganggu sampai terputus", settings.connectQuiet) { value ->
            Prefs.update { it.copy(connectQuiet = value) }
        }
        if (settings.connectQuiet && !quiet) {
            ActionRow("Izin Jangan Ganggu", "Diperlukan untuk membisukan notifikasi", "Izinkan", icon = R.drawable.ic_shield) {
                runCatching { context.startActivity(Intent(ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            }
        }
        SwitchRow("Tampilkan popup", null, settings.popupConnect) { value -> Prefs.update { it.copy(popupConnect = value) } }
        SwitchRow("Bacakan baterai", null, settings.announceConnect) { value -> Prefs.update { it.copy(announceConnect = value) } }
        SwitchRow("Kirim notifikasi baterai", null, settings.connectNotice) { value -> Prefs.update { it.copy(connectNotice = value) } }
    }
    Group("Aplikasi", R.drawable.ic_play) {
        val app = settings.connectApp
        ActionRow(
            "Buka aplikasi",
            app?.let { remember(it) { Apps.label(context, it) } } ?: "Tidak ada",
            if (app == null) "Pilih" else "Hapus",
        ) {
            if (app == null) picking = true else Prefs.update { it.copy(connectApp = null) }
        }
        if (app != null && !overlay) {
            ActionRow("Izin tampil di atas aplikasi lain", "Diperlukan untuk membuka aplikasi", "Izinkan") {
                openOverlaySettings(context)
            }
        }
    }
    Note("Berlaku juga untuk headphone, headset Bluetooth, dan headset kabel.")
    if (picking) {
        AppPicker("Pilih aplikasi", emptySet(), { name ->
            Prefs.update { it.copy(connectApp = name) }
            picking = false
        }) { picking = false }
    }
}
