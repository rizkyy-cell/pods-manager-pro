package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.core.HistoryMath
import io.github.rizkyycell.podsmanager.core.HistorySide
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.HistoryStore
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.PodsService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun HomeTab() {
    val palette = LocalPalette.current
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(R.drawable.ic_buds, 46)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                state.shownName ?: "Belum ada TWS",
                color = palette.text,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(caption(state), color = palette.muted, fontSize = 13.sp)
        }
        Text(
            if (state.connected) "Tersambung" else "Terputus",
            color = if (state.connected) palette.accent else palette.muted,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.glass)
                .border(1.dp, palette.line, CircleShape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
    SetupCard()
    BatteryCard(state)
    PlayerCard()
    Shortcuts()
    HistoryPreview(state)
}

@Composable
private fun SetupCard() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val ready = remember(refresh) { Access.bluetooth(context) }
    val overlay = remember(refresh) { Access.overlay(context) }
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    when {
        !ready -> Group(null) {
            LinkRow("Izin Bluetooth belum aktif", "Diperlukan untuk membaca baterai", R.drawable.ic_shield) {
                navigator.open(Page.PERMISSIONS)
            }
        }
        !settings.monitor -> Group(null) {
            ActionRow("Pemantauan mati", "Baterai tidak diperbarui", "Nyalakan") {
                Prefs.update { it.copy(monitor = true) }
                PodsService.sync(context)
            }
        }
        settings.popup && !overlay -> Group(null) {
            LinkRow("Popup belum bisa muncul", "Izinkan tampil di atas aplikasi lain", R.drawable.ic_popup) {
                navigator.open(Page.PERMISSIONS)
            }
        }
    }
}

