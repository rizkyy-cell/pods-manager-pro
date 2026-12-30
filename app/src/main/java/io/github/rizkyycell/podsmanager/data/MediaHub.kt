package io.github.rizkyycell.podsmanager.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import io.github.rizkyycell.podsmanager.service.NotificationReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlaying(
    val app: String,
    val title: String,
    val artist: String,
    val playing: Boolean,
    val cover: Bitmap?,
)

object MediaHub {
    private const val COVER = 320
    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var own = ""
    private val current = MutableStateFlow<NowPlaying?>(null)
    val now: StateFlow<NowPlaying?> = current.asStateFlow()

    private val changed = MediaSessionManager.OnActiveSessionsChangedListener { pick(it.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()

        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()

        override fun onSessionDestroyed() = refresh()
    }

    fun allowed(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun start(source: Context) {
        val context = source.applicationContext
        if (manager != null || !allowed(context)) return
        own = context.packageName
        val service = context.getSystemService(MediaSessionManager::class.java) ?: return
        val component = ComponentName(context, NotificationReader::class.java)
        runCatching {
            service.addOnActiveSessionsChangedListener(changed, component)
            manager = service
            reader = component
            refresh()
        }.onFailure { PodsRepository.log("info pemutar ditolak: ${it.message}") }
    }

    fun stop() {
        runCatching { manager?.removeOnActiveSessionsChangedListener(changed) }
        manager = null
        controller?.unregisterCallback(callback)
        controller = null
        current.value = null
    }

    fun toggle(audio: AudioManager) {
        val target = controller
        when {
            target == null -> key(audio, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            playing(target) -> target.transportControls.pause()
            else -> target.transportControls.play()
        }
    }

    fun play(audio: AudioManager) = controller?.transportControls?.play() ?: key(audio, KeyEvent.KEYCODE_MEDIA_PLAY)

    fun pause(audio: AudioManager) = controller?.transportControls?.pause() ?: key(audio, KeyEvent.KEYCODE_MEDIA_PAUSE)

    fun next(audio: AudioManager) = controller?.transportControls?.skipToNext() ?: key(audio, KeyEvent.KEYCODE_MEDIA_NEXT)

    fun previous(audio: AudioManager) =
        controller?.transportControls?.skipToPrevious() ?: key(audio, KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    private var reader: ComponentName? = null

    private fun refresh() {
        val service = manager ?: return
        runCatching { pick(service.getActiveSessions(reader)) }
    }

    private fun pick(sessions: List<MediaController>) {
        val others = sessions.filter { it.packageName != own }
        val next = others.firstOrNull { playing(it) }
            ?: others.firstOrNull { it.packageName == controller?.packageName }
            ?: others.firstOrNull()
        if (next?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = next
            next?.registerCallback(callback)
        }
        publish()
    }

    private fun publish() {
        val active = controller
        if (active == null) {
            current.value = null
            return
        }
        val data = active.metadata
        if (!playing(active) && data?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrEmpty()) {
            current.value = null
            return
        }
        val cover = data?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: data?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        current.value = NowPlaying(
            app = active.packageName,
            title = data?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            artist = data?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            playing = playing(active),
            cover = cover?.let { runCatching { shrink(it) }.getOrNull() },
        )
    }

    private fun shrink(source: Bitmap): Bitmap {
        val side = maxOf(source.width, source.height)
        if (side <= COVER) return source
        val scale = COVER.toFloat() / side
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun playing(target: MediaController) = target.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun key(audio: AudioManager, code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}
