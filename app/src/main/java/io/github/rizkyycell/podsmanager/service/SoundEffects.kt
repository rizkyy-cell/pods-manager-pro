package io.github.rizkyycell.podsmanager.service

import android.media.audiofx.Equalizer
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.core.EqPreset
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EffectState { OFF, ACTIVE, UNSUPPORTED }

class SoundEffects {
    private var equalizer: Equalizer? = null

    fun apply(settings: Settings, connected: Boolean) {
        if (!settings.equalizer || !connected) {
            release()
            return
        }
        val gains = if (settings.eqPreset == EqPreset.CUSTOM) settings.eqBands else settings.eqPreset.gains
        runCatching {
            val active = equalizer ?: Equalizer(PRIORITY, GLOBAL_SESSION).also { equalizer = it }
            val range = active.bandLevelRange
            for (index in 0 until active.numberOfBands) {
                val band = index.toShort()
                val frequency = active.getCenterFreq(band) / 1_000.0
                val level = (EqCurve.gainAt(frequency, gains) * 100).toInt()
                active.setBandLevel(band, level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
            active.enabled = true
            status.value = if (active.hasControl()) EffectState.ACTIVE else EffectState.UNSUPPORTED
        }.onFailure {
            PodsRepository.log("equalizer ditolak: ${it.message}")
            release()
            status.value = EffectState.UNSUPPORTED
        }
    }

    fun release() {
        equalizer?.let { active -> runCatching { active.release() } }
        equalizer = null
        status.value = EffectState.OFF
    }

    companion object {
        private const val PRIORITY = 100
        private const val GLOBAL_SESSION = 0
        private val status = MutableStateFlow(EffectState.OFF)
        val state: StateFlow<EffectState> = status.asStateFlow()
    }
}
