package io.github.rizkyycell.podsmanager.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import io.github.rizkyycell.podsmanager.MainActivity
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.FullChargeGate
import io.github.rizkyycell.podsmanager.core.LowBatteryGate
import io.github.rizkyycell.podsmanager.core.WearChange
import io.github.rizkyycell.podsmanager.core.WearTracker
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Prefs

class Automation(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val wear = WearTracker()
    private val lowBattery = LowBatteryGate()
    private val full = FullChargeGate()
    private val announcer = Announcer(context)
    private val handler = Handler(Looper.getMainLooper())
    private var pausedAt: Long? = null
    private var greeted = true

    fun onConnected() {
        wear.reset()
        pausedAt = null
        greeted = false
        val settings = Prefs.settings.value
        limitVolume(settings.connectVolume)
        settings.connectApp?.let { open(it) }
    }

    private fun limitVolume(percent: Int) {
        if (percent <= 0) return
        handler.postDelayed({
            runCatching {
                val target = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * percent / 100
                if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) > target) {
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                }
            }
        }, ROUTE_DELAY)
    }

    private fun open(name: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(name) ?: return
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { PodsRepository.log("aplikasi tidak bisa dibuka: ${it.message}") }
    }

    fun onDisconnected() {
        handler.removeCallbacksAndMessages(null)
        wear.reset()
        pausedAt = null
        greeted = true
        announcer.close()
    }

    fun onReading(state: PodsState, confirmed: Boolean = false) {
        handleWear(state, confirmed)
        handleLevels(state)
    }

    fun close() = announcer.close()

    private fun handleWear(state: PodsState, confirmed: Boolean) {
        val change = wear.update(state.left, state.right, state.earSeen, confirmed)
        val settings = Prefs.settings.value
        if (change == WearChange.NONE || PodsRepository.exclusiveAudio.value) return
        val now = SystemClock.elapsedRealtime()
        if (change == WearChange.REMOVED && settings.autoPause && audio.isMusicActive) {
            press(KeyEvent.KEYCODE_MEDIA_PAUSE)
            pausedAt = now
            PodsRepository.log("jeda otomatis")
        } else if (change == WearChange.RETURNED) {
            val since = pausedAt ?: return
            pausedAt = null
            if (settings.autoResume && now - since < RESUME_WINDOW && !audio.isMusicActive) {
                press(KeyEvent.KEYCODE_MEDIA_PLAY)
                PodsRepository.log("lanjut otomatis")
            }
        }
    }

    private fun handleLevels(state: PodsState) {
        val settings = Prefs.settings.value
        if (!greeted && state.hasData) {
            greeted = true
            if (settings.announceConnect) announcer.say(spoken(state))
        }
        val done = listOf("Earbud kiri" to state.left, "Earbud kanan" to state.right, "Case" to state.case)
            .filter { (name, level) -> full.check(name, level) }
        if (settings.fullAlert && done.isNotEmpty()) {
            notice(FULL_ID, "Baterai TWS penuh", done.joinToString(", ") { it.first })
        }
        if (!settings.lowBattery) return
        val low = listOf("Earbud kiri" to state.left, "Earbud kanan" to state.right, "Case" to state.case)
            .filter { (name, level) -> lowBattery.check(name, level, settings.lowBatteryLevel) }
        if (low.isEmpty()) return
        val text = low.joinToString(", ") { (name, level) -> "$name ${level.percent}%" }
        notice(NOTIFICATION_ID, "Baterai TWS lemah", text)
        if (settings.announceLow) announcer.say("Baterai lemah. " + text.replace("%", " persen"))
    }

    private fun spoken(state: PodsState): String =
        listOf("Kiri" to state.left, "kanan" to state.right, "case" to state.case)
            .filter { it.second.percent != null }
            .joinToString(", ", prefix = "Baterai. ") { (name, level) -> "$name ${level.percent} persen" }

    @SuppressLint("MissingPermission")
    private fun notice(id: Int, title: String, text: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "Peringatan baterai", NotificationManager.IMPORTANCE_HIGH)
        manager.createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_buds)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(id, notification)
    }

    private fun press(code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private companion object {
        const val CHANNEL_ID = "low_battery"
        const val NOTIFICATION_ID = 2
        const val FULL_ID = 3
        const val ROUTE_DELAY = 2_000L
        const val RESUME_WINDOW = 10 * 60_000L
    }
}
