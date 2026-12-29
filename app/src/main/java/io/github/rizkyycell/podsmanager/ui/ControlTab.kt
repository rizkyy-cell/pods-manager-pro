package io.github.rizkyycell.podsmanager.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.core.EqPreset
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.service.EffectState
import io.github.rizkyycell.podsmanager.service.SoundEffects

@Composable
fun ControlTab() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    PageTitle("Kontrol")
    AutomaticGroup(settings)
    BatteryAlertGroup(settings)
    EqualizerGroup(settings)
}

@Composable
private fun AutomaticGroup(settings: Settings) {
    val state by PodsRepository.state.collectAsStateWithLifecycle()
    Group("Musik otomatis") {
        val detail = if (state.earSeen) {
            "Saat satu earbud dilepas dari telinga"
        } else {
            "Saat earbud dimasukkan ke case"
        }
        SwitchRow("Jeda musik", detail, settings.autoPause) { value ->
            Prefs.update { it.copy(autoPause = value) }
        }
        if (settings.autoPause) {
            SwitchRow("Lanjutkan musik", "Saat earbud dipakai lagi", settings.autoResume) { value ->
                Prefs.update { it.copy(autoResume = value) }
            }
            if (!state.earSeen) Note("TWS ini belum mengirim status dipakai, jadi patokannya case.")
        }
    }
}

@Composable
private fun BatteryAlertGroup(settings: Settings) {
    Group("Peringatan baterai") {
        SwitchRow("Baterai lemah", "Notifikasi sekali per earbud", settings.lowBattery) { value ->
            Prefs.update { it.copy(lowBattery = value) }
        }
        if (settings.lowBattery) {
            Choice("Batas", listOf(10, 20, 30).map { it to "$it%" }, settings.lowBatteryLevel) { value ->
                Prefs.update { it.copy(lowBatteryLevel = value) }
            }
            SwitchRow("Bacakan saat lemah", "Suara di TWS", settings.announceLow) { value ->
                Prefs.update { it.copy(announceLow = value) }
            }
        }
        SwitchRow("Bacakan saat tersambung", "Sebut baterai kiri, kanan, dan case", settings.announceConnect) { value ->
            Prefs.update { it.copy(announceConnect = value) }
        }
    }
}

@Composable
private fun EqualizerGroup(settings: Settings) {
    val effect by SoundEffects.state.collectAsStateWithLifecycle()
    Group("Equalizer") {
        val detail = when {
            !settings.equalizer -> "Aktif hanya saat TWS tersambung"
            effect == EffectState.ACTIVE -> "Sedang aktif"
            effect == EffectState.UNSUPPORTED -> "Ditolak HP ini atau dipakai aplikasi lain"
            else -> "Menunggu TWS tersambung"
        }
        SwitchRow("Equalizer", detail, settings.equalizer) { value ->
            Prefs.update { it.copy(equalizer = value) }
        }
        if (settings.equalizer) {
            Choice("Preset", EqPreset.entries.map { it to it.label }, settings.eqPreset) { value ->
                Prefs.update { it.copy(eqPreset = value) }
            }
            if (settings.eqPreset == EqPreset.CUSTOM) {
                EqCurve.frequencies.forEachIndexed { index, frequency ->
                    val name = if (frequency >= 1_000) "${frequency / 1_000.0} kHz" else "$frequency Hz"
                    SliderRow(
                        name,
                        settings.eqBands[index],
                        -EqCurve.MAX_GAIN..EqCurve.MAX_GAIN,
                        1,
                        { "$it dB" },
                    ) { value ->
                        Prefs.update { it.copy(eqBands = it.eqBands.toMutableList().apply { set(index, value) }) }
                    }
                }
            }
        }
    }
}
