package com.sara.voiceassistant.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Manages voice command recognition after the wake word is detected.
 * Supports Hindi and English with noise handling.
 */
class SpeechRecognitionManager(private val context: Context) {

    companion object {
        private const val TAG = "SpeechRecognition"
    }

    private var recognizer: SpeechRecognizer? = null
    private var onRmsChanged: ((Float) -> Unit)? = null

    /**
     * Listen for a voice command and return the recognized text.
     * @param onRmsChanged Optional callback for microphone level (used for waveform animation)
     * @return Recognized text, or null if recognition failed
     */
    suspend fun listenForCommand(onRmsChanged: ((Float) -> Unit)? = null): String? =
        suspendCancellableCoroutine { continuation ->
            this.onRmsChanged = onRmsChanged

            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            try {
                recognizer?.destroy()
                recognizer = SpeechRecognizer.createSpeechRecognizer(context)

                val listener = object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        Log.d(TAG, "Ready for command")
                    }

                    override fun onBeginningOfSpeech() {
                        Log.d(TAG, "Speech started")
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        onRmsChanged?.invoke(rmsdB)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        Log.d(TAG, "Speech ended")
                    }

                    override fun onError(error: Int) {
                        val errorMsg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "No match found"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout"
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
                            else -> "Error code: $error"
                        }
                        Log.e(TAG, "Recognition error: $errorMsg")
                        if (continuation.isActive) continuation.resume(null)
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()
                        Log.d(TAG, "Command recognized: $text")
                        if (continuation.isActive) continuation.resume(text)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                }

                recognizer?.setRecognitionListener(listener)

                // Configure for command recognition - supports Hindi + English
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    // Multi-language support: English + Hindi
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN,hi-IN")
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
                }

                recognizer?.startListening(intent)

                continuation.invokeOnCancellation {
                    recognizer?.stopListening()
                    recognizer?.destroy()
                    recognizer = null
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error starting recognition: ${e.message}")
                if (continuation.isActive) continuation.resume(null)
            }
        }

    /**
     * Stop any ongoing recognition.
     */
    fun stopListening() {
        recognizer?.stopListening()
    }

    /**
     * Release recognition resources.
     */
    fun destroy() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
    }
}
