package io.github.rizkyycell.podsmanager.service

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import io.github.rizkyycell.podsmanager.core.FocusMode
import io.github.rizkyycell.podsmanager.core.VoiceFilter
import io.github.rizkyycell.podsmanager.data.PodsRepository
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MicPhase { IDLE, CONNECTING, RECORDING, PLAYING }

enum class MicResult { NONE, GOOD, QUIET, PHONE, FAILED }

data class MicState(val phase: MicPhase = MicPhase.IDLE, val level: Float = 0f, val result: MicResult = MicResult.NONE)

object MicTest {
    private const val RATE = 16_000
    private const val SECONDS = 6
    private const val TYPE_BLE_HEADSET = 26
    private val types = listOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, TYPE_BLE_HEADSET, 2, 15)
    private val current = MutableStateFlow(MicState())
    val state: StateFlow<MicState> = current.asStateFlow()
    private var voice = ShortArray(0)

    @Volatile
    private var session = 0

    @Volatile
    private var worker: Thread? = null

    fun record(context: Context): Boolean {
        stop()
        val audio = context.getSystemService(AudioManager::class.java)
        val ready = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.availableCommunicationDevices.any { it.type in types }
        } else {
            audio.isBluetoothScoAvailableOffCall && audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in types }
        }
        if (!ready) return false
        val id = session
        val previous = worker
        current.value = MicState(MicPhase.CONNECTING)
        worker = thread(name = "mic-test") {
            previous?.join(1_500)
            capture(id, audio)
        }
        return true
    }

    fun play(clean: Boolean) {
        if (voice.isEmpty()) return
        stop()
        val id = session
        val result = current.value.result
        current.value = MicState(MicPhase.PLAYING, result = result)
        thread(name = "mic-play") { replay(id, clean, result) }
    }

    fun stop() {
        session++
        current.value = current.value.copy(phase = MicPhase.IDLE, level = 0f)
    }

    fun clear() {
        stop()
        voice = ShortArray(0)
        current.value = MicState()
    }

    private fun connect(audio: AudioManager) {
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.availableCommunicationDevices.firstOrNull { it.type in types }?.let { audio.setCommunicationDevice(it) }
        } else {
            @Suppress("DEPRECATION")
            audio.startBluetoothSco()
            @Suppress("DEPRECATION")
            audio.isBluetoothScoOn = true
        }
    }

    private fun connected(audio: AudioManager): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        audio.communicationDevice?.type in types
    } else {
        @Suppress("DEPRECATION")
        audio.isBluetoothScoOn
    }

    private fun disconnect(audio: AudioManager, mode: Int) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audio.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audio.isBluetoothScoOn = false
                @Suppress("DEPRECATION")
                audio.stopBluetoothSco()
            }
        }
        runCatching { audio.mode = mode }
    }

    @SuppressLint("MissingPermission")
    private fun capture(id: Int, audio: AudioManager) {
        val mode = audio.mode
        var record: AudioRecord? = null
        var result = MicResult.FAILED
        try {
            connect(audio)
            var waited = 0
            while (id == session && waited < 5_000 && (waited < 1_200 || !connected(audio))) {
                Thread.sleep(100)
                waited += 100
            }
            if (id != session) return
            val size = maxOf(
                AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
                4_096,
            )
            val source = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                size * 2,
            )
            record = source
            audio.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.type in types }?.let { source.setPreferredDevice(it) }
            source.startRecording()
            current.value = MicState(MicPhase.RECORDING)
            val samples = ShortArray(RATE * SECONDS)
            var filled = 0
            var peak = 0
            var tws = false
            while (id == session && filled < samples.size) {
                val count = source.read(samples, filled, minOf(800, samples.size - filled))
                if (count <= 0) break
                var loud = 0
                for (index in filled until filled + count) loud = maxOf(loud, abs(samples[index].toInt()))
                filled += count
                peak = maxOf(peak, loud)
                if (source.routedDevice?.type in types) tws = true
                if (id == session) current.value = MicState(MicPhase.RECORDING, loud / 32_768f)
            }
            if (id != session) return
            voice = samples.copyOf(filled)
            result = when {
                filled == 0 -> MicResult.FAILED
                !tws -> MicResult.PHONE
                peak < 250 -> MicResult.QUIET
                else -> MicResult.GOOD
            }
            PodsRepository.log("tes mic: $result, puncak $peak")
        } catch (error: Throwable) {
            PodsRepository.log("tes mic gagal: ${error.message}")
        } finally {
            record?.let { runCatching { it.release() } }
            disconnect(audio, mode)
            if (id == session) current.value = MicState(result = result)
        }
    }

    private fun replay(id: Int, clean: Boolean, result: MicResult) {
        var track: AudioTrack? = null
        try {
            val samples = prepare(voice, clean)
            val player = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track = player
            player.write(samples, 0, samples.size)
            player.play()
            val limit = samples.size * 1_000L / RATE + 1_500
            var waited = 0L
            while (id == session && waited < limit && player.playbackHeadPosition < samples.size) {
                Thread.sleep(100)
                waited += 100
            }
        } catch (error: Throwable) {
            PodsRepository.log("putar tes mic gagal: ${error.message}")
        } finally {
            track?.let { runCatching { it.release() } }
            if (id == session) current.value = MicState(result = result)
        }
    }

    private fun prepare(source: ShortArray, clean: Boolean): ShortArray {
        val samples = source.copyOf()
        if (clean) {
            val filter = VoiceFilter(RATE, 1)
            val block = ShortArray(VoiceFilter.HOP)
            for (start in 0..samples.size - block.size step block.size) {
                System.arraycopy(samples, start, block, 0, block.size)
                filter.process(block, FocusMode.VOICE, 85)
                System.arraycopy(block, 0, samples, start, block.size)
            }
        }
        val peak = samples.maxOfOrNull { abs(it.toInt()) } ?: 0
        if (peak == 0) return samples
        val gain = (24_000f / peak).coerceIn(1f, 8f)
        for (index in samples.indices) samples[index] = (samples[index] * gain).coerceIn(-32_768f, 32_767f).toInt().toShort()
        return samples
    }
}
