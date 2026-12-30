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
import androidx.core.app.NotificationCompat
import io.github.rizkyycell.podsmanager.MainActivity
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.FullChargeGate
import io.github.rizkyycell.podsmanager.core.LowBatteryGate
import io.github.rizkyycell.podsmanager.core.WearChange
import io.github.rizkyycell.podsmanager.core.WearTracker
import io.github.rizkyycell.podsmanager.data.MediaHub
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
    private var chargeSeen = false
    private val idleSince = HashMap<String, Long>()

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
        if (change == WearChange.NONE) return
        val now = SystemClock.elapsedRealtime()
        if (change == WearChange.REMOVED && settings.autoPause && audio.isMusicActive) {
            MediaHub.pause(audio)
            pausedAt = now
            PodsRepository.log("jeda otomatis")
        } else if (change == WearChange.RETURNED) {
            val since = pausedAt ?: return
            pausedAt = null
            if (settings.autoResume && now - since < RESUME_WINDOW && !audio.isMusicActive) {
                MediaHub.play(audio)
                PodsRepository.log("lanjut otomatis")
            }
        }
    }

    private fun handleLevels(state: PodsState) {
        val settings = Prefs.settings.value
        watchCharging(state, settings.notCharging)
        if (!greeted && state.hasData) {
            greeted = true
            if (settings.announceConnect) announcer.say(greeting(settings.connectText, state))
            if (settings.connectNotice) {
                notice(CONNECT_ID, "${state.shownName ?: "TWS"} tersambung", state.summary())
            }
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

    fun speakBattery() = announcer.say(Companion.spoken(PodsRepository.state.value))

    private fun watchCharging(state: PodsState, enabled: Boolean) {
        val pods = listOf("Earbud kiri" to state.left, "Earbud kanan" to state.right)
        if (pods.any { it.second.charging && !it.second.estimated }) chargeSeen = true
        if (!enabled || !chargeSeen) return
        val now = SystemClock.elapsedRealtime()
        pods.forEach { (name, level) ->
            val percent = level.percent
            val idle = level.inCase && level.estimated && percent != null && percent < 90
            if (!idle) {
                idleSince.remove(name)
                return@forEach
            }
            val since = idleSince.getOrPut(name) { now }
            if (since > 0 && now - since > IDLE_LIMIT) {
                idleSince[name] = 0L
                notice(IDLE_ID, "Earbud tidak mengisi", "$name $percent% di dalam case, cek posisinya")
            }
        }
    }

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

    companion object {
        private const val CHANNEL_ID = "low_battery"
        private const val NOTIFICATION_ID = 2
        private const val FULL_ID = 3
        private const val CONNECT_ID = 5
        private const val IDLE_ID = 6
        private const val IDLE_LIMIT = 4 * 60_000L
        private const val ROUTE_DELAY = 2_000L
        private const val RESUME_WINDOW = 10 * 60_000L

        fun spoken(state: PodsState): String {
            val levels = listOf("Kiri" to state.left, "kanan" to state.right, "case" to state.case)
                .filter { it.second.percent != null }
            if (levels.isEmpty()) return state.single?.let { "Baterai $it persen" } ?: "Baterai belum terbaca"
            return levels.joinToString(", ", prefix = "Baterai. ") { (name, level) -> "$name ${level.percent} persen" }
        }

        fun greeting(text: String, state: PodsState): String =
            if (text.isBlank()) spoken(state) else text.trim() + ". " + spoken(state)
    }
}
