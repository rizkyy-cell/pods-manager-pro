package io.github.rizkyycell.podsmanager.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import androidx.core.content.ContextCompat
import io.github.rizkyycell.podsmanager.core.LoopSource
import io.github.rizkyycell.podsmanager.core.NoiseGenerator
import io.github.rizkyycell.podsmanager.core.NoiseKind
import io.github.rizkyycell.podsmanager.core.SoundSource
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.nio.ByteOrder
import kotlin.concurrent.thread

object AmbientPlayer {
    private const val RATE = 44_100
    private const val FILE_RATE = 32_000
    private const val MODE_CHECK = 700L
    private const val MAX_SAMPLES = FILE_RATE * 90
    private val current = MutableStateFlow<NoiseKind?>(null)
    val playing: StateFlow<NoiseKind?> = current.asStateFlow()

    @Volatile
    private var session = 0

    @Volatile
    private var volume = 0.4f

    @Volatile
    private var held = false

    @Volatile
    private var duck = 1f
    private var audio: AudioManager? = null
    private var focus: AudioFocusRequest? = null
    private var owner: Context? = null

    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = stop()
    }

    fun setVolume(percent: Int) {
        volume = percent.coerceIn(0, 100) / 100f
    }

    fun start(source: Context, kind: NoiseKind, percent: Int, mix: Boolean) {
        stop()
        setVolume(percent)
        held = false
        duck = 1f
        val context = source.applicationContext
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val manager = context.getSystemService(AudioManager::class.java)
        audio = manager
        if (!mix) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener { onFocus(it) }
                .build()
            focus = request
            manager.requestAudioFocus(request)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                unplugged,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_EXPORTED,
            )
            owner = context
        }
        val id = session
        current.value = kind
        thread(name = "ambient") { run(context, manager, id, kind, attributes) }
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
        owner?.let { context -> runCatching { context.unregisterReceiver(unplugged) } }
        owner = null
        current.value = null
    }

    private fun onFocus(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> stop()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> held = true
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> duck = 0.25f
            AudioManager.AUDIOFOCUS_GAIN -> {
                held = false
                duck = 1f
            }
        }
    }

    private fun run(context: Context, manager: AudioManager, id: Int, kind: NoiseKind, attributes: AudioAttributes) {
        var track: AudioTrack? = null
        try {
            val file = kind.file
            val source: SoundSource = if (file == null) NoiseGenerator(kind) else LoopSource(decode(context, file) { id == session })
            val rate = if (file == null) RATE else FILE_RATE
            val minimum = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val player = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(rate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(maxOf(minimum, rate))
                .build()
            track = player
            val buffer = ShortArray(4_096)
            var running = false
            var call = false
            var checkedAt = 0L
            while (id == session) {
                val now = SystemClock.elapsedRealtime()
                if (now - checkedAt > MODE_CHECK) {
                    checkedAt = now
                    call = manager.mode != AudioManager.MODE_NORMAL
                }
                if (held || call) {
                    if (running) player.pause()
                    running = false
                    Thread.sleep(200)
                    continue
                }
                if (!running) player.play()
                running = true
                source.fill(buffer)
                player.setVolume(volume * duck)
                if (player.write(buffer, 0, buffer.size) < 0) break
            }
        } catch (error: Throwable) {
            PodsRepository.log("suara latar gagal: ${error.message}")
        } finally {
            track?.let { runCatching { it.release() } }
            if (id == session) current.value = null
        }
    }

    private fun decode(context: Context, name: String, wanted: () -> Boolean): ShortArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var descriptor: AssetFileDescriptor? = null
        try {
            val file = context.assets.openFd("sounds/$name.ogg")
            descriptor = file
            extractor.setDataSource(file.fileDescriptor, file.startOffset, file.length)
            extractor.selectTrack(0)
            val format = extractor.getTrackFormat(0)
            val active = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = active
            active.configure(format, null, null, 0)
            active.start()
            var result = ShortArray(FILE_RATE * 30)
            var size = 0
            var sent = false
            val info = MediaCodec.BufferInfo()
            while (wanted()) {
                if (!sent) {
                    val slot = active.dequeueInputBuffer(10_000)
                    if (slot >= 0) {
                        val count = extractor.readSampleData(active.getInputBuffer(slot)!!, 0)
                        if (count < 0) {
                            active.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sent = true
                        } else {
                            active.queueInputBuffer(slot, 0, count, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val slot = active.dequeueOutputBuffer(info, 10_000)
                if (slot < 0) continue
                val output = active.getOutputBuffer(slot)!!
                val shorts = output.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                val count = minOf(shorts.remaining(), MAX_SAMPLES - size)
                if (size + count > result.size) result = result.copyOf(minOf(MAX_SAMPLES, maxOf(result.size * 2, size + count)))
                shorts.get(result, size, count)
                size += count
                active.releaseOutputBuffer(slot, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || size >= MAX_SAMPLES) break
            }
            if (size == 0 && wanted()) throw IOException("rekaman kosong")
            return result.copyOf(maxOf(size, 1))
        } finally {
            codec?.let { active -> runCatching { active.release() } }
            extractor.release()
            runCatching { descriptor?.close() }
        }
    }
}
