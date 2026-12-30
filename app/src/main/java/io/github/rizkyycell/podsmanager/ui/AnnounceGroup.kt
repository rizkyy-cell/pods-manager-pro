package io.github.rizkyycell.podsmanager.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings

private fun granted(context: Context) =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

@Composable
fun AnnounceGroup(settings: Settings) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(granted(context)) }
    var picking by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { access = granted(context) }
    Group("Bacakan notifikasi") {
        SwitchRow("Notifikasi aplikasi", "Hanya menyebut nama aplikasi, isinya tidak", settings.announceApps) { value ->
            Prefs.update { it.copy(announceApps = value) }
        }
        SwitchRow("Panggilan masuk", "Suara saat ada telepon", settings.announceCalls) { value ->
            Prefs.update { it.copy(announceCalls = value) }
        }
        if (settings.announceApps) {
            ActionRow("Aplikasi yang dibacakan", "${settings.announcePackages.size} dipilih", "Pilih") {
                picking = true
            }
            SwitchRow("Hanya saat layar mati", null, settings.announceScreenOff) { value ->
                Prefs.update { it.copy(announceScreenOff = value) }
            }
        }
        if ((settings.announceApps || settings.announceCalls) && !access) {
            ActionRow("Akses notifikasi", "Belum diizinkan", "Izinkan") {
                runCatching { context.startActivity(Intent(ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }
        }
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
