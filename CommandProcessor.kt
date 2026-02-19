package com.sara.voiceassistant.commands

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.util.Log
import com.sara.voiceassistant.system.SystemController
import com.sara.voiceassistant.system.WeatherService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToLong
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper

/**
 * Core NLP command processor.
 * Parses natural language commands and routes them to the appropriate handler.
 * No external AI API required - uses rule-based NLP with regex patterns.
 */
class CommandProcessor(private val context: Context) {

    companion object {
        private const val TAG = "CommandProcessor"
    }

    private val appLauncher = AppLauncher(context)
    private val contactsManager = ContactsManager(context)
    private val systemController = SystemController(context)
    private val weatherService = WeatherService()

    // Pending confirmation state (for calls, messages)
    private var pendingAction: (() -> CommandResult)? = null
    private var pendingContactName: String = ""
    private var pendingPhoneNumber: String = ""
    private var pendingMessage: String = ""

    /**
     * Main entry point: process a voice command string.
     */
    suspend fun process(command: String): CommandResult = withContext(Dispatchers.Default) {
        val normalized = command.lowercase().trim()
        Log.d(TAG, "Processing command: $normalized")

        // Check if this is a confirmation response
        if (pendingAction != null) {
            return@withContext handleConfirmation(normalized)
        }

        return@withContext when {
            // App launching
            matchesPattern(normalized, OPEN_APP_PATTERNS) -> handleOpenApp(normalized)

            // Phone calls
            matchesPattern(normalized, CALL_PATTERNS) -> handleCall(normalized)

            // SMS
            matchesPattern(normalized, SMS_PATTERNS) -> handleSms(normalized)

            // WhatsApp messages
            matchesPattern(normalized, WHATSAPP_PATTERNS) -> handleWhatsApp(normalized)

            // Web search
            matchesPattern(normalized, SEARCH_PATTERNS) -> handleSearch(normalized)

            // YouTube
            matchesPattern(normalized, YOUTUBE_PATTERNS) -> handleYoutube(normalized)

            // Website
            matchesPattern(normalized, WEBSITE_PATTERNS) -> handleOpenWebsite(normalized)

            // Time
            matchesPattern(normalized, TIME_PATTERNS) -> handleTime()

            // Date
            matchesPattern(normalized, DATE_PATTERNS) -> handleDate()

            // Alarm
            matchesPattern(normalized, ALARM_PATTERNS) -> handleSetAlarm(normalized)

            // Timer
            matchesPattern(normalized, TIMER_PATTERNS) -> handleSetTimer(normalized)

            // Math calculation
            matchesPattern(normalized, MATH_PATTERNS) -> handleCalculation(normalized)

            // Battery
            matchesPattern(normalized, BATTERY_PATTERNS) -> handleBattery()

            // Weather
            matchesPattern(normalized, WEATHER_PATTERNS) -> handleWeather(normalized)

            // WiFi
            matchesPattern(normalized, WIFI_ON_PATTERNS) -> handleWifi(true)
            matchesPattern(normalized, WIFI_OFF_PATTERNS) -> handleWifi(false)

            // Bluetooth
            matchesPattern(normalized, BT_ON_PATTERNS) -> handleBluetooth(true)
            matchesPattern(normalized, BT_OFF_PATTERNS) -> handleBluetooth(false)

            // Flashlight/Torch
            matchesPattern(normalized, TORCH_ON_PATTERNS) -> handleTorch(true)
            matchesPattern(normalized, TORCH_OFF_PATTERNS) -> handleTorch(false)

            // Volume
            matchesPattern(normalized, VOLUME_UP_PATTERNS) -> handleVolumeUp()
            matchesPattern(normalized, VOLUME_DOWN_PATTERNS) -> handleVolumeDown()
            matchesPattern(normalized, MUTE_PATTERNS) -> handleMute(true)
            matchesPattern(normalized, UNMUTE_PATTERNS) -> handleMute(false)

            // Brightness
            matchesPattern(normalized, BRIGHTNESS_UP_PATTERNS) -> handleBrightness("up")
            matchesPattern(normalized, BRIGHTNESS_DOWN_PATTERNS) -> handleBrightness("down")

            // Do Not Disturb
            matchesPattern(normalized, DND_ON_PATTERNS) -> handleDnd(true)
            matchesPattern(normalized, DND_OFF_PATTERNS) -> handleDnd(false)

            // Settings
            matchesPattern(normalized, SETTINGS_PATTERNS) -> handleOpenSettings()

            // Airplane mode
            matchesPattern(normalized, AIRPLANE_PATTERNS) -> handleAirplaneMode()

            // Unknown command
            else -> CommandResult(
                success = false,
                response = getHelpfulFallback(normalized),
                action = CommandAction.SPEAK_ONLY
            )
        }
    }

