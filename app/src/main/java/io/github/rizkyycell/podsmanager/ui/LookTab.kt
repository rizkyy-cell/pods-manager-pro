package io.github.rizkyycell.podsmanager.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.data.Accent
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.PopupBackground
import io.github.rizkyycell.podsmanager.data.PopupPosition
import io.github.rizkyycell.podsmanager.data.PopupRange
import io.github.rizkyycell.podsmanager.data.PopupStyle
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.service.PopupWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val preview = {
        val state = PodsRepository.state.value
        popup.show(if (state.hasData) state else sample, Prefs.settings.value)
    }

    PageTitle("Tampilan")
    Group("Tema") {
        Choice("Mode warna", ThemeMode.entries.map { it to it.label }, settings.theme) { value ->
            Prefs.update { it.copy(theme = value) }
        }
        Choice("Warna aksen", Accent.entries.map { it to it.label }, settings.accent) { value ->
            Prefs.update { it.copy(accent = value) }
        }
    }
    Group("Popup") {
        SwitchRow("Popup baterai", "Muncul sekali saat TWS tersambung atau case dibuka", settings.popup) { value ->
            Prefs.update { it.copy(popup = value) }
        }
        if (settings.popup && !overlay) {
            ActionRow("Izin tampil di atas aplikasi lain", "Diperlukan supaya popup bisa muncul", "Izinkan") {
                openOverlaySettings(context)
            }
        }
        if (settings.popup && overlay) {
            ActionRow("Coba popup", "Lihat hasil pengaturanmu", "Tampilkan", onClick = preview)
            Choice("Gaya", PopupStyle.entries.map { it to it.label }, settings.popupStyle) { value ->
                Prefs.update { it.copy(popupStyle = value) }
            }
            Choice("Posisi", PopupPosition.entries.map { it to it.label }, settings.popupPosition) { value ->
                Prefs.update { it.copy(popupPosition = value) }
            }
            Choice("Lama tampil", listOf(3 to "3 dtk", 5 to "5 dtk", 10 to "10 dtk", 0 to "Tetap"), settings.popupSeconds) { value ->
                Prefs.update { it.copy(popupSeconds = value) }
            }
            Choice(
                "Jeda antar popup",
                listOf(10 to "10 dtk", 30 to "30 dtk", 60 to "1 mnt", 300 to "5 mnt"),
                settings.popupCooldown,
            ) { value -> Prefs.update { it.copy(popupCooldown = value) } }
            Choice("Jarak TWS ke HP", PopupRange.entries.map { it to it.label }, settings.popupRange) { value ->
                Prefs.update { it.copy(popupRange = value) }
            }
            SwitchRow("Getar saat popup muncul", null, settings.popupVibrate) { value ->
                Prefs.update { it.copy(popupVibrate = value) }
            }
            SwitchRow("Tampil saat layar miring", "Matikan supaya tidak menutupi game", settings.popupLandscape) { value ->
                Prefs.update { it.copy(popupLandscape = value) }
            }
        }
    }
    if (settings.popup && overlay) BackgroundGroup(settings, preview)
    PhotoGroup(settings)
}

