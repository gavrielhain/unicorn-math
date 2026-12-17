package com.unicornmath.app.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** Optional Hebrew read-aloud. [available] stays false if the phone has no Hebrew voice. */
object Speech {
    private var tts: TextToSpeech? = null
    private val _available = MutableStateFlow(false)
    val available = _available.asStateFlow()

    fun init(context: Context) {
        if (tts != null) return
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status != TextToSpeech.SUCCESS) return@TextToSpeech
                val t = tts ?: return@TextToSpeech
                val he = Locale.forLanguageTag("he-IL")
                val r = runCatching { t.setLanguage(he) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) {
                    t.setSpeechRate(0.9f)
                    _available.value = true
                }
            }
        }
    }

    fun speak(text: String) {
        if (!_available.value) return
        runCatching { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q") }
    }

    fun stop() { runCatching { tts?.stop() } }
}