@Composable
private fun BatteryCard(state: PodsState) {
    val palette = LocalPalette.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val samples by HistoryStore.samples.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(30.dp)
    val float = rememberInfiniteTransition(label = "apung")
    val lift = float.animateFloat(
        -3f,
        3f,
        infiniteRepeatable(tween(2_200, easing = LinearEasing), RepeatMode.Reverse),
        label = "naik",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.glass)
            .border(1.dp, palette.line, shape)
            .padding(horizontal = 14.dp, vertical = 20.dp),
    ) {
        if (settings.podsPhoto) PodsPhoto(Modifier.fillMaxWidth().padding(bottom = 16.dp).height(170.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (state.hasPods || state.single == null) {
                BatteryCell("Kiri", state.left, position(state.left, state.earSeen), Modifier.weight(1f)) {
                    if (!settings.podsPhoto) ArtImage(ArtKind.BUD, settings.art, it.graphicsLayer { translationY = lift.value * density })
                }
                BatteryCell("Kanan", state.right, position(state.right, state.earSeen), Modifier.weight(1f)) {
                    if (!settings.podsPhoto) ArtImage(ArtKind.BUD, settings.art, it.graphicsLayer { translationY = -lift.value * density }, mirror = true)
                }
                BatteryCell(caseLabel(state), state.case, casePower(state.case), Modifier.weight(1.3f)) {
                    if (!settings.podsPhoto) OpeningCase(settings.art, state.connected, it)
                }
            } else {
                BatteryCell("Baterai", PodLevel(state.single), "Kiri, kanan, dan case tidak dikirim", Modifier.weight(1f)) {
                    if (!settings.podsPhoto) ArtImage(ArtKind.CASE, settings.art, it)
                }
            }
        }
        val left = HistoryMath.minutesLeft(samples, state.left.percent, HistorySide.LEFT)
        val right = HistoryMath.minutesLeft(samples, state.right.percent, HistorySide.RIGHT)
        val remaining = listOfNotNull(left, right).minOrNull()
        if (remaining != null && state.connected) {
            Text(
                "Sekitar ${duration(remaining)} lagi",
                color = palette.muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun BatteryCell(
    name: String,
    level: PodLevel,
    detail: String,
    modifier: Modifier,
    picture: @Composable (Modifier) -> Unit,
) {
    val palette = LocalPalette.current
    val shown by animateIntAsState(level.percent ?: 0, tween(900), label = "angka")
    val tone = toneColor(level)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        picture(Modifier.fillMaxWidth().height(118.dp))
        BatteryIcon(level, Modifier.padding(top = 14.dp).size(40.dp, 19.dp))
        Text(
            if (level.percent == null) "–" else "$shown%",
            color = if (tone == palette.accent) palette.text else tone,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(name, color = palette.text, fontSize = 13.sp, maxLines = 1)
        Text(detail, color = palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Shortcuts() {
    val navigator = LocalNavigator.current
    val items = listOf(
        Shortcut("Tema popup", "Gambar dan animasi", R.drawable.ic_theme) { navigator.open(Page.THEMES) },
        Shortcut("Widget", "Baterai di layar utama", R.drawable.ic_widget) { navigator.open(Page.WIDGETS) },
        Shortcut("Equalizer", "10 band dan pustaka", R.drawable.ic_eq) { navigator.open(Page.EQUALIZER) },
        Shortcut("Tombol TWS", "Ubah fungsi tekan", R.drawable.ic_button) { navigator.open(Page.BUTTONS) },
        Shortcut("Cari TWS", "Sinyal, bunyi, lokasi", R.drawable.ic_find) { navigator.show(Tab.FIND) },
        Shortcut("Bacakan", "Notifikasi dan baterai", R.drawable.ic_speak) { navigator.open(Page.ANNOUNCE) },
        Shortcut("Suara latar", "Fokus dan tidur", R.drawable.ic_moon) { navigator.open(Page.AMBIENT) },
        Shortcut("Notifikasi", "Gaya dan ikon status", R.drawable.ic_bell) { navigator.open(Page.NOTICE) },
    )
    Section("Pintasan", R.drawable.ic_spark) {
        items.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { FeatureCard(it.title, it.detail, it.icon, Modifier.weight(1f), it.onClick) }
            }
        }
    }
}

private class Shortcut(val title: String, val detail: String, val icon: Int, val onClick: () -> Unit)

@Composable
private fun HistoryPreview(state: PodsState) {
    val navigator = LocalNavigator.current
    val samples by HistoryStore.samples.collectAsStateWithLifecycle()
    if (samples.isEmpty()) return
    Group("Riwayat 24 jam", R.drawable.ic_history) {
        BatteryChart(samples, 24, null, Modifier.padding(vertical = 10.dp))
        LinkRow("Lihat riwayat lengkap", "Per earbud dan case", R.drawable.ic_chart) { navigator.open(Page.HISTORY) }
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

fun duration(minutes: Int): String = when {
    minutes >= 60 -> "${minutes / 60} jam ${minutes % 60} mnt"
    else -> "$minutes mnt"
}

private fun casePower(level: PodLevel): String = when {
    level.charging && level.percent == 100 -> "Penuh, dicolok"
    level.charging -> "Mengisi daya"
    else -> "Tidak dicolok"
}

private fun caseLabel(state: PodsState): String {
    val seen = state.caseSeenAt ?: return "Case"
    if (state.caseAge(System.currentTimeMillis()) == null) return "Case"
    return "Case · ${SimpleDateFormat("HH.mm", Locale.US).format(Date(seen))}"
}

private fun position(level: PodLevel, earSeen: Boolean): String = when {
    level.charging && level.percent == 100 -> "Penuh"
    level.charging -> "Mengisi daya"
    level.inCase -> "Di dalam case"
    level.inEar -> "Dipakai"
    earSeen -> "Dilepas"
    else -> "Di luar case"
}

@Composable
private fun caption(state: PodsState): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.updatedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val updated = state.updatedAt
    if (updated == null) {
        return if (state.connected) "Menunggu data dari TWS" else "Buka case untuk menyambungkan"
    }
    val seconds = ((now - updated) / 1_000).coerceAtLeast(0)
    val age = when {
        seconds < 3 -> "baru saja"
        seconds < 60 -> "$seconds detik lalu"
        seconds < 3_600 -> "${seconds / 60} menit lalu"
        else -> "${seconds / 3_600} jam lalu"
    }
    return "Diperbarui $age"
}
