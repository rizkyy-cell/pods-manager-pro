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
import io.github.rizkyycell.podsmanager.data.PodsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread

object LiveListen {
    private const val RATE = 44_100
    private const val TYPE_BLE_HEADSET = 26
    private val current = MutableStateFlow(false)
    val active: StateFlow<Boolean> = current.asStateFlow()

    @Volatile
    private var session = 0
    @Volatile
    var gain = 2

    fun start(context: Context): Boolean {
        stop()
        val audio = context.getSystemService(AudioManager::class.java)
        val output = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == TYPE_BLE_HEADSET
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
            val size = maxOf(
                AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
                2_048,
            )
            val source = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                size * 2,
            )
            record = source
            input?.let { source.setPreferredDevice(it) }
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
                .setBufferSizeInBytes(size * 2)
                .build()
            track = player
            player.setPreferredDevice(output)
            source.startRecording()
            player.play()
            val buffer = ShortArray(512)
            while (id == session) {
                val count = source.read(buffer, 0, buffer.size)
                if (count < 0) break
                for (index in 0 until count) {
                    buffer[index] = (buffer[index] * gain).coerceIn(-32_768, 32_767).toShort()
                }
                player.write(buffer, 0, count)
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
}
