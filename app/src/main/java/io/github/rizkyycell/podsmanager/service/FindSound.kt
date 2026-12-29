package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.sin

enum class FindSide(val label: String) {
    LEFT("Kiri"),
    BOTH("Keduanya"),
    RIGHT("Kanan"),
}

object FindSound {
    private const val RATE = 44_100
    private const val BEEP = 0.16
    private const val MAX_TIME = 60_000L
    private const val RAMP_TIME = 10_000f
    private val outputs = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, TYPE_BLE_HEADSET)
    private const val TYPE_BLE_HEADSET = 26
    private val handler = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private var startedAt = 0L
    private val current = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = current.asStateFlow()

    private val tick = object : Runnable {
        override fun run() {
            val active = track ?: return
            val age = SystemClock.elapsedRealtime() - startedAt
            if (age >= MAX_TIME) {
                stop()
                return
            }
            active.setVolume((0.1f + age / RAMP_TIME).coerceAtMost(1f))
            handler.postDelayed(this, 250)
        }
    }

    fun start(context: Context, side: FindSide): Boolean {
        stop()
        val audio = context.getSystemService(AudioManager::class.java)
        val device = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type in outputs } ?: return false
        val samples = samples(side)
        return runCatching {
            val next = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track = next
            next.write(samples, 0, samples.size)
            next.setLoopPoints(0, samples.size / 2, -1)
            next.setPreferredDevice(device)
            next.setVolume(0.1f)
            next.play()
            startedAt = SystemClock.elapsedRealtime()
            current.value = true
            handler.post(tick)
        }.onFailure { stop() }.isSuccess
    }

    fun stop() {
        handler.removeCallbacks(tick)
        track?.let { active -> runCatching { active.release() } }
        track = null
        current.value = false
    }

    private fun samples(side: FindSide): ShortArray {
        val result = ShortArray(RATE * 2)
        for (frame in 0 until RATE) {
            val time = frame.toDouble() / RATE
            val local = when {
                time < BEEP -> time
                time in 0.25..(0.25 + BEEP) -> time - 0.25
                else -> continue
            }
            val fade = minOf(local / 0.01, (BEEP - local) / 0.01, 1.0).coerceAtLeast(0.0)
            val phase = 2 * PI * (1_800 * local + 5_000 * local * local)
            val value = (sin(phase) * fade * Short.MAX_VALUE * 0.8).toInt().toShort()
            if (side != FindSide.RIGHT) result[frame * 2] = value
            if (side != FindSide.LEFT) result[frame * 2 + 1] = value
        }
        return result
    }
}
