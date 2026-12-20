package com.rounik.voicecontrol.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class TtsFeedbackManager(
    context: Context,
    private val onSpeakingStateChanged: (Boolean) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var resumeRunnable: Runnable? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setSpeechRate(1.08f)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    cancelPendingResume()
                    onSpeakingStateChanged(true)
                }

                override fun onDone(utteranceId: String?) {
                    scheduleResume()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    scheduleResume()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    scheduleResume()
                }
            })
            ready = true
        }
    }

    fun speak(message: String, enabled: Boolean) {
        if (!enabled || !ready || message.isBlank()) return
        cancelPendingResume()
        onSpeakingStateChanged(true)
        val utteranceId = UUID.randomUUID().toString()
        val result = tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            scheduleResume()
        }
    }

    fun stopSpeaking() {
        cancelPendingResume()
        tts?.stop()
        onSpeakingStateChanged(false)
    }

    fun shutdown() {
        cancelPendingResume()
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }

    private fun cancelPendingResume() {
        resumeRunnable?.let { mainHandler.removeCallbacks(it) }
        resumeRunnable = null
    }

    private fun scheduleResume() {
        cancelPendingResume()
        val task = Runnable { onSpeakingStateChanged(false) }
        resumeRunnable = task
        // Brief acoustic tail delay so speaker reverb does not trigger Vosk
        mainHandler.postDelayed(task, 280L)
    }
}
