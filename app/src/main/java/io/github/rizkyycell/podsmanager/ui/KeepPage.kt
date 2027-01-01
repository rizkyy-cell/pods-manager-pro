package io.github.rizkyycell.podsmanager.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.service.Revive

@Composable
fun KeepPage() {
    val context = LocalContext.current
    val killed by Revive.killed.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val free = remember(refresh) { Access.background(context) }
    if (killed) {
        Group(null) {
            ActionRow("HP sempat mematikan aplikasi", "Ikuti langkah di bawah, lalu tandai selesai", "Selesai", icon = R.drawable.ic_shield) {
                Revive.forget(context)
            }
        }
    }
    Group("Langkah", R.drawable.ic_check) {
        ActionRow(
            "Tanpa batasan baterai",
            "Supaya sistem tidak menghentikan pemantauan",
            if (free) "Aktif" else "Izinkan",
            enabled = !free,
            icon = R.drawable.ic_battery,
        ) { openBatterySettings(context) }
        if (AutoStart.needed) {
            ActionRow("Mulai otomatis", AutoStart.guide, "Buka", icon = R.drawable.ic_automatic) { AutoStart.open(context) }
        }
        ActionRow(
            "Aktivitas latar",
            "Di info aplikasi, buka Baterai, lalu izinkan aktivitas latar",
            "Buka",
            icon = R.drawable.ic_settings,
        ) { openAppSettings(context) }
        InfoRow("Kunci di aplikasi terbaru", "Tekan lama kartunya")
    }
    Note("Setelah digeser dari aplikasi terbaru, pemantauan mencoba hidup lagi sendiri, juga saat TWS tersambung.")
    Note("Kalau HP menghentikan paksa aplikasi ini, hanya membuka aplikasi yang bisa menghidupkannya lagi.")
}
