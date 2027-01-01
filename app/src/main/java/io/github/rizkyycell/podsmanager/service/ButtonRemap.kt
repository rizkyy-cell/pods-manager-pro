package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import io.github.rizkyycell.podsmanager.core.ButtonAction
import io.github.rizkyycell.podsmanager.core.ButtonMap
import io.github.rizkyycell.podsmanager.core.PodButton
import io.github.rizkyycell.podsmanager.core.Touch
import io.github.rizkyycell.podsmanager.core.TouchLog
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class ButtonRemap(private val context: Context, private val onAction: (ButtonAction) -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var session: MediaSession? = null
    private var silence: AudioTrack? = null

    fun update(settings: Settings, connected: Boolean, music: Boolean) {
        val mapped = settings.buttonsOn && ButtonMap.changed(ButtonMap.decode(settings.buttonMap))
        val wanted = connected && (testing.value || (mapped && music && MediaHub.now.value != null))
        if (wanted) open() else close()
    }

    fun close() {
        silence?.let { track -> runCatching { track.release() } }
        silence = null
        session?.let {
            runCatching {
                it.isActive = false
                it.release()
            }
        }
        session = null
    }

    private fun open() {
        if (session != null) return
        runCatching {
            session = MediaSession(context, "tombol").apply {
                setCallback(callback)
                setPlaybackState(playing())
                isActive = true
            }
            startSilence()
        }.onFailure {
            PodsRepository.log("tombol TWS gagal: ${it.message}")
            close()
        }
    }

    private val callback = object : MediaSession.Callback() {
        override fun onMediaButtonEvent(intent: Intent): Boolean {
            val event = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            val button = event?.let { ButtonMap.button(it.keyCode) } ?: return super.onMediaButtonEvent(intent)
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) press(button)
            return true
        }

        override fun onPlay() = press(PodButton.TOGGLE)

        override fun onPause() = press(PodButton.TOGGLE)

        override fun onSkipToNext() = press(PodButton.NEXT)

        override fun onSkipToPrevious() = press(PodButton.PREVIOUS)
    }

    private fun press(button: PodButton) {
        session?.setPlaybackState(playing())
        PodsRepository.log("tombol TWS: ${button.label}")
        if (testing.value) {
            touches.update { TouchLog.press(it, button, SystemClock.elapsedRealtime()) }
            return
        }
        when (val action = ButtonMap.resolve(button, ButtonMap.decode(Prefs.settings.value.buttonMap))) {
            ButtonAction.TOGGLE -> MediaHub.toggle(audio)
            ButtonAction.NEXT -> MediaHub.next(audio)
            ButtonAction.PREVIOUS -> MediaHub.previous(audio)
            ButtonAction.VOLUME_UP -> volume(AudioManager.ADJUST_RAISE)
            ButtonAction.VOLUME_DOWN -> volume(AudioManager.ADJUST_LOWER)
            ButtonAction.MUTE -> volume(AudioManager.ADJUST_TOGGLE_MUTE)
            ButtonAction.DEFAULT, ButtonAction.NOTHING -> Unit
            else -> onAction(action)
        }
    }

    private fun volume(direction: Int) {
        runCatching { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI) }
    }

    private fun playing(): PlaybackState = PlaybackState.Builder()
        .setActions(
            PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS,
        )
        .setState(PlaybackState.STATE_PLAYING, 0L, 1f)
        .build()

    private fun startSilence() {
        val samples = ShortArray(RATE)
        val track = AudioTrack.Builder()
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
    }

    companion object {
        private const val RATE = 44_100
        val testing = MutableStateFlow(false)
        val touches = MutableStateFlow<List<Touch>>(emptyList())

        @Volatile
        private var phoneKey = 0L

        fun onPhoneKey() {
            phoneKey = SystemClock.elapsedRealtime()
        }

        suspend fun watchVolume(context: Context) {
            val audio = context.getSystemService(AudioManager::class.java)
            val top = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            var before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            while (true) {
                delay(60)
                val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                if (now == before) continue
                val time = SystemClock.elapsedRealtime()
                if (time - phoneKey > 800) {
                    touches.update { TouchLog.volume(it, before * 100 / top, now * 100 / top, time) }
                    PodsRepository.log("geser TWS: volume $before ke $now")
                }
                before = now
            }
        }

        fun volumeEdge(context: Context): Boolean {
            val audio = context.getSystemService(AudioManager::class.java)
            val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            return now == 0 || now == audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        }
    }
}