    // ─── Pattern matching ────────────────────────────────────────────────────

    private fun matchesPattern(text: String, patterns: List<Regex>): Boolean =
        patterns.any { it.containsMatchIn(text) }

    private fun extract(text: String, pattern: Regex, group: Int = 1): String? =
        pattern.find(text)?.groupValues?.getOrNull(group)?.trim()

    // ─── Command Handlers ────────────────────────────────────────────────────

    private fun handleOpenApp(command: String): CommandResult {
        val appName = extractAppName(command) ?: return CommandResult(
            success = false,
            response = "Which app would you like me to open?",
            action = CommandAction.SPEAK_ONLY
        )
        return appLauncher.launchApp(appName)
    }

    private fun handleCall(command: String): CommandResult {
        val target = extractCallTarget(command) ?: return CommandResult(
            success = false,
            response = "Who would you like me to call?",
            action = CommandAction.SPEAK_ONLY
        )

        // Direct number?
        if (contactsManager.isPhoneNumber(target)) {
            pendingPhoneNumber = target
            pendingAction = {
                makeCall(pendingPhoneNumber)
                CommandResult(success = true, response = "Calling $pendingPhoneNumber", action = CommandAction.MAKE_CALL, data = pendingPhoneNumber)
            }
            return CommandResult(
                success = true,
                response = "Should I call $target?",
                action = CommandAction.CONFIRM_CALL,
                data = target
            )
        }

        // Search contacts
        val contacts = contactsManager.findContactsByName(target)
        return when {
            contacts.isEmpty() -> CommandResult(
                success = false,
                response = "I couldn't find $target in your contacts.",
                action = CommandAction.SPEAK_ONLY
            )
            contacts.size == 1 -> {
                val contact = contacts.first()
                val number = contact.phoneNumbers.firstOrNull()?.number ?: return CommandResult(
                    success = false, response = "No phone number found for ${contact.name}", action = CommandAction.SPEAK_ONLY
                )
                pendingPhoneNumber = number
                pendingContactName = contact.name
                pendingAction = {
                    makeCall(pendingPhoneNumber)
                    CommandResult(success = true, response = "Calling ${pendingContactName}", action = CommandAction.MAKE_CALL, data = pendingPhoneNumber)
                }
                CommandResult(
                    success = true,
                    response = "Should I call ${contact.name}?",
                    action = CommandAction.CONFIRM_CALL,
                    data = number
                )
            }
            else -> {
                // Multiple contacts - use first one for now
                val contact = contacts.first()
                val number = contact.phoneNumbers.firstOrNull()?.number ?: ""
                pendingPhoneNumber = number
                pendingContactName = contact.name
                pendingAction = {
                    makeCall(pendingPhoneNumber)
                    CommandResult(success = true, response = "Calling ${pendingContactName}", action = CommandAction.MAKE_CALL, data = pendingPhoneNumber)
                }
                CommandResult(
                    success = true,
                    response = "I found multiple contacts. Should I call ${contact.name}?",
                    action = CommandAction.CONFIRM_CALL,
                    data = number
                )
            }
        }
    }

