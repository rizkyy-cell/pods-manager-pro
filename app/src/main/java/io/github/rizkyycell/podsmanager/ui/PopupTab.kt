package io.github.rizkyycell.podsmanager.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.PopupMotion
import io.github.rizkyycell.podsmanager.data.PopupPosition
import io.github.rizkyycell.podsmanager.data.PopupRange
import io.github.rizkyycell.podsmanager.data.PopupSound
import io.github.rizkyycell.podsmanager.data.PopupStyle
import io.github.rizkyycell.podsmanager.data.PopupTitle
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.data.ThemeStore
import io.github.rizkyycell.podsmanager.service.Chime
import io.github.rizkyycell.podsmanager.service.PopupCard
import io.github.rizkyycell.podsmanager.service.PopupWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PopupTab() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    var overlay by remember { mutableStateOf(Access.overlay(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { overlay = Access.overlay(context) }
    val preview = rememberPopupPreview()

    PageTitle("Muncul", R.drawable.ic_popup, "Muncul saat TWS tersambung atau case dibuka")
    Box(Modifier.appear().spot(Spot.POPUP)) { PopupSample(settings) }
    Group("Utama", R.drawable.ic_popup) {
        SwitchRow("Popup baterai", "Muncul tiap case dibuka", settings.popup) { value ->
            Prefs.update { it.copy(popup = value) }
        }
        if (settings.popup && !overlay) {
            ActionRow("Izin tampil di atas aplikasi lain", "Diperlukan supaya popup bisa muncul", "Izinkan") {
                openOverlaySettings(context)
            }
        }
        if (overlay) ActionRow("Coba popup", "Lihat hasil pengaturanmu", "Tampilkan", onClick = preview)
        LinkRow("Popup tidak muncul?", "Cek dan perbaiki otomatis", R.drawable.ic_shield) { navigator.open(Page.CHECK) }
        LinkRow("Tema dan gambar", themeName(settings), R.drawable.ic_theme) { navigator.open(Page.THEMES) }
    }
    Group("Tampilan", R.drawable.ic_widget) {
        Choice("Gaya", PopupStyle.entries.map { it to it.label }, settings.popupStyle) { value ->
            Prefs.update { it.copy(popupStyle = value) }
        }
        Choice("Posisi", PopupPosition.entries.map { it to it.label }, settings.popupPosition) { value ->
            Prefs.update { it.copy(popupPosition = value) }
        }
        if (settings.popupStyle == PopupStyle.CARD) {
            Choice("Posisi judul", PopupTitle.entries.map { it to it.label }, settings.popupTitle) { value ->
                Prefs.update { it.copy(popupTitle = value) }
            }
        }
        Choice("Ukuran teks", listOf(85 to "Kecil", 100 to "Sedang", 120 to "Besar"), settings.popupText) { value ->
            Prefs.update { it.copy(popupText = value) }
        }
    }
    Group("Animasi dan suara", R.drawable.ic_spark) {
        Choice("Cara muncul", PopupMotion.entries.map { it to it.label }, settings.popupMotion) { value ->
            Prefs.update { it.copy(popupMotion = value) }
        }
        Choice("Suara", PopupSound.entries.map { it to it.label }, settings.popupSound) { value ->
            Prefs.update { it.copy(popupSound = value) }
            Chime.play(value)
        }
        SwitchRow("Getar", null, settings.popupVibrate) { value -> Prefs.update { it.copy(popupVibrate = value) } }
    }
    Group("Kapan muncul", R.drawable.ic_history) {
        LinkRow("Kalibrasi buka case", "Kalau popup jarang atau salah waktu muncul", R.drawable.ic_case) { navigator.open(Page.LID) }
        SwitchRow("Saat tersambung", "Kalau mati, hanya saat case dibuka", settings.popupConnect) { value ->
            Prefs.update { it.copy(popupConnect = value) }
        }
        SwitchRow("Di layar terkunci", "Hanya saat layar sedang menyala", settings.popupLocked) { value ->
            Prefs.update { it.copy(popupLocked = value) }
        }
        Chips(
            "Lama tampil",
            listOf(3, 5, 10, 15, 20).map { it to seconds(it) } + (0 to "Tetap"),
            settings.popupSeconds,
        ) { value -> Prefs.update { it.copy(popupSeconds = value) } }
    }
    Advanced {
        SwitchRow("Saat layar miring", "Matikan supaya tidak menutupi game", settings.popupLandscape) { value ->
            Prefs.update { it.copy(popupLandscape = value) }
        }
        Choice(
            "Jeda antar popup",
            listOf(3, 5, 10, 30).map { it to seconds(it) } + (60 to minutes(1)),
            settings.popupCooldown,
        ) { value -> Prefs.update { it.copy(popupCooldown = value) } }
        Choice("Jarak TWS ke HP", PopupRange.entries.map { it to it.label }, settings.popupRange) { value ->
            Prefs.update { it.copy(popupRange = value) }
        }
    }
    Note("Geser popup ke bawah, ketuk popupnya, atau ketuk X untuk menutup.")
}

private fun themeName(settings: Settings): String =
    (ThemeStore.builtIn + ThemeStore.custom(settings)).firstOrNull { it.id == settings.popupTheme }?.name ?: "Kustom"

@Composable
fun rememberPopupPreview(): () -> Unit {
    val context = LocalContext.current
    val popup = remember { PopupWindow(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { popup.hide() } }
    return {
        val state = PodsRepository.state.value
        popup.show(if (state.ready) state else popupSample, Prefs.settings.value)
    }
}

@Composable
fun PopupSample(settings: Settings) {
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val shown = if (state.hasPods || state.wired) state.looks() else popupSample
    val look = settings.copy(popup = true, popupSeconds = 0, popupCooldown = 0, eqBands = emptyList(), popupVibrate = false)
    val animate = remember(look) { booleanArrayOf(true) }
    key(look, shown) {
        AndroidView(
            { PopupCard(it, shown, look).apply { if (animate[0]) start() else settle(); animate[0] = false } },
            Modifier.fillMaxWidth(),
            onRelease = { it.release() },
        )
    }
}

private fun PodsState.looks(): PodsState = copy(
    rssi = null,
    updatedAt = null,
    caseSeenAt = null,
    model = null,
    earSeen = false,
    left = PodLevel(left.percent, left.charging),
    right = PodLevel(right.percent, right.charging),
    case = PodLevel(case.percent, case.charging),
)

@Composable
fun rememberMediaPicker(slot: MediaSlot, ratio: Float? = null, tidy: Boolean = false, onDone: () -> Unit): (video: Boolean) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cropping by remember { mutableStateOf<Bitmap?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val image = if (ratio == null) null else withContext(Dispatchers.IO) {
                    if (MediaFiles.moving(context, uri)) null else MediaFiles.photo(context, uri, if (tidy) 1_000 else 1_600)
                }
                if (image != null) {
                    cropping = image
                    return@launch
                }
                val error = save(context.applicationContext, uri, slot)
                if (error == null) onDone() else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            }
        }
    }
    val image = cropping
    if (image != null && ratio != null) {
        val done = { result: Bitmap ->
            cropping = null
            scope.launch {
                withContext(Dispatchers.IO) { MediaFiles.store(context, result, MediaFiles.file(context, slot)) }
                onDone()
            }
            Unit
        }
        if (tidy) {
            Studio(image, ratio, { cropping = null }, done)
        } else {
            CropDialog(image, ratio, { cropping = null }, onDone = done)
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
        ?.let { it.message ?: tr("File tidak bisa dipakai") }
}

val popupColors = listOf(
    0xFF1C1C20.toInt() to "Hitam",
    0xFF6B6B74.toInt() to "Abu-abu",
    0xFFF2F2F5.toInt() to "Putih",
    0xFF2B3A52.toInt() to "Biru",
    0xFF2F4A3F.toInt() to "Hijau",
    0xFF5A3440.toInt() to "Merah",
    0xFF6A5638.toInt() to "Emas",
)

val popupSample = PodsState(
    connected = true,
    deviceName = "TWS",
    left = PodLevel(80),
    right = PodLevel(20),
    case = PodLevel(60, charging = true),
)
