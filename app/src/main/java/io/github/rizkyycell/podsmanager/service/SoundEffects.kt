package io.github.rizkyycell.podsmanager.service

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.RequiresApi
import io.github.rizkyycell.podsmanager.core.Balance
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.core.Headroom
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Reverb
import io.github.rizkyycell.podsmanager.data.Settings
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EffectState { OFF, ACTIVE, SIMPLE, UNSUPPORTED }

class SoundEffects {
    private var dynamics: DynamicsProcessing? = null
    private var dynamicsFailed = false
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private val rooms = HashMap<Int, PresetReverb>()
    private var sessions = emptySet<Int>()

    fun openSession(id: Int, settings: Settings, connected: Boolean) {
        if (id <= 0) return
        sessions = (sessions + id).toList().takeLast(MAX_SESSIONS).toSet()
        reverb(settings, connected)
    }

    fun closeSession(id: Int) {
        sessions = sessions - id
        rooms.remove(id)?.let { active -> runCatching { active.release() } }
        echo.value = rooms.size
    }

    private fun reverb(settings: Settings, connected: Boolean) {
        val wanted = settings.equalizer && connected && settings.reverb != Reverb.OFF
        rooms.keys.filter { !wanted || it !in sessions }.forEach { id -> rooms.remove(id)?.let { runCatching { it.release() } } }
        if (wanted) {
            sessions.forEach { id ->
                runCatching {
                    val active = rooms[id] ?: PresetReverb(PRIORITY, id).also { rooms[id] = it }
                    active.preset = settings.reverb.preset
                    active.enabled = true
                }.onFailure {
                    rooms.remove(id)?.let { active -> runCatching { active.release() } }
                    PodsRepository.log("reverb ditolak: ${it.message}")
                }
            }
        }
        echo.value = rooms.size
    }

    fun apply(settings: Settings, connected: Boolean) {
        reverb(settings, connected)
        if (!settings.equalizer || !connected) {
            release()
            dynamicsFailed = false
            return
        }
        val gains = EqCurve.withTreble(settings.eqBands, settings.treble)
        val wide = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !dynamicsFailed && tenBands(gains, settings.loudness, settings.balance, Headroom.decibels(gains, settings.bassBoost))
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
    private fun tenBands(gains: List<Int>, loudness: Int, balance: Int, headroom: Float): Boolean {
        val result = runCatching {
            val active = dynamics ?: createDynamics().also { dynamics = it }
            gains.forEachIndexed { index, gain ->
                active.setPreEqBandAllChannelsTo(index, DynamicsProcessing.EqBand(true, edge(index), gain.toFloat()))
            }
            val level = loudness / 100f * MAX_LOUDNESS - headroom
            active.setInputGainbyChannel(0, level + Balance.left(balance))
            active.setInputGainbyChannel(1, level + Balance.right(balance))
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
            .setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 1f, 200f, 10f, -1.5f, 0f))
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
                bass?.enabled = false
            }
        }.onFailure { PodsRepository.log("bass boost ditolak: ${it.message}") }
        runCatching {
            if (settings.surround > 0) {
                val effect = virtualizer ?: Virtualizer(PRIORITY, GLOBAL_SESSION).also { virtualizer = it }
                effect.setStrength((settings.surround * 10).toShort())
                effect.enabled = true
            } else {
                virtualizer?.enabled = false
            }
        }.onFailure { PodsRepository.log("surround ditolak: ${it.message}") }
    }

    fun close() {
        release()
        rooms.values.forEach { active -> runCatching { active.release() } }
        rooms.clear()
        echo.value = 0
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
        private const val MAX_SESSIONS = 4
        private val echo = MutableStateFlow(0)
        val reverbs: StateFlow<Int> = echo.asStateFlow()
        private val status = MutableStateFlow(EffectState.OFF)
        val state: StateFlow<EffectState> = status.asStateFlow()
    }
}
