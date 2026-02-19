package com.sara.voiceassistant.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.sara.voiceassistant.R
import com.sara.voiceassistant.commands.CommandAction
import com.sara.voiceassistant.commands.CommandProcessor
import com.sara.voiceassistant.speech.SpeechRecognitionManager
import com.sara.voiceassistant.speech.TextToSpeechManager
import com.sara.voiceassistant.speech.WakeWordDetector
import com.sara.voiceassistant.ui.MainActivity
import com.sara.voiceassistant.utils.Constants
import kotlinx.coroutines.*

/**
 * Foreground service that keeps Sara running in the background.
 * Manages wake word detection, command listening, processing, and TTS response.
 * Auto-restarts if killed and starts on device boot.
 */
class VoiceAssistantService : Service() {

    companion object {
        private const val TAG = "VoiceService"
        var isRunning = false
            private set
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private lateinit var wakeWordDetector: WakeWordDetector
    private lateinit var speechRecognizer: SpeechRecognitionManager
    private lateinit var ttsManager: TextToSpeechManager
    private lateinit var commandProcessor: CommandProcessor

    private var wakeLock: PowerManager.WakeLock? = null
    private var isEnabled = true
    private var currentState = Constants.STATE_IDLE

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "VoiceAssistantService created")

        // Initialize all components
        wakeWordDetector = WakeWordDetector(this)
        speechRecognizer = SpeechRecognitionManager(this)
        ttsManager = TextToSpeechManager(this)
        commandProcessor = CommandProcessor(this)

        // Acquire wake lock to keep listening even when screen is off
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Sara::VoiceAssistantWakeLock"
        )
        wakeLock?.acquire(10 * 60 * 1000L) // Acquire for 10 minutes max at a time

        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            Constants.ACTION_STOP_SERVICE -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            Constants.ACTION_TOGGLE_LISTENING -> {
                isEnabled = !isEnabled
                if (isEnabled) {
                    startWakeWordDetection()
                    ttsManager.speak("Sara is now active")
                } else {
                    wakeWordDetector.stop()
                    ttsManager.speak("Sara paused")
                }
                updateNotification()
            }
            else -> {
                // Normal start
                startForeground(Constants.NOTIFICATION_SERVICE_ID, buildNotification())
                initializeTtsAndStart()
            }
        }

        // START_STICKY ensures service restarts if killed by Android
        return START_STICKY
    }

    /**
     * Initialize TTS then start wake word detection.
     */
    private fun initializeTtsAndStart() {
        ttsManager.initialize {
            Log.d(TAG, "TTS ready, starting wake word detection")
            startWakeWordDetection()
            ttsManager.speak("Sara is ready")
        }
    }

    /**
     * Begin listening for the wake word.
     */
    private fun startWakeWordDetection() {
        if (!isEnabled) return

        currentState = Constants.STATE_LISTENING_WAKE
        broadcastState()

        wakeWordDetector.start {
            // Wake word detected! Listen for command.
            serviceScope.launch {
                handleWakeWordDetected()
            }
        }
    }

    /**
     * Called when "Hey Sara" is detected. Prompt user and listen for command.
     */
    private suspend fun handleWakeWordDetected() {
        Log.d(TAG, "Wake word detected!")
        wakeWordDetector.pause()

        currentState = Constants.STATE_LISTENING_COMMAND
        broadcastState()

        // Play a chime and prompt
        ttsManager.speakAndWait("Yes?")

        // Listen for the actual command
        currentState = Constants.STATE_LISTENING_COMMAND
        broadcastState()

        val command = speechRecognizer.listenForCommand { rmsDb ->
            // Broadcast RMS level for waveform animation in UI
            broadcastRms(rmsDb)
        }

        if (command.isNullOrBlank()) {
            ttsManager.speakAndWait("I didn't catch that. Please try again.")
        } else {
            broadcastCommand(command)
            processCommand(command)
        }

        // Resume wake word detection
        currentState = Constants.STATE_IDLE
        broadcastState()
        wakeWordDetector.resume()
    }

    /**
     * Process a recognized command and speak the response.
     */
    private suspend fun processCommand(command: String) {
        currentState = Constants.STATE_PROCESSING
        broadcastState()

        Log.d(TAG, "Processing: $command")
        val result = commandProcessor.process(command)

        currentState = Constants.STATE_SPEAKING
        broadcastState()

        // Speak the response
        ttsManager.speakAndWait(result.response)

        // Broadcast result to UI
        broadcastResult(command, result.response, result.success)

        Log.d(TAG, "Command result: ${result.response}")
    }

    /**
     * Build the persistent foreground service notification.
     */
    private fun buildNotification(): Notification {
        val mainActivityIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, mainActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, VoiceAssistantService::class.java).apply {
            action = Constants.ACTION_STOP_SERVICE
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, VoiceAssistantService::class.java).apply {
            action = Constants.ACTION_TOGGLE_LISTENING
        }
        val togglePendingIntent = PendingIntent.getService(
            this, 2, toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (isEnabled) "Listening for \"Hey Sara\"" else "Paused - tap to enable"

        return NotificationCompat.Builder(this, Constants.CHANNEL_SERVICE)
            .setContentTitle("Sara Voice Assistant")
            .setContentText(statusText)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(pendingIntent)
            .addAction(
                if (isEnabled) R.drawable.ic_pause else R.drawable.ic_mic,
                if (isEnabled) "Pause" else "Resume",
                togglePendingIntent
            )
            .addAction(R.drawable.ic_stop, "Stop", stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    /**
     * Update the notification to reflect current state.
     */
    private fun updateNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(Constants.NOTIFICATION_SERVICE_ID, buildNotification())
    }

    // ─── Broadcast helpers ───────────────────────────────────────────────────

    private fun broadcastState() {
        sendBroadcast(Intent(Constants.ACTION_VOICE_STATE_CHANGED).apply {
            putExtra(Constants.EXTRA_IS_LISTENING, currentState == Constants.STATE_LISTENING_COMMAND)
            putExtra("state", currentState)
        })
    }

    private fun broadcastCommand(command: String) {
        sendBroadcast(Intent(Constants.ACTION_COMMAND_PROCESSED).apply {
            putExtra(Constants.EXTRA_COMMAND, command)
        })
    }

    private fun broadcastResult(command: String, response: String, success: Boolean) {
        sendBroadcast(Intent(Constants.ACTION_COMMAND_PROCESSED).apply {
            putExtra(Constants.EXTRA_COMMAND, command)
            putExtra(Constants.EXTRA_RESPONSE, response)
            putExtra("success", success)
        })
    }

    private fun broadcastRms(rms: Float) {
        sendBroadcast(Intent("com.sara.RMS_CHANGED").apply {
            putExtra("rms", rms)
        })
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Schedule restart when app is swiped away
        val restartIntent = Intent(applicationContext, VoiceAssistantService::class.java)
        val pendingIntent = PendingIntent.getService(
            applicationContext, 1, restartIntent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = getSystemService(ALARM_SERVICE) as android.app.AlarmManager
        alarmManager.set(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1000, pendingIntent)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        Log.d(TAG, "VoiceAssistantService destroyed")
        isRunning = false
        serviceScope.cancel()
        wakeWordDetector.stop()
        speechRecognizer.destroy()
        ttsManager.shutdown()
        wakeLock?.release()
        super.onDestroy()
    }
}
