package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import io.github.rizkyycell.podsmanager.core.NoiseGenerator
import io.github.rizkyycell.podsmanager.core.NoiseKind
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread

object AmbientPlayer {
    private const val RATE = 44_100
    private val current = MutableStateFlow<NoiseKind?>(null)
    val playing: StateFlow<NoiseKind?> = current.asStateFlow()

    @Volatile
    private var session = 0
    @Volatile
    private var volume = 0.4f
    private var audio: AudioManager? = null
    private var focus: AudioFocusRequest? = null

    fun setVolume(percent: Int) {
        volume = percent.coerceIn(0, 100) / 100f
    }

    fun start(context: Context, kind: NoiseKind, percent: Int, mix: Boolean) {
        stop()
        setVolume(percent)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val manager = context.applicationContext.getSystemService(AudioManager::class.java)
        audio = manager
        if (!mix) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener { change -> if (change == AudioManager.AUDIOFOCUS_LOSS) stop() }
                .build()
            focus = request
            manager.requestAudioFocus(request)
        }
        val id = session
        current.value = kind
        thread(name = "ambient") { run(id, kind, attributes) }
    }

    fun toggle(context: Context) {
        if (current.value != null) {
            stop()
            return
        }
        val settings = Prefs.settings.value
        start(context, settings.noiseKind, settings.noiseVolume, settings.noiseMix)
    }

    fun stop() {
        session++
        focus?.let { audio?.abandonAudioFocusRequest(it) }
        focus = null
        current.value = null
    }

    private fun run(id: Int, kind: NoiseKind, attributes: AudioAttributes) {
        var track: AudioTrack? = null
        try {
            val minimum = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val player = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(maxOf(minimum, RATE))
                .build()
            track = player
            val generator = NoiseGenerator(kind, RATE)
            val buffer = ShortArray(2_048)
            player.play()
            while (id == session) {
                generator.fill(buffer)
                player.setVolume(volume)
                if (player.write(buffer, 0, buffer.size) < 0) break
            }
        } catch (error: Throwable) {
            PodsRepository.log("suara latar gagal: ${error.message}")
        } finally {
            track?.let { runCatching { it.release() } }
            if (id == session) current.value = null
        }
    }
}
