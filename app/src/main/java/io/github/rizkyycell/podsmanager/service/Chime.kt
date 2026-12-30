package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import io.github.rizkyycell.podsmanager.data.PopupSound
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object Chime {
    private const val RATE = 44_100
    private const val PHONE_TIME = 15_000L
    private val handler = Handler(Looper.getMainLooper())
    private var ringing: Ringtone? = null

    fun play(sound: PopupSound) {
        val notes = when (sound) {
            PopupSound.NONE -> return
            PopupSound.DROP -> listOf(Triple(620.0, 0.0, 14.0), Triple(980.0, 0.07, 14.0))
            PopupSound.CHIME -> listOf(Triple(1_046.5, 0.0, 6.0), Triple(1_568.0, 0.12, 5.0))
            PopupSound.SOFT -> listOf(Triple(392.0, 0.0, 5.0), Triple(523.3, 0.1, 5.0), Triple(659.3, 0.2, 5.0))
        }
        val samples = ShortArray(RATE) { frame ->
            val time = frame.toDouble() / RATE
            val value = notes.sumOf { (pitch, start, decay) ->
                val local = time - start
                if (local < 0) 0.0 else sin(2 * PI * pitch * local) * exp(-decay * local) * minOf(local / 0.004, 1.0)
            }
            (value / notes.size * 0.7 * Short.MAX_VALUE).toInt().toShort()
        }
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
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
            track.write(samples, 0, samples.size)
            track.play()
            handler.postDelayed({ track.release() }, 1_300)
        }
    }

    fun ringPhone(context: Context) {
        stopPhone()
        runCatching {
            val source = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val tone = RingtoneManager.getRingtone(context.applicationContext, source) ?: return
            tone.audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            tone.play()
            ringing = tone
            handler.postDelayed({ stopPhone() }, PHONE_TIME)
        }
    }

    private fun stopPhone() {
        ringing?.let { tone -> runCatching { tone.stop() } }
        ringing = null
    }
}
