package io.github.rizkyycell.podsmanager.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.LastPlace
import io.github.rizkyycell.podsmanager.data.Place
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.Chime
import io.github.rizkyycell.podsmanager.service.FindSide
import io.github.rizkyycell.podsmanager.service.FindSound
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun FindTab() {
    val navigator = LocalNavigator.current
    PageTitle("Cari TWS", R.drawable.ic_find, "Sinyal, bunyi, dan lokasi terakhir")
    SignalCard()
    Group(null) {
        LinkRow("Earbud terdekat", "Lihat perangkat di sekitar dan baterainya", R.drawable.ic_find) { navigator.open(Page.NEARBY) }
    }
    SoundGroup()
    PlaceGroup()
    Note("Titik lokasi adalah posisi HP saat TWS terakhir tersambung, bukan posisi TWS langsung.")
}

@Composable
private fun SignalCard() {
    val palette = LocalPalette.current
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val rssi = state.rssi
    val strength by animateFloatAsState(if (rssi == null) 0f else ((rssi + 95) / 50f).coerceIn(0.04f, 1f), tween(500), label = "sinyal")
    val wave = rememberInfiniteTransition(label = "radar")
    val phase by wave.animateFloat(0f, 1f, infiniteRepeatable(tween(2_600, easing = LinearEasing)), label = "gelombang")
    Group("Kekuatan sinyal", R.drawable.ic_chart) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    repeat(3) { index ->
                        val part = (phase + index / 3f) % 1f
                        val alpha = if (rssi == null) 0.08f else (1f - part) * 0.5f
                        drawCircle(palette.text.copy(alpha = alpha), size.minDimension / 2 * part, style = Stroke(1.5.dp.toPx()))
                    }
                }
                ArtImage(ArtKind.BUD, settings.art, Modifier.size(74.dp, 94.dp))
            }
            Text(tr(distance(rssi)), color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(
                tr(if (rssi == null) "Buka aplikasi ini di dekat TWS yang tersambung" else "Jalan pelan, bar penuh berarti makin dekat"),
                color = palette.muted,
                fontSize = 13.sp,
            )
            Box(
                Modifier.padding(top = 14.dp).fillMaxWidth().height(10.dp).clip(CircleShape).background(palette.divider),
            ) { Box(Modifier.fillMaxWidth(strength).fillMaxHeight().clip(CircleShape).background(palette.accent)) }
        }
    }
}

@Composable
private fun SoundGroup() {
    val context = LocalContext.current
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val playing by FindSound.playing.collectAsStateWithLifecycle()
    var side by remember { mutableStateOf(FindSide.BOTH) }
    var warned by remember { mutableStateOf(false) }
    Group("Bunyikan", R.drawable.ic_sound) {
        Choice("Sisi", FindSide.entries.map { it to it.label }, side) { value ->
            side = value
            if (playing) FindSound.start(context, value)
        }
        when {
            playing -> ActionRow("Sedang berbunyi", "Berhenti sendiri setelah 1 menit", "Hentikan") { FindSound.stop() }
            warned -> ActionRow("Lepas TWS dari telinga dulu", "Suaranya makin lama makin keras", "Sudah, bunyikan") {
                warned = false
                if (!FindSound.start(context, side)) {
                    Toast.makeText(context, tr("TWS harus tersambung ke HP"), Toast.LENGTH_SHORT).show()
                }
            }
            else -> ActionRow("Bunyikan TWS", "Hanya saat tersambung dan di luar case", "Bunyikan", state.connected) {
                warned = true
            }
        }
        ActionRow("Bunyikan HP", "Coba nada yang dipakai tombol TWS", "Coba", icon = R.drawable.ic_device) { Chime.ringPhone(context) }
    }
}

@Composable
private fun PlaceGroup() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val place by LastPlace.state.collectAsStateWithLifecycle()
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
    Group("Lokasi terakhir", R.drawable.ic_location) {
        SwitchRow("Simpan lokasi", "Saat TWS tersambung dan terputus", settings.savePlace) { value ->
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
        if (settings.savePlace && located) {
            ActionRow("Simpan sekarang", "Pakai posisi HP saat ini", "Simpan") {
                LastPlace.capture(context, state.shownName ?: "TWS")
            }
        }
        place?.let { last ->
            val time = SimpleDateFormat("d MMM, HH.mm", Languages.locale).format(Date(last.time))
            ActionRow("Terakhir di sini", tr("{0} · akurasi {1} m", time, last.accuracy), "Buka peta") { openMap(context, last) }
            ActionRow("Hapus lokasi", "Hanya tersimpan di HP ini", "Hapus") { LastPlace.clear() }
        }
    }
}

val locationPermissions = arrayOf(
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
        Toast.makeText(context, tr("Tidak ada aplikasi peta"), Toast.LENGTH_SHORT).show()
    }
}
