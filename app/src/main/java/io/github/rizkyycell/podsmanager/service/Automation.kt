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
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.ConnectMusic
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

    private val quiet = context.getSharedPreferences("quiet", Context.MODE_PRIVATE)
    private var guardUntil = 0L
    private var blocked = 0
    private var before: PodsState? = null

    private val guardTask = object : Runnable {
        override fun run() {
            if (SystemClock.elapsedRealtime() > guardUntil || blocked >= MAX_BLOCK) return
            if (audio.isMusicActive && AmbientPlayer.playing.value == null) {
                blocked++
                MediaHub.pause(audio)
                PodsRepository.log("musik otomatis dicegah")
                handler.postDelayed(this, 1_200L)
            } else {
                handler.postDelayed(this, 200L)
            }
        }
    }

    private fun guard() {
        if (Prefs.settings.value.connectMusic != ConnectMusic.BLOCK || audio.isMusicActive) return
        guardUntil = SystemClock.elapsedRealtime() + Prefs.settings.value.guardSeconds * 1_000L
        blocked = 0
        handler.removeCallbacks(guardTask)
        handler.post(guardTask)
    }

    private fun holdQuiet() {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (quiet.getBoolean("held", false)) return
        if (!Prefs.settings.value.connectQuiet || !manager.isNotificationPolicyAccessGranted) return
        if (manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
        runCatching {
            manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            quiet.edit().putBoolean("held", true).apply()
        }.onFailure { PodsRepository.log("mode senyap ditolak: ${it.message}") }
    }

    fun releaseQuiet() {
        if (!quiet.getBoolean("held", false)) return
        quiet.edit().putBoolean("held", false).apply()
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.isNotificationPolicyAccessGranted) return
        runCatching { manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
    }

    fun onConnected() {
        before = null
        holdQuiet()
        guard()
        if (Prefs.settings.value.connectMusic == ConnectMusic.PLAY) {
            handler.postDelayed({ if (!audio.isMusicActive) MediaHub.play(audio) }, ROUTE_DELAY)
        }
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
        before = null
        releaseQuiet()
        announcer.close()
    }

    fun onReading(state: PodsState, confirmed: Boolean = false) {
        val old = before
        before = state
        if (old != null && (old.left.inCase && !state.left.inCase || old.right.inCase && !state.right.inCase)) guard()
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
        greet(state)
        val solo = state.solo
        val parts = if (solo != null) {
            listOf((state.shownName ?: "TWS") to solo)
        } else {
            listOf(tr("Earbud kiri") to state.left, tr("Earbud kanan") to state.right, tr("Case") to state.case)
        }
        val done = parts
            .filter { (name, level) -> full.check(name, level) }
        if (settings.fullAlert && done.isNotEmpty()) {
            notice(FULL_ID, tr("Baterai penuh"), done.joinToString(", ") { it.first })
        }
        if (!settings.lowBattery) return
        val low = parts
            .filter { (name, level) -> lowBattery.check(name, level, settings.lowBatteryLevel) }
        if (low.isEmpty()) return
        val text = low.joinToString(", ") { (name, level) -> "$name ${level.percent}%" }
        notice(NOTIFICATION_ID, tr("Baterai lemah"), text)
        if (settings.announceLow) announcer.say(tr("Baterai lemah") + ". " + text)
    }

    fun greet(state: PodsState) {
        if (greeted || !state.ready) return
        greeted = true
        val settings = Prefs.settings.value
        if (settings.announceConnect) announcer.say(greeting(settings.connectText, state))
        if (settings.connectNotice) {
            notice(CONNECT_ID, tr("{0} tersambung", state.shownName ?: "TWS"), state.summary())
        }
    }

    fun speakBattery() = announcer.say(Companion.spoken(PodsRepository.state.value))

    private fun watchCharging(state: PodsState, enabled: Boolean) {
        val pods = listOf(tr("Earbud kiri") to state.left, tr("Earbud kanan") to state.right)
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
                notice(IDLE_ID, tr("Earbud tidak mengisi"), tr("{0} {1}% di dalam case, cek posisinya", name, percent))
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun notice(id: Int, title: String, text: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, tr("Peringatan baterai"), NotificationManager.IMPORTANCE_HIGH)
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
        private const val MAX_BLOCK = 2
        private const val RESUME_WINDOW = 10 * 60_000L

        fun spoken(state: PodsState): String {
            if (state.wired) return tr("Tersambung")
            state.solo?.percent?.let { return tr("Baterai {0}%", it) }
            val levels = listOf("Kiri" to state.left, "Kanan" to state.right, "Case" to state.case)
                .filter { it.second.percent != null }
            if (levels.isEmpty()) return tr("Baterai belum terbaca")
            return levels.joinToString(", ", prefix = tr("Baterai") + ". ") { (name, level) -> "${tr(name)} ${level.percent}%" }
        }

        fun greeting(text: String, state: PodsState): String =
            if (text.isBlank()) spoken(state) else text.trim() + ". " + spoken(state)
    }
}
