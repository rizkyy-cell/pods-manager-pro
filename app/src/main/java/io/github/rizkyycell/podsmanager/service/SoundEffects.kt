package io.github.rizkyycell.podsmanager.service

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.RequiresApi
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

enum class EffectState { OFF, ACTIVE, SIMPLE, UNSUPPORTED }

class SoundEffects {
    private var dynamics: DynamicsProcessing? = null
    private var dynamicsFailed = false
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    fun apply(settings: Settings, connected: Boolean) {
        if (!settings.equalizer || !connected) {
            release()
            dynamicsFailed = false
            return
        }
        val gains = EqCurve.withTreble(settings.eqBands, settings.treble)
        val wide = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !dynamicsFailed && tenBands(gains, settings.loudness)
        val works = wide || fiveBands(gains)
        if (!works) {
            release()
            status.value = EffectState.UNSUPPORTED
            return
        }
        boost(settings)
        status.value = if (wide) EffectState.ACTIVE else EffectState.SIMPLE
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun tenBands(gains: List<Int>, loudness: Int): Boolean {
        val result = runCatching {
            val active = dynamics ?: createDynamics().also { dynamics = it }
            gains.forEachIndexed { index, gain ->
                active.setPreEqBandAllChannelsTo(index, DynamicsProcessing.EqBand(true, edge(index), gain.toFloat()))
            }
            active.setInputGainAllChannelsTo(loudness / 100f * MAX_LOUDNESS)
            active.enabled = true
            check(active.hasControl()) { "dipakai aplikasi lain" }
        }
        result.onFailure {
            PodsRepository.log("equalizer 10 band ditolak: ${it.message}")
            dynamics?.let { active -> runCatching { active.release() } }
            dynamics = null
            dynamicsFailed = true
        }
        return result.isSuccess
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamics(): DynamicsProcessing {
        val bands = EqCurve.frequencies.size
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            true,
            bands,
            false,
            0,
            false,
            0,
            true,
        )
            .setPreferredFrameDuration(FRAME)
            .setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -1f, 0f))
            .build()
        return DynamicsProcessing(PRIORITY, GLOBAL_SESSION, config)
    }

    private fun edge(index: Int): Float {
        val points = EqCurve.frequencies
        return if (index == points.lastIndex) 20_000f else sqrt(points[index].toFloat() * points[index + 1])
    }

    private fun fiveBands(gains: List<Int>): Boolean = runCatching {
        val active = equalizer ?: Equalizer(PRIORITY, GLOBAL_SESSION).also { equalizer = it }
        val range = active.bandLevelRange
        for (index in 0 until active.numberOfBands) {
            val band = index.toShort()
            val frequency = active.getCenterFreq(band) / 1_000.0
            val level = (EqCurve.gainAt(frequency, gains) * 100).toInt()
            active.setBandLevel(band, level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
        }
        active.enabled = true
        active.hasControl()
    }.onFailure { PodsRepository.log("equalizer ditolak: ${it.message}") }.getOrDefault(false)

    private fun boost(settings: Settings) {
        runCatching {
            if (settings.bassBoost > 0) {
                val effect = bass ?: BassBoost(PRIORITY, GLOBAL_SESSION).also { bass = it }
                effect.setStrength((settings.bassBoost * 10).toShort())
                effect.enabled = true
            } else {
                bass?.release()
                bass = null
            }
        }.onFailure { PodsRepository.log("bass boost ditolak: ${it.message}") }
        runCatching {
            if (settings.surround > 0) {
                val effect = virtualizer ?: Virtualizer(PRIORITY, GLOBAL_SESSION).also { virtualizer = it }
                effect.setStrength((settings.surround * 10).toShort())
                effect.enabled = true
            } else {
                virtualizer?.release()
                virtualizer = null
            }
        }.onFailure { PodsRepository.log("surround ditolak: ${it.message}") }
    }

    fun release() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) dynamics?.let { active -> runCatching { active.release() } }
        dynamics = null
        bass?.let { active -> runCatching { active.release() } }
        bass = null
        virtualizer?.let { active -> runCatching { active.release() } }
        virtualizer = null
        equalizer?.let { active -> runCatching { active.release() } }
        equalizer = null
        status.value = EffectState.OFF
    }

    companion object {
        private const val PRIORITY = 100
        private const val GLOBAL_SESSION = 0
        private const val FRAME = 80f
        private const val MAX_LOUDNESS = 10f
        private val status = MutableStateFlow(EffectState.OFF)
        val state: StateFlow<EffectState> = status.asStateFlow()
    }
}
