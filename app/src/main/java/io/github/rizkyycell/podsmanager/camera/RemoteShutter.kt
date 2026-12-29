package io.github.rizkyycell.podsmanager.camera

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import io.github.rizkyycell.podsmanager.data.PodsRepository

class RemoteShutter(private val context: Context, private val onPress: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var session: MediaSession? = null
    private var silence: AudioTrack? = null
    private var focus: AudioFocusRequest? = null
    private var lastPress = 0L

    fun start() {
        if (session != null) return
        PodsRepository.exclusiveAudio.value = true
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { }
            .build()
        focus = request
        audio.requestAudioFocus(request)
        session = MediaSession(context, "camera").apply {
            setCallback(callback)
            setPlaybackState(playing())
            isActive = true
        }
        startSilence(attributes)
    }

    fun stop() {
        silence?.let { track -> runCatching { track.release() } }
        silence = null
        session?.let {
            it.isActive = false
            it.release()
        }
        session = null
        focus?.let { audio.abandonAudioFocusRequest(it) }
        focus = null
        PodsRepository.exclusiveAudio.value = false
    }

    private val callback = object : MediaSession.Callback() {
        override fun onMediaButtonEvent(intent: Intent): Boolean {
            val event = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            if (event == null || event.keyCode !in keys) return super.onMediaButtonEvent(intent)
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) press()
            return true
        }

        override fun onPlay() = press()

        override fun onPause() = press()

        override fun onSkipToNext() = press()

        override fun onSkipToPrevious() = press()
    }

    private fun press() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPress < MIN_GAP) return
        lastPress = now
        session?.setPlaybackState(playing())
        onPress()
    }

    private fun playing(): PlaybackState = PlaybackState.Builder()
        .setActions(
            PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS,
        )
        .setState(PlaybackState.STATE_PLAYING, 0L, 1f)
        .build()

    private fun startSilence(attributes: AudioAttributes) {
        runCatching {
            val samples = ShortArray(RATE)
            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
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
            silence = track
            track.write(samples, 0, samples.size)
            track.setLoopPoints(0, samples.size, -1)
            track.play()
        }.onFailure { PodsRepository.log("tombol kamera TWS gagal: ${it.message}") }
    }

    private companion object {
        const val RATE = 44_100
        const val MIN_GAP = 700L
        val keys = setOf(
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_STOP,
            KeyEvent.KEYCODE_HEADSETHOOK,
        )
    }
}
