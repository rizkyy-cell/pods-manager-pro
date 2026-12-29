package io.github.rizkyycell.podsmanager.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.service.PopupWindow

@Composable
fun PageTitle(value: String) {
    Text(value, color = LocalPalette.current.text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun LookTab() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    var overlay by remember { mutableStateOf(Access.overlay(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { overlay = Access.overlay(context) }
    val popup = remember { PopupWindow(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { popup.hide() } }

    PageTitle("Tampilan")
    Group("Tema") {
        Choice("Mode warna", ThemeMode.entries.map { it to it.label }, settings.theme) { value ->
            Prefs.update { it.copy(theme = value) }
        }
    }
    Group("Popup") {
        SwitchRow("Popup baterai", "Muncul sekali saat TWS tersambung", settings.popup) { value ->
            Prefs.update { it.copy(popup = value) }
        }
        if (settings.popup) {
            if (overlay) {
                Choice("Lama tampil", listOf(3, 5, 10).map { it to "$it dtk" }, settings.popupSeconds) { value ->
                    Prefs.update { it.copy(popupSeconds = value) }
                }
                Choice(
                    "Jeda antar popup",
                    listOf(10 to "10 dtk", 30 to "30 dtk", 60 to "1 mnt", 300 to "5 mnt"),
                    settings.popupCooldown,
                ) { value -> Prefs.update { it.copy(popupCooldown = value) } }
                ActionRow("Coba popup", "Lihat contoh tampilannya", "Tampilkan") {
                    val state = PodsRepository.state.value
                    popup.show(if (state.hasData) state else sample, Prefs.settings.value)
                }
            } else {
                ActionRow("Izin tampil di atas aplikasi lain", "Diperlukan supaya popup bisa muncul", "Izinkan") {
                    openOverlaySettings(context)
                }
            }
        }
    }
}

private val sample = PodsState(
    connected = true,
    deviceName = "Contoh TWS",
    left = PodLevel(80),
    right = PodLevel(70),
    case = PodLevel(40, charging = true),
)
