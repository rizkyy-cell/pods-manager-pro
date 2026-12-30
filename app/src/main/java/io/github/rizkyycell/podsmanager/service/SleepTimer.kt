package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import io.github.rizkyycell.podsmanager.data.PodsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

fun AudioManager.pauseMedia() {
    dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
    dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
}

object SleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private val end = MutableStateFlow<Long?>(null)
    val endsAt: StateFlow<Long?> = end.asStateFlow()

    fun start(context: Context, minutes: Int) {
        cancel()
        if (minutes <= 0) return
        val audio = context.applicationContext.getSystemService(AudioManager::class.java)
        val time = minutes * 60_000L
        end.value = System.currentTimeMillis() + time
        handler.postDelayed({
            end.value = null
            AmbientPlayer.stop()
            audio.pauseMedia()
            PodsRepository.log("timer tidur: musik dijeda")
        }, time)
    }

    fun cancel() {
        handler.removeCallbacksAndMessages(null)
        end.value = null
    }
}