    private fun makeCall(phoneNumber: String) {
        val intent = Intent(Intent.ACTION_CALL).apply {
            data = Uri.parse("tel:$phoneNumber")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun handleSms(command: String): CommandResult {
        val (contactPart, messagePart) = extractSmsComponents(command)
            ?: return CommandResult(false, "I need a contact name and message to send SMS", CommandAction.SPEAK_ONLY)

        val contacts = contactsManager.findContactsByName(contactPart)
        if (contacts.isEmpty()) {
            return CommandResult(false, "I couldn't find $contactPart in your contacts", CommandAction.SPEAK_ONLY)
        }

        val contact = contacts.first()
        val number = contact.phoneNumbers.firstOrNull()?.number
            ?: return CommandResult(false, "No number found for ${contact.name}", CommandAction.SPEAK_ONLY)

        pendingContactName = contact.name
        pendingPhoneNumber = number
        pendingMessage = messagePart

        pendingAction = {
            sendSms(pendingPhoneNumber, pendingMessage)
            CommandResult(success = true, response = "SMS sent to ${pendingContactName}", action = CommandAction.SEND_SMS)
        }

        return CommandResult(
            success = true,
            response = "Should I send SMS to ${contact.name} saying: $messagePart?",
            action = CommandAction.CONFIRM_SMS,
            data = "$number|$messagePart"
        )
    }

    private fun sendSms(number: String, message: String) {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$number")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "SMS send error: ${e.message}")
        }
    }

    private fun handleWhatsApp(command: String): CommandResult {
        val (contactPart, messagePart) = extractSmsComponents(command)
            ?: return CommandResult(false, "I need a contact name and message for WhatsApp", CommandAction.SPEAK_ONLY)

        val contacts = contactsManager.findContactsByName(contactPart)
        if (contacts.isEmpty()) {
            return CommandResult(false, "I couldn't find $contactPart in your contacts", CommandAction.SPEAK_ONLY)
        }

        val contact = contacts.first()
        val number = contact.phoneNumbers.firstOrNull()?.number
            ?: return CommandResult(false, "No number found for ${contact.name}", CommandAction.SPEAK_ONLY)

        pendingContactName = contact.name
        pendingPhoneNumber = number.replace("[^\\d+]".toRegex(), "")
        pendingMessage = messagePart

        pendingAction = {
            sendWhatsApp(pendingPhoneNumber, pendingMessage)
            CommandResult(success = true, response = "WhatsApp message sent to ${pendingContactName}", action = CommandAction.SEND_WHATSAPP)
        }

        return CommandResult(
            success = true,
            response = "Should I send WhatsApp to ${contact.name} saying: $messagePart?",
            action = CommandAction.CONFIRM_WHATSAPP,
            data = "$number|$messagePart"
        )
    }

    private fun sendWhatsApp(number: String, message: String) {
        try {
            val encodedMessage = java.net.URLEncoder.encode(message, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://wa.me/$number?text=$encodedMessage")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "WhatsApp send error: ${e.message}")
        }
    }

    private fun handleSearch(command: String): CommandResult {
        val query = extractSearchQuery(command) ?: return CommandResult(
            false, "What would you like me to search for?", CommandAction.SPEAK_ONLY
        )
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return CommandResult(true, "Searching for $query on Google", CommandAction.OPEN_URL)
    }

    private fun handleYoutube(command: String): CommandResult {
        val query = extractYoutubeQuery(command) ?: return CommandResult(
            false, "What would you like me to play on YouTube?", CommandAction.SPEAK_ONLY
        )
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return CommandResult(true, "Searching YouTube for $query", CommandAction.OPEN_URL)
    }

    private fun handleOpenWebsite(command: String): CommandResult {
        val url = extractWebsite(command) ?: return CommandResult(
            false, "Please tell me which website to open", CommandAction.SPEAK_ONLY
        )
        val fullUrl = if (url.startsWith("http")) url else "https://$url"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return CommandResult(true, "Opening $url", CommandAction.OPEN_URL)
    }

    private fun handleTime(): CommandResult {
        val format = SimpleDateFormat("h:mm a", Locale.getDefault())
        val time = format.format(Date())
        return CommandResult(true, "The current time is $time", CommandAction.SPEAK_ONLY)
    }

    private fun handleDate(): CommandResult {
        val format = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        val date = format.format(Date())
        return CommandResult(true, "Today is $date", CommandAction.SPEAK_ONLY)
    }

    private fun handleSetAlarm(command: String): CommandResult {
        val timeInfo = extractAlarmTime(command) ?: return CommandResult(
            false, "Please specify a time for the alarm, like 'set alarm for 7 AM'", CommandAction.SPEAK_ONLY
        )

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, timeInfo.first)
            putExtra(AlarmClock.EXTRA_MINUTES, timeInfo.second)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Sara Alarm")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            CommandResult(true, "Alarm set for ${formatTime(timeInfo.first, timeInfo.second)}", CommandAction.SET_ALARM)
        } catch (e: Exception) {
            CommandResult(false, "Couldn't set the alarm. Please set it manually.", CommandAction.SPEAK_ONLY)
        }
    }

