package com.sara.voiceassistant.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Manages Text-to-Speech output for Sara.
 * Supports Hindi and English languages with configurable speech rate and pitch.
 */
class TextToSpeechManager(private val context: Context) {

    companion object {
        private const val TAG = "TTS_Manager"
    }

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var onSpeakingDone: (() -> Unit)? = null
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f
    private val pendingQueue = mutableListOf<String>()

    /**
     * Initialize TTS engine. Must be called before speaking.
     */
    fun initialize(onReady: () -> Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                setupTTS()
                // Process any queued speech
                pendingQueue.forEach { speak(it) }
                pendingQueue.clear()
                onReady()
                Log.d(TAG, "TTS initialized successfully")
            } else {
                Log.e(TAG, "TTS initialization failed with status: $status")
            }
        }
    }

    /**
     * Configure TTS engine with language and audio settings.
     */
    private fun setupTTS() {
        tts?.apply {
            // Try to set Indian English first, fallback to English
            val indiaLocale = Locale("en", "IN")
            val result = setLanguage(indiaLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                setLanguage(Locale.ENGLISH)
            }

            setSpeechRate(speechRate)
            setPitch(speechPitch)

            // Listen for utterance completion
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    onSpeakingDone?.invoke()
                }

                override fun onError(utteranceId: String?) {
                    Log.e(TAG, "TTS error for utterance: $utteranceId")
                    onSpeakingDone?.invoke()
                }
            })
        }
    }

    /**
     * Speak text aloud. Queues if TTS not yet initialized.
     * @param text Text to speak
     * @param onDone Optional callback when speaking finishes
     */
    fun speak(text: String, onDone: (() -> Unit)? = null) {
        if (!isInitialized) {
            pendingQueue.add(text)
            return
        }

        onSpeakingDone = onDone
        val utteranceId = UUID.randomUUID().toString()

        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        Log.d(TAG, "Speaking: $text")
    }

    /**
     * Speak text and suspend until done (for coroutine use).
     */
    suspend fun speakAndWait(text: String): Unit = suspendCancellableCoroutine { continuation ->
        speak(text) {
            if (continuation.isActive) continuation.resume(Unit)
        }
        continuation.invokeOnCancellation { stop() }
    }

    /**
     * Speak in Hindi language.
     */
    fun speakHindi(text: String, onDone: (() -> Unit)? = null) {
        if (!isInitialized) {
            pendingQueue.add(text)
            return
        }

        val hindiLocale = Locale("hi", "IN")
        val result = tts?.setLanguage(hindiLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Hindi not available, speak in English
            speak(text, onDone)
            return
        }

        onSpeakingDone = onDone
        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    /**
     * Stop any current speech.
     */
    fun stop() {
        tts?.stop()
        onSpeakingDone = null
    }

    /**
     * Check if TTS is currently speaking.
     */
    fun isSpeaking(): Boolean = tts?.isSpeaking == true

    /**
     * Update speech rate (0.1 to 3.0).
     */
    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.1f, 3.0f)
        tts?.setSpeechRate(speechRate)
    }

    /**
     * Update speech pitch (0.1 to 2.0).
     */
    fun setSpeechPitch(pitch: Float) {
        speechPitch = pitch.coerceIn(0.1f, 2.0f)
        tts?.setPitch(speechPitch)
    }

    /**
     * Release TTS resources.
     */
    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
    }
}
