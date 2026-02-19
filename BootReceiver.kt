package com.sara.voiceassistant.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Starts the VoiceAssistantService when the device boots up.
 * Registered in AndroidManifest.xml for BOOT_COMPLETED intent.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON") {

            Log.d(TAG, "Device booted, checking if Sara should auto-start")

            // Check user preference for auto-start
            val prefs = context.getSharedPreferences("sara_prefs", Context.MODE_PRIVATE)
            val autoStart = prefs.getBoolean("boot_start", true)

            if (autoStart) {
                Log.d(TAG, "Starting VoiceAssistantService after boot")
                val serviceIntent = Intent(context, VoiceAssistantService::class.java)
                ContextCompat.startForegroundService(context, serviceIntent)
            }
        }
    }
}