@Composable
private fun BackgroundGroup(settings: Settings, preview: () -> Unit) {
    val context = LocalContext.current
    val slot = if (settings.popupBackground == PopupBackground.VIDEO) MediaSlot.VIDEO else MediaSlot.IMAGE
    val picker = rememberMediaPicker(slot) {
        Prefs.update { it.copy(mediaVersion = it.mediaVersion + 1) }
        preview()
    }
    Group("Latar popup") {
        Choice("Jenis", PopupBackground.entries.map { it to it.label }, settings.popupBackground) { value ->
            Prefs.update { it.copy(popupBackground = value) }
        }
        when (settings.popupBackground) {
            PopupBackground.GLASS -> Note("Kaca blur yang mengikuti tema aplikasi.")
            PopupBackground.COLOR -> {
                Swatches("Warna awal", popupColors, settings.popupColorStart) { value ->
                    Prefs.update { it.copy(popupColorStart = value) }
                }
                Swatches("Warna akhir", popupColors, settings.popupColorEnd) { value ->
                    Prefs.update { it.copy(popupColorEnd = value) }
                }
                Note("Pilih dua warna berbeda untuk gradasi, atau sama untuk warna polos.")
            }
            PopupBackground.IMAGE, PopupBackground.VIDEO -> {
                val image = settings.popupBackground == PopupBackground.IMAGE
                val ready = remember(slot, settings.mediaVersion) { MediaFiles.exists(context, slot) }
                ActionRow(
                    if (image) "Foto atau GIF" else "Video",
                    if (ready) "Sudah dipilih" else "Belum dipilih, maksimal 60 MB",
                    if (ready) "Ganti" else "Pilih",
                ) { picker(!image) }
                SliderRow("Gelapkan latar", settings.popupDim, 0..90, 10, { "$it%" }) { value ->
                    Prefs.update { it.copy(popupDim = value) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SliderRow("Blur latar", settings.popupBlur, 0..24, 4, { if (it == 0) "Mati" else "$it" }) { value ->
                        Prefs.update { it.copy(popupBlur = value) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoGroup(settings: Settings) {
    val context = LocalContext.current
    val picker = rememberMediaPicker(MediaSlot.PODS) {
        Prefs.update { it.copy(podsPhoto = true, mediaVersion = it.mediaVersion + 1) }
    }
    Group("Foto TWS") {
        PodsPhoto(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(150.dp))
        ActionRow(
            "Foto TWS kamu",
            "Tampil di Beranda dan popup kartu",
            if (settings.podsPhoto) "Ganti" else "Pilih",
        ) { picker(false) }
        if (settings.podsPhoto) {
            ActionRow("Hapus foto", null, "Hapus") {
                MediaFiles.remove(context, MediaSlot.PODS)
                Prefs.update { it.copy(podsPhoto = false, mediaVersion = it.mediaVersion + 1) }
            }
        }
    }
}

@Composable
fun PodsPhoto(modifier: Modifier) {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val photo by produceState<ImageBitmap?>(null, settings.podsPhoto, settings.mediaVersion) {
        value = if (!settings.podsPhoto) null else withContext(Dispatchers.IO) {
            MediaFiles.bitmap(MediaFiles.file(context, MediaSlot.PODS), 800)?.asImageBitmap()
        }
    }
    photo?.let {
        Image(it, "Foto TWS", modifier.clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun rememberMediaPicker(slot: MediaSlot, onDone: () -> Unit): (video: Boolean) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val error = save(context.applicationContext, uri, slot)
                if (error == null) onDone() else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            }
        }
    }
    return { video ->
        val type = if (video) {
            ActivityResultContracts.PickVisualMedia.VideoOnly
        } else {
            ActivityResultContracts.PickVisualMedia.ImageOnly
        }
        launcher.launch(PickVisualMediaRequest(type))
    }
}

private suspend fun save(context: Context, uri: Uri, slot: MediaSlot): String? = withContext(Dispatchers.IO) {
    runCatching { MediaFiles.import(context, uri, slot) }
        .exceptionOrNull()
        ?.let { it.message ?: "File tidak bisa dipakai" }
}

private val popupColors = listOf(
    0xFF1C1C20.toInt() to "Hitam",
    0xFF6B6B74.toInt() to "Abu-abu",
    0xFFF2F2F5.toInt() to "Putih",
    0xFF2B3A52.toInt() to "Biru",
    0xFF2F4A3F.toInt() to "Hijau",
    0xFF5A3440.toInt() to "Merah",
    0xFF6A5638.toInt() to "Emas",
)

private val sample = PodsState(
    connected = true,
    deviceName = "Contoh TWS",
    left = PodLevel(80),
    right = PodLevel(70),
    case = PodLevel(40, charging = true),
)
