package com.example.ui.safar

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private val DEVANAGARI_REGEX = Regex("[\\u0900-\\u097F]")

@Stable
class SafarSpeechController internal constructor(
    private val context: android.content.Context,
) {
    var activeId by mutableStateOf<String?>(null)
        private set
    var isSpeaking by mutableStateOf(false)
        private set
    var isReady by mutableStateOf(false)
        private set

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var pendingSpeak: Pair<String, String>? = null
    private var disposed = false

    private fun ensureEngine() {
        if (disposed || tts != null) return
        val appCtx = context.applicationContext
        var engine: TextToSpeech? = null
        engine = TextToSpeech(appCtx) { status ->
            if (disposed) {
                engine?.stop()
                engine?.shutdown()
                return@TextToSpeech
            }
            if (status == TextToSpeech.SUCCESS) {
                mainHandler.post {
                    if (disposed) return@post
                    isReady = true
                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post { isSpeaking = true }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                if (activeId == utteranceId) {
                                    activeId = null
                                    isSpeaking = false
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                if (activeId == utteranceId) {
                                    activeId = null
                                    isSpeaking = false
                                }
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post {
                                if (activeId == utteranceId) {
                                    activeId = null
                                    isSpeaking = false
                                }
                            }
                        }
                    })
                    pendingSpeak?.let { (id, text) ->
                        pendingSpeak = null
                        performSpeak(id, text)
                    }
                }
            }
        }
        tts = engine
    }

    fun speak(id: String, text: String) {
        val clean = text
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isEmpty()) return

        if (isSpeaking && activeId == id) {
            stop()
            return
        }

        ensureEngine()
        if (!isReady || tts == null) {
            pendingSpeak = id to clean
            activeId = id
            isSpeaking = true
            return
        }
        performSpeak(id, clean)
    }

    private fun performSpeak(id: String, clean: String) {
        val engine = tts ?: return
        val targetLocale = if (DEVANAGARI_REGEX.containsMatchIn(clean)) {
            Locale("hi", "IN")
        } else {
            Locale("en", "IN")
        }
        val langRes = engine.setLanguage(targetLocale)
        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale("en", "IN"))
        }
        engine.setSpeechRate(0.95f)
        activeId = id
        isSpeaking = true
        val params = Bundle()
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, params, id)
    }

    fun stop() {
        pendingSpeak = null
        activeId = null
        isSpeaking = false
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    internal fun shutdown() {
        disposed = true
        stop()
        try {
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        tts = null
        isReady = false
    }
}

@Composable
fun rememberSafarSpeechController(): SafarSpeechController {
    val context = LocalContext.current
    val controller = remember(context) { SafarSpeechController(context) }
    DisposableEffect(controller) {
        onDispose {
            controller.shutdown()
        }
    }
    return controller
}
