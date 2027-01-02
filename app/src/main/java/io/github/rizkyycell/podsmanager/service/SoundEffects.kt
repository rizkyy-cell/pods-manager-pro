package io.github.rizkyycell.podsmanager.service

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.annotation.RequiresApi
import io.github.rizkyycell.podsmanager.core.Balance
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.core.EqualLoud
import io.github.rizkyycell.podsmanager.core.Headroom
import io.github.rizkyycell.podsmanager.core.Orbit
import io.github.rizkyycell.podsmanager.core.SoundMode
import io.github.rizkyycell.podsmanager.core.Spatial
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Reverb
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.data.orbit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EffectState { OFF, ACTIVE, SIMPLE, UNSUPPORTED }

class SoundEffects(private val volume: () -> Int, private val playing: () -> Boolean) {
    private val thread = HandlerThread("suara").apply { start() }
    private val handler = Handler(thread.looper)
    private val latest = AtomicReference<Pair<Settings, Boolean>>()
    private val update = Runnable { latest.getAndSet(null)?.let { (settings, connected) -> tune(settings, connected) } }
    private var dynamics: DynamicsProcessing? = null
    private var dynamicsFailed = false
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private val rooms = HashMap<Int, PresetReverb>()
    private var sessions = emptySet<Int>()
    private var base = 0f
    private var balance = 0
    private var orbit: Orbit? = null
    private var turn = 0f
    private var movedAt = 0L
    private var checkedAt = 0L
    private var moving = false

    private val spin = object : Runnable {
        override fun run() {
            val path = orbit ?: return
            val now = SystemClock.uptimeMillis()
            if (now - checkedAt >= CHECK_EVERY) {
                checkedAt = now
                moving = playing()
            }
            if (moving) {
                turn = (turn + (now - movedAt).coerceAtMost(STEP * 4) / (path.seconds * 1_000f)) % 1f
                place.value = turn
                if (!gain()) {
                    stopSpin()
                    return
                }
            }
            movedAt = now
            handler.postDelayed(this, if (moving) STEP else CHECK_EVERY)
        }
    }

    private fun stopSpin() {
        handler.removeCallbacks(spin)
        orbit = null
        moving = false
        place.value = null
    }

    private fun startSpin(path: Orbit) {
        val running = orbit != null
        orbit = path
        if (running) return
        turn = 0f
        checkedAt = 0L
        movedAt = SystemClock.uptimeMillis()
        handler.removeCallbacks(spin)
        handler.post(spin)
    }

    private fun gain(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val active = dynamics ?: return false
        val path = orbit; android.util.Log.i("UJI", "gain L=${base + Balance.left(balance) + (path?.left(turn) ?: 0f)} R=${base + Balance.right(balance) + (path?.right(turn) ?: 0f)} base=$base turn=$turn")
        return runCatching {
            active.setInputGainbyChannel(0, base + Balance.left(balance) + (path?.left(turn) ?: 0f))
            active.setInputGainbyChannel(1, base + Balance.right(balance) + (path?.right(turn) ?: 0f))
        }.onFailure { PodsRepository.log("efek putar berhenti: ${it.message}") }.isSuccess
    }

    fun openSession(id: Int, settings: Settings, connected: Boolean) {
        if (id <= 0) return
        handler.post {
            sessions = (sessions + id).toList().takeLast(MAX_SESSIONS).toSet()
            reverb(settings, connected)
        }
    }

    fun closeSession(id: Int) {
        handler.post {
            sessions = sessions - id
            rooms.remove(id)?.let { active -> runCatching { active.release() } }
            echo.value = rooms.size
        }
    }

