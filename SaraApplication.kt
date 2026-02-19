package com.sara.voiceassistant

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.sara.voiceassistant.utils.Constants

/**
 * Application class for Sara Voice Assistant.
 * Initializes global components and notification channels.
 */
class SaraApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    /**
     * Creates all notification channels required for Android 8.0+
     */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Foreground service channel
            val serviceChannel = NotificationChannel(
                Constants.CHANNEL_SERVICE,
                "Sara Assistant Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Sara running in the background"
                setShowBadge(false)
                setSound(null, null)
            }

            // Alerts channel (for SMS/call notifications)
            val alertChannel = NotificationChannel(
                Constants.CHANNEL_ALERTS,
                "Sara Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Important alerts from Sara"
            }

            notificationManager.createNotificationChannel(serviceChannel)
            notificationManager.createNotificationChannel(alertChannel)
        }
    }
}
