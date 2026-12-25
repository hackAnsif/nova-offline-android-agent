package com.androgent.nova.speech.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class OfflineTtsManager(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    var malayalamOfflineSupported: Boolean = false
        private set

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.language = Locale("en", "IN")
                val mlResult = tts?.isLanguageAvailable(Locale("ml", "IN")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                malayalamOfflineSupported = mlResult >= TextToSpeech.LANG_AVAILABLE
            }
        }
    }

    fun speak(text: String, languageTag: String = "en-IN") {
        if (!ready) return
        val locale = if (languageTag.startsWith("ml") && malayalamOfflineSupported) {
            Locale("ml", "IN")
        } else {
            Locale("en", "IN")
        }
        tts?.language = locale
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "androgent_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