    private fun handleSetTimer(command: String): CommandResult {
        val minutes = extractTimerMinutes(command) ?: return CommandResult(
            false, "Please specify the timer duration, like 'set timer for 5 minutes'", CommandAction.SPEAK_ONLY
        )

        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Sara Timer")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            CommandResult(true, "Timer set for $minutes minutes", CommandAction.SET_TIMER)
        } catch (e: Exception) {
            CommandResult(false, "Couldn't set the timer. Please try again.", CommandAction.SPEAK_ONLY)
        }
    }

    private fun handleCalculation(command: String): CommandResult {
        val expression = extractMathExpression(command) ?: return CommandResult(
            false, "I couldn't understand that math problem", CommandAction.SPEAK_ONLY
        )

        return try {
            val result = evaluateExpression(expression)
            CommandResult(true, "The answer is $result", CommandAction.SPEAK_ONLY)
        } catch (e: Exception) {
            CommandResult(false, "I couldn't calculate that. Please try a simpler expression.", CommandAction.SPEAK_ONLY)
        }
    }

    private fun handleBattery(): CommandResult {
        val percent = systemController.getBatteryPercent()
        val charging = systemController.isCharging()
        val status = if (charging) "charging" else "not charging"
        return CommandResult(true, "Battery is at $percent percent and is $status", CommandAction.SPEAK_ONLY)
    }

    private suspend fun handleWeather(command: String): CommandResult {
        val prefs = context.getSharedPreferences("sara_prefs", Context.MODE_PRIVATE)
        val city = extractCity(command) ?: prefs.getString("weather_city", "Delhi") ?: "Delhi"
        val weather = weatherService.getWeather(city)
        return CommandResult(true, weather, CommandAction.SPEAK_ONLY)
    }

    private fun handleWifi(enable: Boolean): CommandResult {
        val response = systemController.setWifiEnabled(enable)
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleBluetooth(enable: Boolean): CommandResult {
        val response = systemController.setBluetoothEnabled(enable)
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleTorch(enable: Boolean): CommandResult {
        val response = systemController.setTorchEnabled(enable)
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleVolumeUp(): CommandResult {
        val response = systemController.adjustVolume(1)
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleVolumeDown(): CommandResult {
        val response = systemController.adjustVolume(-1)
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleMute(mute: Boolean): CommandResult {
        val response = systemController.setMute(mute)
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleBrightness(direction: String): CommandResult {
        val response = if (direction == "up") systemController.increaseBrightness()
                       else systemController.decreaseBrightness()
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleDnd(enable: Boolean): CommandResult {
        val response = systemController.setDoNotDisturb(enable)
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleOpenSettings(): CommandResult {
        val intent = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return CommandResult(true, "Opening device settings", CommandAction.SPEAK_ONLY)
    }

    private fun handleAirplaneMode(): CommandResult {
        val response = systemController.toggleAirplaneMode()
        return CommandResult(true, response, CommandAction.SPEAK_ONLY)
    }

    private fun handleConfirmation(response: String): CommandResult {
        val isYes = response.contains(Regex("yes|yeah|yep|sure|ok|okay|confirm|do it|go ahead|haan|ha"))
        val isNo = response.contains(Regex("no|nope|cancel|stop|don't|do not|nahi|na|nah"))

        return when {
            isYes -> {
                val action = pendingAction
                clearPendingAction()
                action?.invoke() ?: CommandResult(false, "Action was lost. Please try again.", CommandAction.SPEAK_ONLY)
            }
            isNo -> {
                clearPendingAction()
                CommandResult(true, "Okay, cancelled.", CommandAction.SPEAK_ONLY)
            }
            else -> {
                CommandResult(true, "Please say yes or no to confirm the action.", CommandAction.SPEAK_ONLY)
            }
        }
    }

    private fun clearPendingAction() {
        pendingAction = null
        pendingContactName = ""
        pendingPhoneNumber = ""
        pendingMessage = ""
    }

    // ─── Extraction helpers ──────────────────────────────────────────────────

    private fun extractAppName(command: String): String? {
        val patterns = listOf(
            Regex("open\\s+(.+)"),
            Regex("launch\\s+(.+)"),
            Regex("start\\s+(.+)"),
            Regex("run\\s+(.+)"),
            Regex("can you open\\s+(.+)"),
            Regex("please open\\s+(.+)")
        )
        return patterns.mapNotNull { extract(command, it) }
            .firstOrNull()
            ?.replace(Regex("for me$|please$|now$"), "")
            ?.trim()
    }

    private fun extractCallTarget(command: String): String? {
        val patterns = listOf(
            Regex("call\\s+(.+)"),
            Regex("dial\\s+(.+)"),
            Regex("phone\\s+(.+)"),
            Regex("ring\\s+(.+)")
        )
        return patterns.mapNotNull { extract(command, it) }.firstOrNull()?.trim()
    }

    private fun extractSmsComponents(command: String): Pair<String, String>? {
        val pattern = Regex("(?:send|message)\\s+(?:whatsapp\\s+(?:message\\s+)?|sms\\s+|message\\s+)?(?:to\\s+)?([\\w\\s]+?)\\s+(?:saying|message|text|that|:)\\s+(.+)")
        val match = pattern.find(command) ?: return null
        val contact = match.groupValues.getOrNull(1)?.trim() ?: return null
        val message = match.groupValues.getOrNull(2)?.trim() ?: return null
        return Pair(contact, message)
    }

    private fun extractSearchQuery(command: String): String? {
        val patterns = listOf(
            Regex("search\\s+(?:for\\s+)?(.+?)(?:\\s+on google)?$"),
            Regex("google\\s+(.+)"),
            Regex("look up\\s+(.+)")
        )
        return patterns.mapNotNull { extract(command, it) }.firstOrNull()?.trim()
    }

    private fun extractYoutubeQuery(command: String): String? {
        val patterns = listOf(
            Regex("play\\s+(.+?)(?:\\s+on youtube)?$"),
            Regex("search\\s+(.+?)\\s+on youtube"),
            Regex("youtube\\s+(.+)")
        )
        return patterns.mapNotNull { extract(command, it) }.firstOrNull()?.trim()
    }

    private fun extractWebsite(command: String): String? {
        val patterns = listOf(
            Regex("open\\s+((?:www\\.)?[\\w\\-]+\\.(?:com|in|org|net|co|io)[\\w/\\-]*)"),
            Regex("go to\\s+(.+)"),
            Regex("navigate to\\s+(.+)")
        )
        return patterns.mapNotNull { extract(command, it) }.firstOrNull()?.trim()
    }

    private fun extractAlarmTime(command: String): Pair<Int, Int>? {
        // Match "7:30 AM", "7 AM", "seven thirty"
        val pattern = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?")
        val match = pattern.find(command) ?: return null

        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val amPm = match.groupValues[3].lowercase()

        if (amPm == "pm" && hour != 12) hour += 12
        if (amPm == "am" && hour == 12) hour = 0

        return Pair(hour, minute)
    }

    private fun extractTimerMinutes(command: String): Int? {
        val hourPattern = Regex("(\\d+)\\s*hour")
        val minutePattern = Regex("(\\d+)\\s*minute")
        val secondPattern = Regex("(\\d+)\\s*second")

        var totalMinutes = 0
        hourPattern.find(command)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { totalMinutes += it * 60 }
        minutePattern.find(command)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { totalMinutes += it }
        secondPattern.find(command)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { totalMinutes += it / 60 }

        return if (totalMinutes > 0) totalMinutes else null
    }

    private fun extractMathExpression(command: String): String? {
        val pattern = Regex("(?:what is|calculate|compute|solve)\\s+(.+?)(?:\\s*\\?)?$")
        return extract(command, pattern)
            ?.replace("plus", "+")
            ?.replace("minus", "-")
            ?.replace("times", "*")
            ?.replace("multiplied by", "*")
            ?.replace("divided by", "/")
            ?.replace("x", "*")
    }

    private fun extractCity(command: String): String? {
        val pattern = Regex("weather\\s+(?:in|at|for)\\s+([\\w\\s]+?)(?:\\s*\\?)?$")
        return extract(command, pattern)
    }

    /**
     * Simple math evaluator without external libs.
     */
    private fun evaluateExpression(expr: String): String {
        val cleaned = expr.replace(" ", "")
        // Handle basic operations using stack-based evaluation
        return try {
            val result = parseAndEval(cleaned)
            if (result == result.toLong().toDouble()) result.toLong().toString()
            else "%.4f".format(result).trimEnd('0').trimEnd('.')
        } catch (e: Exception) {
            throw IllegalArgumentException("Cannot evaluate: $expr")
        }
    }

    private fun parseAndEval(expr: String): Double {
        val tokens = tokenize(expr)
        val output = mutableListOf<String>()
        val operators = mutableListOf<String>()
        val precedence = mapOf("+" to 1, "-" to 1, "*" to 2, "/" to 2, "^" to 3)

        for (token in tokens) {
            when {
                token.toDoubleOrNull() != null -> output.add(token)
                token in precedence.keys -> {
                    while (operators.isNotEmpty() && operators.last() in precedence.keys &&
                           (precedence[operators.last()] ?: 0) >= (precedence[token] ?: 0)) {
                        output.add(operators.removeLast())
                    }
                    operators.add(token)
                }
                token == "(" -> operators.add(token)
                token == ")" -> {
                    while (operators.last() != "(") output.add(operators.removeLast())
                    operators.removeLast()
                }
            }
        }
        while (operators.isNotEmpty()) output.add(operators.removeLast())

        val stack = mutableListOf<Double>()
        for (token in output) {
            if (token.toDoubleOrNull() != null) {
                stack.add(token.toDouble())
            } else {
                val b = stack.removeLast()
                val a = stack.removeLast()
                stack.add(when (token) {
                    "+" -> a + b
                    "-" -> a - b
                    "*" -> a * b
                    "/" -> a / b
                    "^" -> Math.pow(a, b)
                    else -> throw IllegalArgumentException()
                })
            }
        }
        return stack.single()
    }

    private fun tokenize(expr: String): List<String> {
        val tokens = mutableListOf<String>()
        var i = 0
        while (i < expr.length) {
            when {
                expr[i].isDigit() || expr[i] == '.' -> {
                    var j = i
                    while (j < expr.length && (expr[j].isDigit() || expr[j] == '.')) j++
                    tokens.add(expr.substring(i, j))
                    i = j
                }
                expr[i] in listOf('+', '-', '*', '/', '^', '(', ')') -> {
                    tokens.add(expr[i].toString())
                    i++
                }
                else -> i++
            }
        }
        return tokens
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val h = if (hour > 12) hour - 12 else if (hour == 0) 12 else hour
        val amPm = if (hour >= 12) "PM" else "AM"
        val m = minute.toString().padStart(2, '0')
        return "$h:$m $amPm"
    }

    private fun getHelpfulFallback(command: String): String {
        return when {
            command.contains("help") -> "I can open apps, make calls, send messages, control WiFi, Bluetooth, flashlight, volume, brightness, set alarms and timers, search the web, and more. What would you like?"
            command.contains("sara") -> "Yes? How can I help you?"
            command.isEmpty() -> "I didn't catch that. Please say a command."
            else -> "I didn't understand '$command'. Try saying 'open YouTube', 'call Mom', or 'what time is it?'"
        }
    }

    // ─── Pattern definitions ─────────────────────────────────────────────────

    private val OPEN_APP_PATTERNS = listOf(
        Regex("open\\s+\\w"),
        Regex("launch\\s+\\w"),
        Regex("start\\s+\\w"),
        Regex("can you open"),
        Regex("please open")
    )

    private val CALL_PATTERNS = listOf(
        Regex("call\\s+\\w"),
        Regex("dial\\s+\\w"),
        Regex("phone\\s+\\w"),
        Regex("make a call"),
        Regex("ring\\s+\\w")
    )

    private val SMS_PATTERNS = listOf(
        Regex("send\\s+(?:an?\\s+)?sms"),
        Regex("send\\s+(?:a\\s+)?text"),
        Regex("text\\s+message\\s+to"),
        Regex("send message to .+ saying")
    )

    private val WHATSAPP_PATTERNS = listOf(
        Regex("send\\s+whatsapp"),
        Regex("whatsapp\\s+message\\s+to"),
        Regex("send\\s+message\\s+on\\s+whatsapp")
    )

    private val SEARCH_PATTERNS = listOf(
        Regex("search\\s+for"),
        Regex("search\\s+\\w"),
        Regex("google\\s+\\w"),
        Regex("look up"),
        Regex("find\\s+information")
    )

    private val YOUTUBE_PATTERNS = listOf(
        Regex("play\\s+.+?(?:on youtube|youtube)"),
        Regex("search\\s+.+?\\s+on youtube"),
        Regex("open youtube\\s+and"),
        Regex("youtube\\s+\\w")
    )

    private val WEBSITE_PATTERNS = listOf(
        Regex("open\\s+www\\."),
        Regex("go to\\s+\\w+\\."),
        Regex("navigate to\\s+\\w"),
        Regex("open website")
    )

    private val TIME_PATTERNS = listOf(
        Regex("what(?:'?s| is) the time"),
        Regex("what time is it"),
        Regex("current time"),
        Regex("time now")
    )

    private val DATE_PATTERNS = listOf(
        Regex("what(?:'?s| is) (?:today'?s? )?date"),
        Regex("what day is it"),
        Regex("today'?s? date"),
        Regex("current date")
    )

    private val ALARM_PATTERNS = listOf(
        Regex("set (?:an? )?alarm"),
        Regex("wake me up"),
        Regex("alarm for"),
        Regex("set alarm at")
    )

    private val TIMER_PATTERNS = listOf(
        Regex("set (?:a )?timer"),
        Regex("timer for"),
        Regex("start timer"),
        Regex("countdown")
    )

    private val MATH_PATTERNS = listOf(
        Regex("what is \\d"),
        Regex("calculate"),
        Regex("compute"),
        Regex("what's \\d+ (?:plus|minus|times|divided)"),
        Regex("\\d+ (?:plus|minus|times|divided) \\d+")
    )

    private val BATTERY_PATTERNS = listOf(
        Regex("battery"),
        Regex("how much charge"),
        Regex("battery level"),
        Regex("battery percentage")
    )

    private val WEATHER_PATTERNS = listOf(
        Regex("weather"),
        Regex("temperature"),
        Regex("how(?:'?s| is) (?:the )?weather"),
        Regex("what'?s (?:the )?weather")
    )

    private val WIFI_ON_PATTERNS = listOf(
        Regex("turn on wi-?fi"),
        Regex("enable wi-?fi"),
        Regex("wi-?fi on"),
        Regex("switch on wi-?fi")
    )

    private val WIFI_OFF_PATTERNS = listOf(
        Regex("turn off wi-?fi"),
        Regex("disable wi-?fi"),
        Regex("wi-?fi off"),
        Regex("switch off wi-?fi")
    )

    private val BT_ON_PATTERNS = listOf(
        Regex("turn on bluetooth"),
        Regex("enable bluetooth"),
        Regex("bluetooth on"),
        Regex("switch on bluetooth")
    )

    private val BT_OFF_PATTERNS = listOf(
        Regex("turn off bluetooth"),
        Regex("disable bluetooth"),
        Regex("bluetooth off"),
        Regex("switch off bluetooth")
    )

    private val TORCH_ON_PATTERNS = listOf(
        Regex("turn on (?:flash(?:light)?|torch)"),
        Regex("(?:flash(?:light)?|torch) on"),
        Regex("enable (?:flash(?:light)?|torch)"),
        Regex("switch on (?:torch|flash)")
    )

    private val TORCH_OFF_PATTERNS = listOf(
        Regex("turn off (?:flash(?:light)?|torch)"),
        Regex("(?:flash(?:light)?|torch) off"),
        Regex("disable (?:flash(?:light)?|torch)"),
        Regex("switch off (?:torch|flash)")
    )

    private val VOLUME_UP_PATTERNS = listOf(
        Regex("volume up"),
        Regex("increase volume"),
        Regex("louder"),
        Regex("turn up (?:the )?volume")
    )

    private val VOLUME_DOWN_PATTERNS = listOf(
        Regex("volume down"),
        Regex("decrease volume"),
        Regex("quieter"),
        Regex("turn down (?:the )?volume")
    )

    private val MUTE_PATTERNS = listOf(
        Regex("mute"),
        Regex("silence"),
        Regex("turn off sound")
    )

    private val UNMUTE_PATTERNS = listOf(
        Regex("unmute"),
        Regex("unsilence"),
        Regex("turn on sound"),
        Regex("volume on")
    )

    private val BRIGHTNESS_UP_PATTERNS = listOf(
        Regex("increase brightness"),
        Regex("brightness up"),
        Regex("brighter"),
        Regex("turn up brightness")
    )

    private val BRIGHTNESS_DOWN_PATTERNS = listOf(
        Regex("decrease brightness"),
        Regex("brightness down"),
        Regex("dimmer"),
        Regex("dim (?:the )?screen"),
        Regex("turn down brightness")
    )

    private val DND_ON_PATTERNS = listOf(
        Regex("do not disturb"),
        Regex("dnd on"),
        Regex("enable dnd"),
        Regex("turn on dnd")
    )

    private val DND_OFF_PATTERNS = listOf(
        Regex("disable dnd"),
        Regex("turn off dnd"),
        Regex("dnd off"),
        Regex("disable do not disturb")
    )

    private val SETTINGS_PATTERNS = listOf(
        Regex("open settings"),
        Regex("open device settings"),
        Regex("go to settings")
    )

    private val AIRPLANE_PATTERNS = listOf(
        Regex("airplane mode"),
        Regex("flight mode"),
        Regex("toggle airplane"),
        Regex("turn on airplane")
    )
}
