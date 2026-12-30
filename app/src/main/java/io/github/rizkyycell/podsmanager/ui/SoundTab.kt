package io.github.rizkyycell.podsmanager.ui

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.Apps
import io.github.rizkyycell.podsmanager.data.Exposure
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.service.AmbientPlayer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun SoundTab() {
    val navigator = LocalNavigator.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val ambient by AmbientPlayer.playing.collectAsStateWithLifecycle()
    PageTitle("Suara", R.drawable.ic_sound, "Equalizer, suara latar, dan pendengaran")
    PlayerCard()
    Group("Efek suara", R.drawable.ic_eq) {
        LinkRow("Equalizer", if (settings.equalizer) "Aktif · ${settings.eqName}" else "Mati", R.drawable.ic_eq) {
            navigator.open(Page.EQUALIZER)
        }
        LinkRow("Suara latar dan tidur", ambient?.let { "Diputar · ${it.label}" } ?: "Untuk fokus atau tidur", R.drawable.ic_moon) {
            navigator.open(Page.AMBIENT)
        }
        LinkRow("Dengar sekitar", "Mikrofon HP ke TWS", R.drawable.ic_mic) { navigator.open(Page.LISTEN) }
    }
    Group("Suara informasi", R.drawable.ic_speak) {
        LinkRow("Bacakan", "Notifikasi, panggilan, dan baterai", R.drawable.ic_speak) { navigator.open(Page.ANNOUNCE) }
    }
    AutomaticGroup(settings)
    ExposureGroup(settings)
}

@Composable
private fun AutomaticGroup(settings: Settings) {
    val context = LocalContext.current
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    Group("Otomatis", R.drawable.ic_automatic) {
        if (state.earSeen) {
            SwitchRow("Jeda saat dilepas", "Musik berhenti saat earbud dilepas", settings.autoPause, R.drawable.ic_ear) { value ->
                Prefs.update { it.copy(autoPause = value) }
            }
            if (settings.autoPause) {
                SwitchRow("Lanjutkan musik", "Saat earbud dipakai lagi", settings.autoResume) { value ->
                    Prefs.update { it.copy(autoResume = value) }
                }
            }
        } else {
            InfoRow("Sensor telinga", "Belum terbaca")
        }
        Choice(
            "Batasi volume saat tersambung",
            listOf(0 to "Mati", 30 to "30%", 50 to "50%", 70 to "70%"),
            settings.connectVolume,
        ) { value -> Prefs.update { it.copy(connectVolume = value) } }
        val app = settings.connectApp
        ActionRow(
            "Buka aplikasi saat tersambung",
            app?.let { remember(it) { Apps.label(context, it) } } ?: "Tidak ada",
            if (app == null) "Pilih" else "Hapus",
        ) {
            if (app == null) picking = true else Prefs.update { it.copy(connectApp = null) }
        }
        if (app != null && !Access.overlay(context)) {
            ActionRow("Izin tampil di atas aplikasi lain", "Diperlukan untuk membuka aplikasi", "Izinkan") {
                openOverlaySettings(context)
            }
        }
    }
    if (picking) {
        AppPicker("Pilih aplikasi", emptySet(), { name ->
            Prefs.update { it.copy(connectApp = name) }
            picking = false
            Toast.makeText(context, "Tersimpan", Toast.LENGTH_SHORT).show()
        }) { picking = false }
    }
}

@Composable
private fun ExposureGroup(settings: Settings) {
    val palette = LocalPalette.current
    val days by Exposure.days.collectAsStateWithLifecycle()
    val week = remember(days) { week(days.associate { it.day to (it.total to it.loud) }) }
    val top = week.maxOf { it.total }.coerceAtLeast(30)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(700)) }
    Group("Paparan suara 7 hari", R.drawable.ic_ear) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Canvas(
                Modifier.fillMaxWidth().height(110.dp).semantics {
                    contentDescription = "Hari ini ${week.last().total} menit mendengarkan"
                },
            ) {
                val slot = size.width / week.size
                val wide = slot * 0.42f
                week.forEachIndexed { index, day ->
                    val left = slot * index + (slot - wide) / 2
                    val tall = (size.height * day.total / top * grow.value).coerceAtLeast(4.dp.toPx())
                    val loud = size.height * day.loud / top * grow.value
                    val round = CornerRadius(wide / 3)
                    drawRoundRect(if (day.total == 0) palette.divider else palette.solid, Offset(left, size.height - tall), Size(wide, tall), round)
                    if (day.loud > 0) drawRoundRect(palette.low, Offset(left, size.height - loud), Size(wide, loud), round)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceAround) {
                week.forEach { Text(it.name, color = palette.muted, fontSize = 11.sp) }
            }
        }
        InfoRow("Hari ini", "${week.last().total} mnt · keras ${week.last().loud} mnt")
        SwitchRow("Ingatkan volume tinggi", null, settings.loudAlert) { value -> Prefs.update { it.copy(loudAlert = value) } }
        if (settings.loudAlert) {
            Choice("Setelah", listOf(30 to "30 mnt", 60 to "60 mnt", 90 to "90 mnt"), settings.loudMinutes) { value ->
                Prefs.update { it.copy(loudMinutes = value) }
            }
        }
        Note("Merah berarti volume tinggi. Perkiraan dari posisi volume HP, bukan desibel.")
    }
}

private class DayBar(val name: String, val total: Int, val loud: Int)

private fun week(data: Map<Int, Pair<Int, Int>>): List<DayBar> {
    val names = SimpleDateFormat("EEE", Locale("id", "ID"))
    return (6 downTo 0).map { back ->
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -back) }
        val key = day.get(Calendar.YEAR) * 1_000 + day.get(Calendar.DAY_OF_YEAR)
        val found = data[key]
        DayBar(names.format(Date(day.timeInMillis)), found?.first ?: 0, found?.second ?: 0)
    }
}
