package io.github.rizkyycell.podsmanager.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.PodsService
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeTab() {
    val palette = LocalPalette.current
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Pods Manager Pro", color = palette.muted, fontSize = 14.sp)
            Text(
                state.deviceName ?: "Belum ada TWS",
                color = palette.text,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            if (state.connected) "Tersambung" else "Terputus",
            color = if (state.connected) palette.accent else palette.muted,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.glass)
                .border(1.dp, palette.line, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
    SetupCard()
    PodsPhoto(Modifier.fillMaxWidth().height(170.dp))
    BatterySection(state)
    HistoryGroup(state)
}

@Composable
private fun SetupCard() {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val bluetoothReady = remember(refresh) { Access.bluetooth(context) }
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        PodsService.sync(context)
        if (!Access.bluetooth(context)) openAppSettings(context)
    }
    if (!bluetoothReady) {
        Group(null) {
            ActionRow("Izin Bluetooth", "Diperlukan untuk membaca baterai TWS", "Izinkan") {
                launcher.launch(startupPermissions())
            }
        }
    } else if (!settings.monitor) {
        Group(null) {
            ActionRow("Pemantauan mati", "Baterai tidak diperbarui", "Nyalakan") {
                Prefs.update { it.copy(monitor = true) }
                PodsService.sync(context)
            }
        }
    }
}

@Composable
private fun BatterySection(state: PodsState) {
    val palette = LocalPalette.current
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                state.headline?.toString() ?: "–",
                color = palette.text,
                fontSize = 76.sp,
                lineHeight = 80.sp,
                fontWeight = FontWeight.Light,
            )
            if (state.headline != null) {
                Text("%", color = palette.muted, fontSize = 28.sp, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
            }
        }
        Text(caption(state), color = palette.muted, fontSize = 14.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.hasPods || state.single == null) {
            BatteryColumn("Kiri", state.left, Modifier.weight(1f))
            BatteryColumn("Kanan", state.right, Modifier.weight(1f))
            BatteryColumn(caseLabel(state), state.case, Modifier.weight(1f))
        } else {
            BatteryColumn("Baterai", PodLevel(state.single), Modifier.weight(1f))
        }
    }
    if (state.hasPods) {
        Group("Status") {
            InfoRow("Earbud kiri", position(state.left, state.earSeen))
            InfoRow("Earbud kanan", position(state.right, state.earSeen))
            InfoRow("Case", if (state.case.charging) "Mengisi daya" else "Tidak mengisi")
        }
    }
}

@Composable
private fun BatteryColumn(name: String, level: PodLevel, modifier: Modifier) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(28.dp)
    val fill by animateFloatAsState((level.percent ?: 0) / 100f, label = "fill")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(shape)
                .background(palette.glass)
                .border(1.dp, palette.line, shape),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(fill).clip(shape).background(palette.solid))
            if (level.charging) {
                Icon(
                    painterResource(R.drawable.ic_bolt),
                    "Mengisi daya",
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.bar.copy(alpha = 1f))
                        .padding(6.dp),
                    palette.accent,
                )
            }
        }
        Text(
            level.percent?.let { "$it%" } ?: "–",
            color = palette.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(name, color = palette.muted, fontSize = 13.sp)
    }
}

private fun caseLabel(state: PodsState): String {
    val seen = state.caseSeenAt ?: return "Case"
    if (state.caseAge(System.currentTimeMillis()) == null) return "Case"
    return "Case · ${SimpleDateFormat("HH.mm", Locale.US).format(Date(seen))}"
}

private fun position(level: PodLevel, earSeen: Boolean): String = when {
    level.charging && level.estimated -> "Mengisi (perkiraan)"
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
        return if (state.connected) "Menunggu data dari TWS" else "Buka case untuk menyambungkan TWS"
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
