package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object EarTest {
    private const val RATE = 44_100
    private const val LENGTH = 1.1
    private const val STEP = 1_500L
    private const val VOLUME = 0.35
    private const val TYPE_BLE_HEADSET = 26
    private val outputs = listOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET,
    )
    private val handler = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private val current = MutableStateFlow<FindSide?>(null)
    val side: StateFlow<FindSide?> = current.asStateFlow()

    fun play(context: Context, vararg sides: FindSide): Boolean {
        stop()
        val audio = context.getSystemService(AudioManager::class.java)
        val device = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter { it.type in outputs }
            .minByOrNull { outputs.indexOf(it.type) } ?: return false
        sides.forEachIndexed { index, side -> handler.postDelayed({ sound(side, device) }, index * STEP) }
        handler.postDelayed({ stop() }, sides.size * STEP)
        return true
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        release()
        current.value = null
    }

    private fun release() {
        track?.let { active -> runCatching { active.release() } }
        track = null
    }

    private fun sound(side: FindSide, device: AudioDeviceInfo) {
        release()
        val samples = samples(side)
        runCatching {
            val next = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
            next.setPreferredDevice(device)
            next.play()
            current.value = side
        }.onFailure { stop() }
    }

    private fun samples(side: FindSide): ShortArray {
        val frames = (RATE * LENGTH).toInt()
        val result = ShortArray(frames * 2)
        for (frame in 0 until frames) {
            val time = frame.toDouble() / RATE
            val fade = minOf(time / 0.05, (LENGTH - time) / 0.3, 1.0).coerceAtLeast(0.0)
            val tone = sin(2 * PI * 440 * time) + 0.4 * sin(2 * PI * 880 * time)
            val value = (tone / 1.4 * fade * Short.MAX_VALUE * VOLUME).toInt().toShort()
            if (side != FindSide.RIGHT) result[frame * 2] = value
            if (side != FindSide.LEFT) result[frame * 2 + 1] = value
        }
        return result
    }
}
