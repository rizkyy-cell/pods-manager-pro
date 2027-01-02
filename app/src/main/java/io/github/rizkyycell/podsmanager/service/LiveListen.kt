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
import io.github.rizkyycell.podsmanager.core.FocusMode
import io.github.rizkyycell.podsmanager.core.StereoCheck
import io.github.rizkyycell.podsmanager.core.VoiceFilter
import io.github.rizkyycell.podsmanager.core.Widener
import io.github.rizkyycell.podsmanager.data.PodsRepository
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object LiveListen {
    private const val RATE = 44_100
    private const val HOP = VoiceFilter.HOP
    private const val TYPE_BLE_HEADSET = 26
    private val current = MutableStateFlow(false)
    val active: StateFlow<Boolean> = current.asStateFlow()

    @Volatile
    private var session = 0
    @Volatile
    var gain = 2
    @Volatile
    var stereo = false
    @Volatile
    var focus = FocusMode.NORMAL
    @Volatile
    var strength = 70

    private val sides = MutableStateFlow<Boolean?>(null)
    val real: StateFlow<Boolean?> = sides.asStateFlow()

    fun start(context: Context): Boolean {
        stop()
        val audio = context.getSystemService(AudioManager::class.java)
        val output = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == TYPE_BLE_HEADSET || it.type == 2
        } ?: return false
        val input = audio.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC
        }
        val id = session
        current.value = true
        thread(name = "live-listen") { run(id, input, output) }
        return true
    }

    fun stop() {
        session++
        current.value = false
    }

    @SuppressLint("MissingPermission")
    private fun run(id: Int, input: AudioDeviceInfo?, output: AudioDeviceInfo) {
        var record: AudioRecord? = null
        var track: AudioTrack? = null
        try {
            val wide = stereo
            sides.value = null
            val channels = if (wide) 2 else 1
            val double = if (wide) open(MediaRecorder.AudioSource.CAMCORDER, AudioFormat.CHANNEL_IN_STEREO) else null
            val source = double ?: open(MediaRecorder.AudioSource.MIC, AudioFormat.CHANNEL_IN_MONO) ?: error("mikrofon tidak bisa dibuka")
            record = source
            input?.let { source.setPreferredDevice(it) }
            val outputMask = if (wide) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
            val size = maxOf(AudioTrack.getMinBufferSize(RATE, outputMask, AudioFormat.ENCODING_PCM_16BIT), HOP * channels * 4)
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
                        .setChannelMask(outputMask)
                        .build(),
                )
                .setBufferSizeInBytes(size)
                .build()
            track = player
            player.setPreferredDevice(output)
            source.startRecording()
            player.play()
            val single = ShortArray(HOP)
            val buffer = ShortArray(HOP * channels)
            val check = StereoCheck()
            val widener = Widener(RATE)
            var filter: VoiceFilter? = null
            if (wide && double == null) sides.value = false
            while (id == session) {
                val target = if (wide && double == null) single else buffer
                if (source.read(target, 0, target.size) < target.size) break
                if (target === single) {
                    for (index in 0 until HOP) {
                        buffer[index * 2] = single[index]
                        buffer[index * 2 + 1] = single[index]
                    }
                }
                if (wide) {
                    if (sides.value == null) check.add(buffer)?.let { if (id == session) sides.value = it }
                    if (sides.value == false) widener.process(buffer)
                }
                val mode = focus
                if (mode == FocusMode.NORMAL) {
                    filter = null
                } else {
                    val active = filter ?: VoiceFilter(RATE, channels).also { filter = it }
                    active.process(buffer, mode, strength)
                }
                val boost = gain
                for (index in buffer.indices) {
                    buffer[index] = (buffer[index] * boost).coerceIn(-32_768, 32_767).toShort()
                }
                player.write(buffer, 0, buffer.size)
                if (player.routedDevice?.id?.let { it != output.id } == true) break
            }
        } catch (error: Throwable) {
            PodsRepository.log("dengar sekitar gagal: ${error.message}")
        } finally {
            record?.let { runCatching { it.release() } }
            track?.let { runCatching { it.release() } }
            if (id == session) current.value = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun open(source: Int, mask: Int): AudioRecord? = runCatching {
        val frame = if (mask == AudioFormat.CHANNEL_IN_STEREO) 4 else 2
        val size = maxOf(AudioRecord.getMinBufferSize(RATE, mask, AudioFormat.ENCODING_PCM_16BIT), HOP * frame * 2)
        AudioRecord(source, RATE, mask, AudioFormat.ENCODING_PCM_16BIT, size * 2).takeIf { record ->
            (record.state == AudioRecord.STATE_INITIALIZED).also { if (!it) record.release() }
        }
    }.getOrNull()
}
