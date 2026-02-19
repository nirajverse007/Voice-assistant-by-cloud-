package com.sara.voiceassistant.commands

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Represents the result of processing a voice command.
 */
@Parcelize
data class CommandResult(
    val success: Boolean,
    val response: String,           // Text to speak aloud
    val action: CommandAction = CommandAction.NONE,
    val data: String = ""           // Extra data (contact, app name, etc.)
) : Parcelable

/**
 * Types of actions that can result from a command.
 */
enum class CommandAction {
    NONE,
    SPEAK_ONLY,
    OPEN_APP,
    MAKE_CALL,
    SEND_SMS,
    SEND_WHATSAPP,
    OPEN_URL,
    SET_ALARM,
    SET_TIMER,
    CONFIRM_CALL,
    CONFIRM_SMS,
    CONFIRM_WHATSAPP,
    SHOW_SETTINGS
}

/**
 * Represents a single entry in the command history.
 */
data class CommandHistoryEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val userInput: String,
    val assistantResponse: String,
    val wasSuccessful: Boolean
)
