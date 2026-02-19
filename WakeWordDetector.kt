package com.sara.voiceassistant.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.sara.voiceassistant.utils.Constants

/**
 * Continuously listens for the wake word "Hey Sara" in the background.
 * Uses Android's built-in SpeechRecognizer for low-power wake word detection.
 * Automatically restarts listening after each recognition attempt.
 */
class WakeWordDetector(
    private val context: Context,
    private val wakeWord: String = Constants.DEFAULT_WAKE_WORD
) {

    companion object {
        private const val TAG = "WakeWordDetector"
    }

    private var recognizer: SpeechRecognizer? = null
    private var isActive = false
    private var onWakeWordDetected: (() -> Unit)? = null
    private var restartRunnable: Runnable? = null

    /**
     * Start wake word detection.
     * @param onDetected Callback invoked when wake word is heard
     */
    fun start(onDetected: () -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.e(TAG, "Speech recognition not available on this device")
            return
        }

        onWakeWordDetected = onDetected
        isActive = true
        startListening()
        Log.d(TAG, "Wake word detector started, listening for: $wakeWord")
    }

    /**
     * Stop wake word detection.
     */
    fun stop() {
        isActive = false
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
        Log.d(TAG, "Wake word detector stopped")
    }

    /**
     * Temporarily pause detection (e.g., while processing a command).
     */
    fun pause() {
        recognizer?.stopListening()
        Log.d(TAG, "Wake word detection paused")
    }

    /**
     * Resume detection after a pause.
     */
    fun resume() {
        if (isActive) {
            startListening()
            Log.d(TAG, "Wake word detection resumed")
        }
    }

    /**
     * Internal: Initialize and start the speech recognizer.
     */
    private fun startListening() {
        if (!isActive) return

        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(wakeWordListener)

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                // Allow long pauses for always-on listening
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }

            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error starting wake word listener: ${e.message}")
            scheduleRestart()
        }
    }

    /**
     * Schedule a restart with a short delay to avoid hammering the speech API.
     */
    private fun scheduleRestart(delayMs: Long = 1000L) {
        if (!isActive) return

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (isActive) startListening()
        }, delayMs)
    }

    /**
     * Recognition listener that checks for the wake word in results.
     */
    private val wakeWordListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            Log.v(TAG, "Ready for speech")
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            val errorMsg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio error"
                SpeechRecognizer.ERROR_CLIENT -> "Client error"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
                SpeechRecognizer.ERROR_NETWORK -> "Network error"
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                SpeechRecognizer.ERROR_NO_MATCH -> "No match"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
                SpeechRecognizer.ERROR_SERVER -> "Server error"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout"
                else -> "Unknown error ($error)"
            }
            Log.d(TAG, "Wake word listener error: $errorMsg")

            // Restart with appropriate delay
            val delay = when (error) {
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 2000L
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 5000L
                else -> 1000L
            }
            scheduleRestart(delay)
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            Log.d(TAG, "Wake word results: $matches")

            if (matches != null && isWakeWordDetected(matches)) {
                Log.i(TAG, "🎤 WAKE WORD DETECTED!")
                onWakeWordDetected?.invoke()
            } else {
                // No wake word, restart listening
                scheduleRestart(500L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            // Check partial results for faster wake word detection
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            if (matches != null && isWakeWordDetected(matches)) {
                Log.i(TAG, "🎤 WAKE WORD DETECTED (partial)!")
                recognizer?.stopListening()
                onWakeWordDetected?.invoke()
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    /**
     * Check if any of the recognized phrases contain the wake word.
     * Uses flexible matching to handle variations.
     */
    private fun isWakeWordDetected(matches: List<String>): Boolean {
        val normalizedWakeWord = wakeWord.lowercase().trim()
        return matches.any { phrase ->
            val normalized = phrase.lowercase().trim()
            normalized.contains(normalizedWakeWord) ||
            // Handle common misrecognitions
            normalized.contains("hey sara") ||
            normalized.contains("hey sarah") ||
            normalized.contains("a sara") ||
            normalized.contains("hey siri").also { if (it) Log.d(TAG, "Siri misrecognition caught") }
                .let { false } // Don't accept "hey siri"
        }
    }
}
