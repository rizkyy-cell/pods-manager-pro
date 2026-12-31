package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.PodsRepository

class Announcer(private val context: Context) {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var waiting: String? = null

    fun say(text: String) {
        if (ready) {
            speak(text)
            return
        }
        waiting = text
        if (engine != null) return
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) prepare() else fail()
        }
    }

    fun close() {
        engine?.shutdown()
        engine = null
        ready = false
        waiting = null
    }

    private fun prepare() {
        val active = engine ?: return
        val language = active.setLanguage(Languages.locale)
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            PodsRepository.log("suara ${Languages.code} belum ada, memakai suara bawaan")
        }
        active.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        ready = true
        waiting?.let { speak(it) }
        waiting = null
    }

    private fun fail() {
        PodsRepository.log("mesin suara tidak tersedia")
        close()
    }

    private fun speak(text: String) {
        engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "battery")
    }
}
