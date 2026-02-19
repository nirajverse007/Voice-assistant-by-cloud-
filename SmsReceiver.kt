package com.sara.voiceassistant.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.sara.voiceassistant.utils.Constants

/**
 * Receives incoming SMS messages and broadcasts them to the app.
 * Sara can then read them aloud if the user requests.
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SmsReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            messages?.forEach { message ->
                val sender = message.originatingAddress ?: "Unknown"
                val body = message.messageBody ?: ""

                Log.d(TAG, "SMS received from: $sender")

                // Broadcast to app components
                val broadcastIntent = Intent(Constants.ACTION_SMS_RECEIVED).apply {
                    putExtra("sender", sender)
                    putExtra("body", body)
                    putExtra("timestamp", message.timestampMillis)
                }
                context.sendBroadcast(broadcastIntent)
            }
        }
    }
}
