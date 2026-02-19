package com.sara.voiceassistant.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.sara.voiceassistant.commands.CommandHistoryEntry
import com.sara.voiceassistant.utils.Constants

/**
 * ViewModel for MainActivity. Holds UI state and command history.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)

    // Is Sara currently listening for commands?
    private val _isListening = MutableLiveData(false)
    val isListening: LiveData<Boolean> = _isListening

    // Is Sara enabled overall?
    private val _isEnabled = MutableLiveData(prefs.getBoolean(Constants.PREF_IS_ENABLED, true))
    val isEnabled: LiveData<Boolean> = _isEnabled

    // Current voice state (idle, listening_wake, listening_command, processing, speaking)
    private val _currentState = MutableLiveData(Constants.STATE_IDLE)
    val currentState: LiveData<String> = _currentState

    // Status text displayed in the UI
    private val _statusText = MutableLiveData("Say \"Hey Sara\" to start")
    val statusText: LiveData<String> = _statusText

    // Command history (most recent first)
    private val _commandHistory = MutableLiveData<List<CommandHistoryEntry>>(emptyList())
    val commandHistory: LiveData<List<CommandHistoryEntry>> = _commandHistory

    // Microphone level for waveform
    private val _rmsLevel = MutableLiveData(0f)
    val rmsLevel: LiveData<Float> = _rmsLevel

    /**
     * Update the voice state from a service broadcast.
     */
    fun updateState(state: String) {
        _currentState.value = state
        _statusText.value = when (state) {
            Constants.STATE_IDLE -> "Say \"Hey Sara\" to start"
            Constants.STATE_LISTENING_WAKE -> "Listening for \"Hey Sara\"..."
            Constants.STATE_LISTENING_COMMAND -> "Listening..."
            Constants.STATE_PROCESSING -> "Processing..."
            Constants.STATE_SPEAKING -> "Speaking..."
            else -> "Ready"
        }
        _isListening.value = state == Constants.STATE_LISTENING_COMMAND
    }

    /**
     * Add a new entry to the command history.
     */
    fun addHistoryEntry(command: String, response: String, success: Boolean) {
        val entry = CommandHistoryEntry(
            userInput = command,
            assistantResponse = response,
            wasSuccessful = success
        )
        val current = _commandHistory.value?.toMutableList() ?: mutableListOf()
        current.add(0, entry)  // Newest first
        // Keep last 50 entries
        if (current.size > 50) current.removeAt(current.size - 1)
        _commandHistory.value = current
    }

    /**
     * Update microphone RMS level.
     */
    fun updateRms(rms: Float) {
        _rmsLevel.value = rms
    }

    /**
     * Toggle Sara enabled/disabled.
     */
    fun toggleEnabled() {
        val newValue = !(_isEnabled.value ?: true)
        _isEnabled.value = newValue
        prefs.edit().putBoolean(Constants.PREF_IS_ENABLED, newValue).apply()
    }

    /**
     * Clear command history.
     */
    fun clearHistory() {
        _commandHistory.value = emptyList()
    }
}
