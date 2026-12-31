package io.github.rizkyycell.podsmanager.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.Stillness
import io.github.rizkyycell.podsmanager.core.isNight
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Exposure
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import java.util.Calendar

class ListeningMonitor(private val context: Context, private val handler: Handler) : SensorEventListener {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val stillness = Stillness()
    private var connected = false
    private var sensing = false
    private var loudMinutes = 0

    private val tick = object : Runnable {
        override fun run() {
            check()
            handler.postDelayed(this, PERIOD)
        }
    }

    fun update(connected: Boolean) {
        if (connected != this.connected) {
            this.connected = connected
            handler.removeCallbacks(tick)
            loudMinutes = 0
            if (connected) handler.postDelayed(tick, PERIOD)
        }
        sense(connected && Prefs.settings.value.sleepPause)
    }

    fun close() {
        handler.removeCallbacks(tick)
        sense(false)
    }

    override fun onSensorChanged(event: SensorEvent) {
        stillness.sample(SystemClock.elapsedRealtime(), event.values[0], event.values[1], event.values[2])
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun sense(wanted: Boolean) {
        if (wanted == sensing) return
        sensing = wanted
        stillness.reset()
        if (!wanted) {
            sensors?.unregisterListener(this)
            return
        }
        sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun check() {
        if (!audio.isMusicActive || AmbientPlayer.playing.value != null) {
            loudMinutes = 0
            return
        }
        val settings = Prefs.settings.value
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val loud = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max >= LOUD_PERCENT
        Exposure.minute(loud)
        loudMinutes = if (loud) loudMinutes + 1 else 0
        if (settings.loudAlert && loudMinutes == settings.loudMinutes) warn()
        if (settings.sleepPause &&
            !context.getSystemService(PowerManager::class.java).isInteractive &&
            (!settings.sleepNight || isNight(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))) &&
            stillness.asleep(SystemClock.elapsedRealtime(), settings.sleepMinutes * 60_000L)
        ) {
            audio.pauseMedia()
            stillness.reset()
            PodsRepository.log("jeda karena tertidur")
        }
    }

    private fun warn() {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, tr("Peringatan suara keras"), NotificationManager.IMPORTANCE_DEFAULT),
        )
        manager.notify(
            NOTIFICATION,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_buds)
                .setContentTitle(tr("Volume tinggi sudah {0} menit", Prefs.settings.value.loudMinutes))
                .setContentText(tr("Kecilkan volume atau istirahatkan telinga"))
                .setAutoCancel(true)
                .build(),
        )
    }

    private companion object {
        const val PERIOD = 60_000L
        const val LOUD_PERCENT = 70
                const val CHANNEL = "loud"
        const val NOTIFICATION = 4
    }
}
