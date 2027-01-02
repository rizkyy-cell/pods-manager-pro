package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import io.github.rizkyycell.podsmanager.data.PodsRepository
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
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
        AudioDeviceInfo.TYPE_USB_HEADSET, 2,
    )
    private const val SWEEP = 8.0
    private const val LOW = 50.0
    private const val HIGH = 12_000.0
    private val tone = MutableStateFlow<Int?>(null)
    val frequency: StateFlow<Int?> = tone.asStateFlow()

    @Volatile
    private var session = 0
    private val handler = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private val current = MutableStateFlow<FindSide?>(null)
    val side: StateFlow<FindSide?> = current.asStateFlow()

    fun play(context: Context, vararg sides: FindSide): Boolean {
        stop()
        val device = device(context) ?: return false
        sides.forEachIndexed { index, side -> handler.postDelayed({ sound(side, device) }, index * STEP) }
        handler.postDelayed({ stop() }, sides.size * STEP)
        return true
    }

    fun compare(context: Context, tone: Int): Boolean {
        stop()
        val device = device(context) ?: return false
        listOf(FindSide.LEFT, FindSide.RIGHT).forEachIndexed { index, side ->
            handler.postDelayed({ sound(side, device, tone) }, index * STEP)
        }
        handler.postDelayed({ stop() }, 2 * STEP)
        return true
    }

    fun sweep(context: Context): Boolean {
        stop()
        val device = device(context) ?: return false
        val id = session
        tone.value = LOW.toInt()
        thread(name = "ear-sweep") {
            try {
                for (side in listOf(FindSide.LEFT, FindSide.RIGHT)) {
                    if (id == session) slide(id, side, device)
                }
            } catch (error: Throwable) {
                PodsRepository.log("cek earbud gagal: ${error.message}")
            }
            handler.post { if (id == session) stop() }
        }
        return true
    }

    private fun device(context: Context): AudioDeviceInfo? =
        context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter { it.type in outputs }
            .minByOrNull { outputs.indexOf(it.type) }

    private fun slide(id: Int, side: FindSide, device: AudioDeviceInfo) {
        val size = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val player = AudioTrack.Builder()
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
            .setBufferSizeInBytes(maxOf(size, 8_192))
            .build()
        try {
            player.setPreferredDevice(device)
            player.play()
            if (id == session) current.value = side
            val frames = (RATE * SWEEP).toInt()
            val growth = ln(HIGH / LOW)
            val block = ShortArray(2_048)
            var frame = 0
            while (id == session && frame < frames) {
                block.fill(0)
                for (index in 0 until block.size / 2) {
                    val time = (frame + index).toDouble() / RATE
                    if (time >= SWEEP) break
                    val fade = minOf(time / 0.1, (SWEEP - time) / 0.2, 1.0).coerceAtLeast(0.0)
                    val phase = 2 * PI * LOW * SWEEP / growth * (exp(time / SWEEP * growth) - 1)
                    val value = (sin(phase) * fade * Short.MAX_VALUE * VOLUME).toInt().toShort()
                    block[index * 2 + if (side == FindSide.LEFT) 0 else 1] = value
                }
                if (player.write(block, 0, block.size) < 0) break
                frame += block.size / 2
                val heard = player.playbackHeadPosition.toDouble() / RATE / SWEEP
                if (id == session) tone.value = (LOW * exp(heard.coerceIn(0.0, 1.0) * growth)).toInt()
            }
            if (id == session) Thread.sleep(350)
        } finally {
            runCatching { player.release() }
        }
    }

    fun stop() {
        session++
        tone.value = null
        handler.removeCallbacksAndMessages(null)
        release()
        current.value = null
    }

    private fun release() {
        track?.let { active -> runCatching { active.release() } }
        track = null
    }

    private fun sound(side: FindSide, device: AudioDeviceInfo, tone: Int = 440) {
        release()
        val samples = samples(side, tone)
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

    private fun samples(side: FindSide, pitch: Int): ShortArray {
        val frames = (RATE * LENGTH).toInt()
        val result = ShortArray(frames * 2)
        for (frame in 0 until frames) {
            val time = frame.toDouble() / RATE
            val fade = minOf(time / 0.05, (LENGTH - time) / 0.3, 1.0).coerceAtLeast(0.0)
            val tone = sin(2 * PI * pitch * time) + if (pitch == 440) 0.4 * sin(2 * PI * 880 * time) else 0.0
            val value = (tone / 1.4 * fade * Short.MAX_VALUE * VOLUME).toInt().toShort()
            if (side != FindSide.RIGHT) result[frame * 2] = value
            if (side != FindSide.LEFT) result[frame * 2 + 1] = value
        }
        return result
    }
}
