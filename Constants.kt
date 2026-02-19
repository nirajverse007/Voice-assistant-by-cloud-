package com.sara.voiceassistant.utils

object Constants {
    // Notification channels
    const val CHANNEL_SERVICE = "sara_service_channel"
    const val CHANNEL_ALERTS = "sara_alerts_channel"

    // Notification IDs
    const val NOTIFICATION_SERVICE_ID = 1001
    const val NOTIFICATION_ALERT_ID = 1002

    // Service actions
    const val ACTION_START_SERVICE = "com.sara.START_SERVICE"
    const val ACTION_STOP_SERVICE = "com.sara.STOP_SERVICE"
    const val ACTION_TOGGLE_LISTENING = "com.sara.TOGGLE_LISTENING"

    // Broadcast actions
    const val ACTION_VOICE_STATE_CHANGED = "com.sara.VOICE_STATE_CHANGED"
    const val ACTION_COMMAND_PROCESSED = "com.sara.COMMAND_PROCESSED"
    const val ACTION_SMS_RECEIVED = "com.sara.SMS_RECEIVED"

    // SharedPreferences keys
    const val PREFS_NAME = "sara_prefs"
    const val PREF_IS_ENABLED = "is_enabled"
    const val PREF_WAKE_WORD = "wake_word"
    const val PREF_SPEECH_RATE = "speech_rate"
    const val PREF_SPEECH_PITCH = "speech_pitch"
    const val PREF_LANGUAGE = "language"
    const val PREF_CONFIRM_CALLS = "confirm_calls"
    const val PREF_CONFIRM_MESSAGES = "confirm_messages"
    const val PREF_WEATHER_CITY = "weather_city"
    const val PREF_BOOT_START = "boot_start"

    // Intent extras
    const val EXTRA_IS_LISTENING = "is_listening"
    const val EXTRA_COMMAND = "command"
    const val EXTRA_RESPONSE = "response"

    // Wake word default
    const val DEFAULT_WAKE_WORD = "hey sara"

    // Timeouts
    const val SPEECH_TIMEOUT_MS = 10000L
    const val COMMAND_TIMEOUT_MS = 30000L

    // Voice states
    const val STATE_IDLE = "idle"
    const val STATE_LISTENING_WAKE = "listening_wake"
    const val STATE_LISTENING_COMMAND = "listening_command"
    const val STATE_PROCESSING = "processing"
    const val STATE_SPEAKING = "speaking"
}