    private fun reverb(settings: Settings, connected: Boolean) {
        val chosen = when {
            settings.equalizer && settings.reverb != Reverb.OFF -> settings.reverb
            settings.spatial != Spatial.OFF && settings.orbit().echo -> Reverb.LARGE
            else -> Reverb.OFF
        }
        val wanted = connected && chosen != Reverb.OFF
        rooms.keys.filter { !wanted || it !in sessions }.forEach { id -> rooms.remove(id)?.let { runCatching { it.release() } } }
        if (wanted) {
            sessions.forEach { id ->
                runCatching {
                    val active = rooms[id] ?: PresetReverb(PRIORITY, id).also { rooms[id] = it }
                    active.preset = chosen.preset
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
        latest.set(settings to connected)
        handler.removeCallbacks(update)
        handler.post(update)
    }

    private fun tune(settings: Settings, connected: Boolean) { val t0 = System.nanoTime(); tune2(settings, connected); android.util.Log.i("UJI", "efek ${(System.nanoTime() - t0) / 1_000_000} ms di ${Thread.currentThread().name}") }
    private fun tune2(settings: Settings, connected: Boolean) {
        reverb(settings, connected)
        val equal = settings.equalLoud && settings.soundMode != SoundMode.GAME
        val needed = settings.equalizer || settings.spatial != Spatial.OFF || settings.trim > 0 || equal
        if (!needed || !connected) {
            release()
            dynamicsFailed = false
            return
        }
        val tuned = if (settings.equalizer) EqCurve.withTreble(settings.eqBands, settings.treble) else EqCurve.flat
        val gains = if (equal) EqualLoud.add(tuned, volume()) else tuned
        val loudness = if (settings.equalizer) settings.loudness else 0
        val bassBoost = if (settings.equalizer) settings.bassBoost else 0
        balance = if (settings.equalizer) settings.balance else 0
        base = loudness / 100f * MAX_LOUDNESS - Headroom.decibels(gains, bassBoost) - settings.trim
        val wide = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !dynamicsFailed && tenBands(gains)
        val works = wide || fiveBands(gains.map { it - settings.trim })
        if (!works) {
            release()
            status.value = EffectState.UNSUPPORTED
            return
        }
        if (wide && settings.spatial.turns) {
            startSpin(settings.orbit())
        } else {
            stopSpin()
            gain()
        }
        val surround = if (settings.equalizer) settings.surround else 0
        boost(bassBoost, if (settings.spatial == Spatial.WIDE) maxOf(surround, settings.orbit().width) else surround)
        status.value = if (wide) EffectState.ACTIVE else EffectState.SIMPLE
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun tenBands(gains: List<Int>): Boolean {
        val result = runCatching {
            val active = dynamics ?: createDynamics().also { dynamics = it }
            android.util.Log.i("UJI", "band $gains"); gains.forEachIndexed { index, gain ->
                active.setPreEqBandAllChannelsTo(index, DynamicsProcessing.EqBand(true, edge(index), gain.toFloat()))
            }
            check(gain()) { "gain ditolak" }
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

    private fun boost(bassBoost: Int, surround: Int) {
        runCatching {
            if (bassBoost > 0) {
                val effect = bass ?: BassBoost(PRIORITY, GLOBAL_SESSION).also { bass = it }
                effect.setStrength((bassBoost * 10).toShort())
                effect.enabled = true
            } else {
                bass?.enabled = false
            }
        }.onFailure { PodsRepository.log("bass boost ditolak: ${it.message}") }
        runCatching {
            if (surround > 0) {
                val effect = virtualizer ?: Virtualizer(PRIORITY, GLOBAL_SESSION).also { virtualizer = it }
                effect.setStrength((surround * 10).toShort())
                effect.enabled = true
            } else {
                virtualizer?.enabled = false
            }
        }.onFailure { PodsRepository.log("surround ditolak: ${it.message}") }
    }

    fun close() {
        handler.removeCallbacksAndMessages(null)
        handler.post {
            release()
            rooms.values.forEach { active -> runCatching { active.release() } }
            rooms.clear()
            echo.value = 0
        }
        thread.quitSafely()
    }

    private fun release() {
        stopSpin()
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
        private const val STEP = 50L
        private const val CHECK_EVERY = 1_000L
        private val place = MutableStateFlow<Float?>(null)
        val position: StateFlow<Float?> = place.asStateFlow()
        private val echo = MutableStateFlow(0)
        val reverbs: StateFlow<Int> = echo.asStateFlow()
        private val status = MutableStateFlow(EffectState.OFF)
        val state: StateFlow<EffectState> = status.asStateFlow()
    }
}
