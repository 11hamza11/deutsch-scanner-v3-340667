package com.cortex.deutschscanner.util

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class TtsHelper(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingText: String? = null
    private var pendingRate: Float = 1.0f

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale.GERMANY)
            isReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            if (!isReady) {
                tts?.setLanguage(Locale.GERMAN)
                isReady = true
            }
            pendingText?.let {
                speak(it, pendingRate)
                pendingText = null
            }
        }
    }

    fun speak(text: String, rate: Float = 1.0f) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!isReady) {
            pendingText = clean
            pendingRate = rate
            return
        }
        tts?.setSpeechRate(rate)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "ds_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
