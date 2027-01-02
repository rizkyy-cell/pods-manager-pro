package io.github.rizkyycell.podsmanager.ui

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.SoundMode
import io.github.rizkyycell.podsmanager.core.Spatial
import io.github.rizkyycell.podsmanager.core.VolumeCap
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Exposure
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.service.AmbientPlayer
import io.github.rizkyycell.podsmanager.service.LiveListen
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun SoundTab() {
    val navigator = LocalNavigator.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val ambient by AmbientPlayer.playing.collectAsStateWithLifecycle()
    PageTitle("Suara", R.drawable.ic_sound, "Equalizer, suara latar, dan pendengaran")
    PlayerCard()
    Group("Mode cepat", R.drawable.ic_spark) {
        SwitchRow("Mode Game", "Matikan semua efek suara", settings.soundMode == SoundMode.GAME, R.drawable.ic_game) {
            Prefs.toggle(SoundMode.GAME)
            if (Prefs.settings.value.soundMode == SoundMode.GAME) LiveListen.stop()
        }
        SwitchRow("Mode Musik", "Pakai pengaturan musikmu", settings.soundMode == SoundMode.MUSIC, R.drawable.ic_music) {
            Prefs.toggle(SoundMode.MUSIC)
        }
    }
    Group("Efek suara", R.drawable.ic_eq) {
        LinkRow("Equalizer", if (settings.equalizer) tr("Aktif") + " · " + tr(settings.eqName) else "Mati", R.drawable.ic_eq) {
            navigator.open(Page.EQUALIZER)
        }
        LinkRow("Suara 3D, 8D, 16D", if (settings.spatial == Spatial.OFF) "Suara terasa mengelilingi kepala" else tr("Aktif") + " · " + settings.spatial.label, R.drawable.ic_headset) {
            navigator.open(Page.SPATIAL)
        }
        LinkRow("Suara latar dan tidur", ambient?.let { tr("Diputar") + " · " + tr(it.label) } ?: "Untuk fokus atau tidur", R.drawable.ic_moon) {
            navigator.open(Page.AMBIENT)
        }
        LinkRow("Mikrofon HP ke TWS", "Dengar suara di dekat HP", R.drawable.ic_mic) { navigator.open(Page.LISTEN) }
    }
    Group("Volume", R.drawable.ic_sound) {
        SliderRow("Pelankan lagi", settings.trim, 0..30, 1, { if (it == 0) "Mati" else "−$it dB" }) { value ->
            Prefs.update { it.copy(trim = value) }
        }
        Note("Untuk volume di bawah tingkat terendah HP, atau di antara dua tingkat.")
        SliderRow("Batas volume", settings.volumeLimit, 30..100, 5, { if (it == VolumeCap.OFF) "Mati" else "$it%" }) { value ->
            Prefs.update { it.copy(volumeLimit = value) }
        }
        SwitchRow("Bass tetap terasa saat pelan", "Bass dan treble naik saat volume kecil", settings.equalLoud, R.drawable.ic_eq) { value ->
            Prefs.update { it.copy(equalLoud = value) }
        }
    }
    Group("Suara informasi", R.drawable.ic_speak) {
        LinkRow("Bacakan suara", "Notifikasi, panggilan, dan baterai", R.drawable.ic_speak) { navigator.open(Page.ANNOUNCE) }
    }
    AutomaticGroup(settings)
    ExposureGroup(settings)
}

@Composable
private fun AutomaticGroup(settings: Settings) {
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    Group("Aksi otomatis", R.drawable.ic_automatic) {
        LinkRow("Saat tersambung", "Musik, volume, dan aplikasi", R.drawable.ic_automatic) { navigator.open(Page.CONNECT) }
        if (state.earSeen) {
            SwitchRow("Jeda saat dilepas", "Musik berhenti saat earbud dilepas", settings.autoPause, R.drawable.ic_ear) { value ->
                Prefs.update { it.copy(autoPause = value) }
            }
            Reveal(settings.autoPause) {
                SwitchRow("Lanjutkan musik", "Saat earbud dipakai lagi", settings.autoResume) { value ->
                    Prefs.update { it.copy(autoResume = value) }
                }
            }
        } else {
            InfoRow("Sensor telinga", "Belum terbaca")
        }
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
    Group("Lama mendengarkan (7 hari)", R.drawable.ic_ear) {
        Physical { Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Canvas(
                Modifier.fillMaxWidth().height(110.dp).semantics {
                    contentDescription = tr("Hari ini {0} menit mendengarkan", week.last().total)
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
        } }
        InfoRow("Hari ini", tr("{0} mnt · keras {1} mnt", week.last().total, week.last().loud))
        SwitchRow("Ingatkan volume tinggi", null, settings.loudAlert) { value -> Prefs.update { it.copy(loudAlert = value) } }
        Reveal(settings.loudAlert) {
            Choice("Setelah", listOf(30, 60, 90).map { it to minutes(it) }, settings.loudMinutes) { value ->
                Prefs.update { it.copy(loudMinutes = value) }
            }
        }
        Note("Merah berarti volume tinggi. Perkiraan dari posisi volume HP, bukan desibel.")
    }
}

private class DayBar(val name: String, val total: Int, val loud: Int)

private fun week(data: Map<Int, Pair<Int, Int>>): List<DayBar> {
    val names = SimpleDateFormat("EEE", Languages.locale)
    return (6 downTo 0).map { back ->
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -back) }
        val key = day.get(Calendar.YEAR) * 1_000 + day.get(Calendar.DAY_OF_YEAR)
        val found = data[key]
        DayBar(names.format(Date(day.timeInMillis)), found?.first ?: 0, found?.second ?: 0)
    }
}
