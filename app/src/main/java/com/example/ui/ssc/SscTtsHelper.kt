package com.example.ui.ssc

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Lightweight on-device TextToSpeech helper for hands-free Hindi/English
 * reading of SSC & Computer questions and answers.
 */
class SscTtsHelper(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = runCatching {
            TextToSpeech(context.applicationContext) { status ->
                ready = status == TextToSpeech.SUCCESS
            }
        }.getOrNull()
    }

    fun speak(text: String, lang: String) {
        val engine = tts ?: return
        if (!ready || text.isBlank()) return
        val locale = if (lang == "en") Locale("en", "IN") else Locale("hi", "IN")
        runCatching {
            val res = engine.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale.US
            }
            engine.speak(text.take(1200), TextToSpeech.QUEUE_FLUSH, null, "ssc_${System.currentTimeMillis()}")
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
    }
}
